package snowride.gui.rendu;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import snowride.algo.trace.EtapeAlgo;
import snowride.gui.moteur.Camera;
import snowride.gui.moteur.CourbeVoie;
import snowride.gui.moteur.Decor;
import snowride.gui.moteur.Environnement;
import snowride.gui.moteur.Monde;
import snowride.gui.moteur.Projection;
import snowride.gui.moteur.SkieursAmbiants;
import snowride.gui.moteur.Voyage;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.TypeRemontee;
import snowride.model.Voie;

/**
 * Dessine la station en vue isométrique : ciel, relief (image en cache), pistes aux couleurs
 * officielles, remontées avec cabines / sièges qui circulent, skieurs, lumières de nuit,
 * neige qui tombe, marqueurs des points. Tout est calculé à partir du {@link Monde}.
 */
public final class RenduStation {
    private static final Color[] VESTES = {new Color(236, 72, 64), new Color(250, 170, 40), new Color(60, 150, 240),
        new Color(120, 200, 90), new Color(190, 90, 220), new Color(240, 240, 245), new Color(40, 190, 190)};

    private final Monde monde;
    private final RenduTerrain terrain;
    private final SkieursAmbiants ambiants;
    /** Cumul des temps de dessin par étape (nanosecondes) : outil de mesure de performance. */
    private final Particules particules = new Particules();
    private final Map<Voie, Double> phases = new HashMap<>();
    private final Map<Voie, Path2D.Double> chemins = new HashMap<>();
    private final Map<Voie, java.awt.Shape> ombres = new HashMap<>();
    private final Map<Point, Point2D.Double> basePoints = new HashMap<>();

    /**
     * @param monde   monde à dessiner
     * @param terrain images pré-calculées du relief
     */
    public RenduStation(Monde monde, RenduTerrain terrain) {
        this.monde = monde;
        this.terrain = terrain;
        this.ambiants = new SkieursAmbiants(monde.getDomaine(), Math.max(6, Math.min(22, monde.getDomaine().ordre() * 2)));
        for (Map.Entry<Voie, CourbeVoie> e : monde.getCourbes().entrySet()) {
            chemins.put(e.getKey(), e.getValue().chemin(0.8));
        }
        for (Point p : monde.getDomaine().getPoints()) {
            double[] q = monde.position(p);
            basePoints.put(p, Projection.projeter(q[0], q[1], q[2]));
        }
    }

    /** @return skieurs d'ambiance (pour les tests et l'accès aux animations) */
    public SkieursAmbiants getAmbiants() {
        return ambiants;
    }

    /** @return position de base d'un point (sol de la gare) */
    public Point2D.Double basePoint(Point p) {
        return basePoints.get(p);
    }

    /** Met à jour les animations qui ne dépendent pas du dessin (remontées, skieurs). */
    public void mettreAJour(double dt) {
        ambiants.avancer(dt);
        for (Map.Entry<Voie, CourbeVoie> e : monde.getCourbes().entrySet()) {
            Voie v = e.getKey();
            if (v instanceof Remontee && v.estOuverte()) {
                double vitesse = vitesseRemontee((Remontee) v);
                double cycle = Math.max(60, e.getValue().getLongueurBase()) * 2;
                phases.merge(v, vitesse * dt / cycle * 2, Double::sum);
            }
        }
    }

    private static double vitesseRemontee(Remontee r) {
        switch (r.getType()) {
            case TAPIS:
                return 12;
            case TELESKI:
                return 24;
            case TELESIEGE:
                return 34;
            case TELECABINE:
                return 44;
            default:
                return 52;
        }
    }

    /** Position écran d'un point (pour les marqueurs et les clics). */
    public Point2D.Double ecranDe(Camera cam, Point p) {
        Point2D.Double b = basePoints.get(p);
        return cam.versEcran(b.x, b.y - 12);
    }

    /** @return le point dont le marqueur est sous (ex, ey), ou null */
    public Point pointSous(Camera cam, double ex, double ey) {
        Point meilleur = null;
        double dm = 20;
        for (Point p : monde.getDomaine().getPoints()) {
            Point2D.Double s = ecranDe(cam, p);
            double d = Math.hypot(s.x - ex, s.y - ey);
            if (d < dm) {
                dm = d;
                meilleur = p;
            }
        }
        return meilleur;
    }

    /** @return la voie dont le tracé passe sous (ex, ey), ou null */
    public Voie voieSous(Camera cam, double ex, double ey) {
        Voie meilleure = null;
        double dm = 11;
        for (Map.Entry<Voie, CourbeVoie> e : monde.getCourbes().entrySet()) {
            CourbeVoie c = e.getValue();
            for (int i = 0; i < CourbeVoie.ECHANTILLONS; i++) {
                Point2D.Double b = Projection.projeter(c.u(i), c.v(i), c.z(i));
                Point2D.Double s = cam.versEcran(b.x, b.y);
                double d = Math.hypot(s.x - ex, s.y - ey);
                if (d < dm) {
                    dm = d;
                    meilleure = e.getKey();
                }
            }
        }
        return meilleure;
    }

    /** Phase de pointillés toujours positive (BasicStroke refuse les phases négatives). */
    private static float phase(double v, double periode) {
        return (float) (((v % periode) + periode) % periode);
    }

    /** Un objet à dessiner, trié par profondeur. */
    private static final class Item {
        final double profondeur;
        final java.util.function.Consumer<Graphics2D> dessin;

        Item(double profondeur, java.util.function.Consumer<Graphics2D> dessin) {
            this.profondeur = profondeur;
            this.dessin = dessin;
        }
    }

    /**
     * Dessine une image complète.
     *
     * @param g0  contexte
     * @param w   largeur de la vue
     * @param h   hauteur de la vue
     * @param cam caméra
     * @param env environnement
     * @param e   état à représenter
     * @param dt  temps écoulé depuis la dernière image
     */
    public void dessiner(Graphics2D g0, int w, int h, Camera cam, Environnement env, EtatVue e, double dt) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double lum = env.luminosite();
        RenduCiel.dessiner(g, w, h, env, e.temps, cam.getCx(), cam.getCy());
        Graphics2D m = (Graphics2D) g.create();
        m.transform(cam.transformation());
        ombreSousIle(m, lum);
        int niv = terrain.niveauPour(cam.getZoom());
        AffineTransform ti = new AffineTransform();
        ti.translate(terrain.getMinX(), terrain.getMinY());
        ti.scale(1 / terrain.echelle(niv), 1 / terrain.echelle(niv));
        double nuit = (1 - lum) / 0.82;
        m.drawImage(terrain.jour(niv), ti, null);
        if (nuit > 0.01) {
            m.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, nuit)));
            m.drawImage(terrain.nuit(niv), ti, null);
            m.setComposite(AlphaComposite.SrcOver);
        }
        double[] dirOmbre = env.directionOmbre();
        pistes(m, e, env);
        itineraire(m, e);
        marquesAlgo(m, e);
        objets(m, env, e, dirOmbre, lum);
        zonesImpact(m, e);
        feux(m, env, e);
        m.dispose();
        // espace écran
        Environnement.Meteo mt = env.getMeteo();
        particules.dessiner(g, w, h, mt.getParticules(), mt == Environnement.Meteo.BLIZZARD ? -160 : -25, dt, e.temps, lum);
        marqueurs(g, cam, e, env);
        g.drawImage(voileEtVignette(w, h, lum, env), 0, 0, null);
        g.dispose();
    }

    private void ombreSousIle(Graphics2D g, double lum) {
        double cx = 0;
        double cy = Projection.sy(0.5, 0.5, -60) + 60;
        RadialGradientPaint p = new RadialGradientPaint(new Point2D.Double(cx, cy), 900,
                new float[] {0f, 1f}, new Color[] {new Color(5, 10, 30, (int) (110 * lum + 30)), new Color(5, 10, 30, 0)});
        g.setPaint(p);
        g.fill(new Ellipse2D.Double(cx - 900, cy - 300, 1800, 600));
    }

    private java.awt.image.BufferedImage voile;
    private String cleVoile = "";

    /** Brume météo + vignette + teinte du crépuscule, regroupées dans une image mise en cache. */
    private java.awt.image.BufferedImage voileEtVignette(int w, int h, double lum, Environnement env) {
        String cle = w + "x" + h + "|" + Math.round(lum * 40) + "|" + env.getMeteo() + "|" + Math.round(env.crepuscule() * 20);
        if (voile != null && cle.equals(cleVoile)) {
            return voile;
        }
        voile = new java.awt.image.BufferedImage(Math.max(1, w), Math.max(1, h), java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = voile.createGraphics();
        Environnement.Meteo mt = env.getMeteo();
        if (mt.getVoile() > 0) {
            g.setPaint(new java.awt.GradientPaint(0, 0, new Color(214, 226, 240, (int) (60 * mt.getVoile() * lum)),
                    0, h, new Color(228, 236, 246, (int) (150 * mt.getVoile() * lum))));
            g.fillRect(0, 0, w, h);
        }
        RadialGradientPaint v = new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), (float) (Math.max(w, h) * 0.75),
                new float[] {0.55f, 1f}, new Color[] {new Color(0, 0, 0, 0), new Color(4, 10, 28, (int) (120 + 60 * (1 - lum)))});
        g.setPaint(v);
        g.fillRect(0, 0, w, h);
        double cre = env.crepuscule();
        if (cre > 0.01) {
            g.setColor(new Color(255, 150, 60, (int) (34 * cre)));
            g.fillRect(0, 0, w, h);
        }
        g.dispose();
        cleVoile = cle;
        return voile;
    }

    // ---------------------------------------------------------------- pistes et remontées

    private void pistes(Graphics2D g, EtatVue e, Environnement env) {
        BasicStroke ombre = new BasicStroke(11.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke bord = new BasicStroke(9.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke coeur = new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke fin = new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (Map.Entry<Voie, CourbeVoie> en : monde.getCourbes().entrySet()) {
            Voie v = en.getKey();
            Path2D.Double chemin = chemins.get(v);
            if (v instanceof Piste) {
                Color c = Palette.niveau(((Piste) v).getNiveau());
                boolean ouverte = v.estOuverte();
                g.setStroke(ombre);
                g.setColor(new Color(10, 24, 50, 46));
                g.draw(ombres.computeIfAbsent(v, k -> AffineTransform.getTranslateInstance(1.6, 2.2)
                        .createTransformedShape(chemins.get(k))));
                g.setStroke(bord);
                g.setColor(new Color(250, 253, 255, ouverte ? 215 : 170));
                g.draw(chemin);
                g.setStroke(coeur);
                if (ouverte) {
                    g.setColor(c);
                    g.draw(chemin);
                    g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                            new float[] {1.5f, 7f}, phase(e.temps * 6, 8.5)));
                    g.setColor(new Color(255, 255, 255, 120));
                    g.draw(chemin);
                } else {
                    g.setColor(Palette.melange(c, new Color(150, 156, 168), 0.72));
                    g.draw(chemin);
                    g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                            new float[] {4f, 4f}, 0f));
                    g.setColor(new Color(220, 60, 60, 230));
                    g.draw(chemin);
                }
                if (v == e.voieSurvol || v == e.voieSelectionnee) {
                    g.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(255, 255, 255, 70 + (int) (40 * Math.sin(e.temps * 5))));
                    g.draw(chemin);
                }
            } else {
                boolean ouverte = v.estOuverte();
                g.setStroke(fin);
                g.setColor(ouverte ? new Color(54, 60, 76, 230) : new Color(150, 60, 60, 220));
                Path2D.Double cable = en.getValue().chemin(0);
                g.draw(cable);
                if (v == e.voieSurvol || v == e.voieSelectionnee) {
                    g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(255, 255, 255, 80 + (int) (40 * Math.sin(e.temps * 5))));
                    g.draw(cable);
                }
                if (((Remontee) v).getType() == TypeRemontee.TAPIS) {
                    g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                            new float[] {4f, 5f}, phase(e.temps * 14 * (ouverte ? 1 : 0), 9)));
                    g.setColor(new Color(40, 44, 56, 220));
                    g.draw(chemins.get(v));
                }
            }
        }
    }

    private void itineraire(Graphics2D g, EtatVue e) {
        if (e.itineraire == null || e.itineraire.isEmpty()) {
            return;
        }
        double total = 0;
        for (Voie v : e.itineraire) {
            total += monde.courbe(v).getLongueurBase();
        }
        double reste = total * Math.max(0, Math.min(1, e.progressionTrace));
        Path2D.Double p = new Path2D.Double();
        boolean debut = true;
        Point2D.Double pointe = null;
        for (Voie v : e.itineraire) {
            CourbeVoie c = monde.courbe(v);
            double len = c.getLongueurBase();
            double f = len <= 0 ? 1 : Math.min(1, reste / len);
            if (f <= 0) {
                break;
            }
            Path2D.Double seg = c.chemin(0, f, 1.6);
            p.append(seg, !debut);
            debut = false;
            pointe = c.base(f, 1.6);
            reste -= len;
            if (reste <= 0) {
                break;
            }
        }
        float[] largeurs = {17f, 11f, 6f, 2.4f};
        int[] alphas = {34, 70, 150, 255};
        Color[] cols = {new Color(91, 192, 235), new Color(120, 210, 255), new Color(190, 235, 255), Color.WHITE};
        for (int i = 0; i < largeurs.length; i++) {
            g.setStroke(new BasicStroke(largeurs[i], BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Palette.alpha(cols[i], alphas[i]));
            g.draw(p);
        }
        // flux d'énergie qui parcourt le tracé
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {2f, 16f},
                phase(-e.temps * 28, 18)));
        g.setColor(new Color(255, 255, 255, 230));
        g.draw(p);
        if (pointe != null && e.progressionTrace < 1) {
            Sprites.halo(g, pointe.x, pointe.y, 26, new Color(160, 225, 255), 0.95f);
        }
    }

    // ---------------------------------------------------------------- objets triés par profondeur

    private void objets(Graphics2D g, Environnement env, EtatVue e, double[] dirOmbre, double lum) {
        List<Item> items = new ArrayList<>();
        boolean nuit = env.nuit();
        double lo = env.longueurOmbre();
        // gares et bâtiments aux points
        for (Point p : monde.getDomaine().getPoints()) {
            double[] q = monde.position(p);
            Point2D.Double b = basePoints.get(p);
            boolean ferme = true;
            Color accent = new Color(231, 90, 70);
            for (Voie v : monde.getDomaine().getSortantes(p)) {
                if (v.estOuverte()) {
                    ferme = false;
                }
            }
            final boolean ouverte = !ferme;
            items.add(new Item(Projection.profondeur(q[0], q[1]) + 0.002, gr -> {
                Sprites.ombre(gr, b.x, b.y, 12, 9, dirOmbre, lo, 60);
                Sprites.gare(gr, b.x, b.y, accent, ouverte);
            }));
        }
        // pylônes
        for (Voie v : monde.getCourbes().keySet()) {
            if (!(v instanceof Remontee)) {
                continue;
            }
            for (double[] py : monde.pylones(v)) {
                if (py[4] < 0.04 || py[4] > 0.96) {
                    continue;
                }
                Point2D.Double sol = Projection.projeter(py[0], py[1], py[2]);
                Point2D.Double cab = Projection.projeter(py[0], py[1], py[3]);
                items.add(new Item(Projection.profondeur(py[0], py[1]), gr -> {
                    Sprites.ombre(gr, sol.x, sol.y, py[3] - py[2], 1.4, dirOmbre, lo, 40);
                    Sprites.pylone(gr, sol.x, sol.y, cab.y);
                }));
            }
        }
        // véhicules de remontées
        for (Map.Entry<Voie, CourbeVoie> en : monde.getCourbes().entrySet()) {
            if (!(en.getKey() instanceof Remontee)) {
                continue;
            }
            Remontee r = (Remontee) en.getKey();
            CourbeVoie c = en.getValue();
            double ph = phases.getOrDefault(r, 0.0);
            int n = Math.max(2, (int) Math.round(c.getLongueurBase() / 105));
            if (r.getType() == TypeRemontee.TELEPHERIQUE) {
                n = 2;
            }
            for (int k = 0; k < n; k++) {
                double phi = ((k / (double) n) * 2 + ph) % 2.0;
                boolean montee = phi < 1;
                double f = montee ? phi : 2 - phi;
                double[] pos = c.position(f);
                double decalage = montee ? 2.4 : -2.4;
                Point2D.Double bp = Projection.projeter(pos[0], pos[1], pos[2]);
                final double bx = bp.x + decalage;
                final double by = bp.y;
                final int kk = k;
                items.add(new Item(Projection.profondeur(pos[0], pos[1]) + 0.001, gr -> {
                    switch (r.getType()) {
                        case TELECABINE:
                        case TELEPHERIQUE:
                            double sc = r.getType() == TypeRemontee.TELEPHERIQUE ? 1.5 : 1.0;
                            AffineTransform sv = gr.getTransform();
                            gr.translate(bx, by);
                            gr.scale(sc, sc);
                            Sprites.cabine(gr, 0, 0, r.getType() == TypeRemontee.TELEPHERIQUE ? new Color(214, 70, 60)
                                    : new Color(60, 150, 220), nuit);
                            gr.setTransform(sv);
                            break;
                        case TAPIS:
                            break;
                        default:
                            Sprites.siege(gr, bx, by, VESTES[(kk + r.getId().length()) % VESTES.length],
                                    montee && kk % 3 != 0, e.temps);
                    }
                }));
            }
        }
        // chalets éclairés la nuit (dessinés dans l'image de fond, on ajoute seulement les fenêtres lumineuses)
        // skieurs d'ambiance
        for (SkieursAmbiants.Skieur s : ambiants.getSkieurs()) {
            CourbeVoie c = monde.courbe(s.voie);
            if (c == null) {
                continue;
            }
            boolean surRemontee = s.voie instanceof Remontee;
            double[] pos = c.position(s.f);
            double ang = c.angle(s.f);
            Point2D.Double bp = Projection.projeter(pos[0], pos[1], pos[2] + (surRemontee ? 0 : 0));
            final Color veste = VESTES[s.couleur % VESTES.length];
            if (surRemontee) {
                continue; // les passagers sont déjà représentés par les sièges / cabines
            }
            items.add(new Item(Projection.profondeur(pos[0], pos[1]) + 0.0005, gr -> {
                Sprites.ombre(gr, bp.x, bp.y, 8, 2.5, dirOmbre, lo, 60);
                Sprites.skieur(gr, bp.x, bp.y, Math.cos(ang), e.temps + s.couleur, veste, false);
            }));
        }
        // skieur du jury / de l'utilisateur
        if (e.voyage != null) {
            double[] sp = positionSkieur(e.voyage);
            if (sp != null) {
                Point2D.Double bp = Projection.projeter(sp[0], sp[1], sp[2]);
                double dirx = sp[3];
                boolean assis = e.voyage.surRemontee();
                boolean file = e.voyage.enFile();
                items.add(new Item(Projection.profondeur(sp[0], sp[1]) + 0.01, gr -> {
                    Sprites.ombre(gr, bp.x, bp.y - (assis ? 0 : 0), 10, 3, dirOmbre, lo, 70);
                    double pulse = 0.5 + 0.5 * Math.sin(e.temps * 4);
                    Sprites.halo(gr, bp.x, bp.y - 6, 18 + 4 * pulse, Palette.OR, 0.55f);
                    AffineTransform sv = gr.getTransform();
                    gr.translate(bp.x, bp.y + (assis ? 4 : 0));
                    gr.scale(1.5, 1.5);
                    Sprites.skieur(gr, 0, 0, dirx, e.temps, new Color(255, 120, 40), assis);
                    gr.setTransform(sv);
                    // flèche pulsante au-dessus
                    double ay = bp.y - 30 - 3 * pulse;
                    Path2D.Double fl = new Path2D.Double();
                    fl.moveTo(bp.x - 4.5, ay - 6);
                    fl.lineTo(bp.x + 4.5, ay - 6);
                    fl.lineTo(bp.x, ay);
                    fl.closePath();
                    gr.setColor(Palette.OR);
                    gr.fill(fl);
                    if (file) {
                        gr.setColor(new Color(255, 255, 255, 220));
                        gr.setFont(new Font("SansSerif", Font.BOLD, 8));
                        gr.drawString("file d'attente", (float) bp.x - 20, (float) bp.y + 12);
                    }
                }));
            }
        }
        items.sort(Comparator.comparingDouble(i -> i.profondeur));
        for (Item it : items) {
            it.dessin.accept(g);
        }
        // traînée du skieur
        if (e.traine.size() > 2) {
            Point2D.Double prec = null;
            int i = 0;
            int n = e.traine.size();
            for (Point2D.Double q : e.traine) {
                if (prec != null) {
                    float a = (float) i / n;
                    g.setStroke(new BasicStroke(1.2f + 2.2f * a, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(210, 235, 255, (int) (30 + 150 * a)));
                    g.draw(new Line2D.Double(prec, q));
                }
                prec = q;
                i++;
            }
        }
    }

    /** Position du skieur de l'utilisateur : {u, v, z, dirX}. */
    public double[] positionSkieur(Voyage vo) {
        Voie v = vo.segmentCourant();
        if (v == null) {
            Point p = vo.getPointLogique();
            double[] q = monde.position(p);
            return new double[] {q[0], q[1], q[2], 1};
        }
        CourbeVoie c = monde.courbe(v);
        double f = vo.enFile() ? 0 : vo.fraction();
        double[] p = c.position(f);
        double dir = Math.cos(c.angle(f));
        if (v instanceof Remontee) {
            return new double[] {p[0], p[1], p[2] - 6, dir};
        }
        return new double[] {p[0], p[1], p[2], dir};
    }

    // ---------------------------------------------------------------- lumières, zones, algorithmes

    private void feux(Graphics2D g, Environnement env, EtatVue e) {
        double nuit = Math.max(0, Math.min(1, (0.62 - env.luminosite()) / 0.4));
        if (nuit <= 0.02) {
            return;
        }
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) nuit));
        for (Decor.Chalet c : monde.getChalets()) {
            double x = Projection.sx(c.u, c.v);
            double y = Projection.sy(c.u, c.v, c.z);
            Sprites.halo(g, x + 2, y - 5, 17 * c.taille, new Color(255, 196, 96), 0.75f);
            g.setColor(new Color(255, 226, 150));
            g.fill(new RoundRectangle2D.Double(x + 1.5 * c.taille * 1.25, y - 5.5 * c.taille * 1.25, 3.4, 3.6, 1, 1));
        }
        for (Point p : monde.getDomaine().getPoints()) {
            Point2D.Double b = basePoints.get(p);
            Sprites.halo(g, b.x, b.y - 8, 30, new Color(255, 214, 140), 0.65f);
        }
        for (Map.Entry<Voie, CourbeVoie> en : monde.getCourbes().entrySet()) {
            if (en.getKey() instanceof Piste && en.getKey().estOuverte()) {
                CourbeVoie c = en.getValue();
                for (int i = 4; i < CourbeVoie.ECHANTILLONS; i += 9) {
                    Point2D.Double b = c.base(i / (double) (CourbeVoie.ECHANTILLONS - 1), 7);
                    Sprites.halo(g, b.x, b.y, 14, new Color(255, 236, 190), 0.4f);
                }
            }
        }
        g.setComposite(AlphaComposite.SrcOver);
    }

    private void zonesImpact(Graphics2D g, EtatVue e) {
        double pulse = 0.55 + 0.45 * Math.sin(e.temps * 3.5);
        for (Point p : e.inaccessibles) {
            zone(g, basePoints.get(p), new Color(235, 60, 70), pulse);
        }
        for (Point p : e.sansRetour) {
            zone(g, basePoints.get(p), new Color(255, 160, 40), pulse);
        }
        if (e.fermetureSimulee != null) {
            CourbeVoie c = monde.courbe(e.fermetureSimulee);
            if (c != null) {
                Path2D.Double ch = c.chemin(2.5);
                g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(235, 60, 70, (int) (60 + 60 * pulse)));
                g.draw(ch);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] {7f, 5f},
                        phase(-e.temps * 20, 12)));
                g.setColor(new Color(255, 255, 255, 235));
                g.draw(ch);
                Point2D.Double m = c.base(0.5, 5);
                g.setColor(new Color(235, 60, 70));
                g.fill(new Ellipse2D.Double(m.x - 9, m.y - 9, 18, 18));
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(m.x - 4, m.y - 4, m.x + 4, m.y + 4));
                g.draw(new Line2D.Double(m.x - 4, m.y + 4, m.x + 4, m.y - 4));
            }
        }
        // panneaux « fermé » sur les voies fermées
        for (Map.Entry<Voie, CourbeVoie> en : monde.getCourbes().entrySet()) {
            Voie v = en.getKey();
            if (!v.estOuverte() && v != e.fermetureSimulee) {
                Point2D.Double m = en.getValue().base(0.5, 5);
                g.setColor(new Color(20, 24, 36, 200));
                g.fill(new Ellipse2D.Double(m.x - 8.5, m.y - 8.5, 17, 17));
                g.setColor(new Color(235, 70, 70));
                g.fill(new Ellipse2D.Double(m.x - 7, m.y - 7, 14, 14));
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(m.x - 4.2, m.y - 1.1, 8.4, 2.2, 1, 1));
            }
        }
    }

    private void zone(Graphics2D g, Point2D.Double b, Color c, double pulse) {
        double rx = 46 + 6 * pulse;
        double ry = rx * 0.55;
        RadialGradientPaint p = new RadialGradientPaint(new Point2D.Double(b.x, b.y), (float) rx,
                new float[] {0f, 0.6f, 1f}, new Color[] {Palette.alpha(c, (int) (150 * pulse)), Palette.alpha(c, 70), Palette.alpha(c, 0)});
        AffineTransform sv = g.getTransform();
        g.translate(b.x, b.y);
        g.scale(1, 0.55);
        g.translate(-b.x, -b.y);
        g.setPaint(p);
        g.fill(new Ellipse2D.Double(b.x - rx, b.y - rx, rx * 2, rx * 2));
        g.setTransform(sv);
        g.setColor(Palette.alpha(c, 200));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(b.x - rx * 0.75, b.y - ry * 0.75, rx * 1.5, ry * 1.5));
    }

    /** Surbrillance des voies de l'étape d'algorithme (mode pédagogique). */
    private void marquesAlgo(Graphics2D g, EtatVue e) {
        EtapeAlgo s = e.etapeAlgo;
        if (s == null) {
            return;
        }
        double pulse = 0.5 + 0.5 * Math.sin(e.temps * 6);
        for (Voie v : s.predecesseurs.values()) {
            CourbeVoie c = monde.courbe(v);
            if (c != null) {
                g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(91, 192, 235, 120));
                g.draw(c.chemin(1.5));
            }
        }
        for (Voie v : s.arcsMarques) {
            CourbeVoie c = monde.courbe(v);
            if (c != null) {
                g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(235, 60, 70, 150));
                g.draw(c.chemin(1.6));
            }
        }
        if (!s.chemin.isEmpty()) {
            for (Voie v : s.chemin) {
                CourbeVoie c = monde.courbe(v);
                if (c != null) {
                    g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(255, 205, 86, 110));
                    g.draw(c.chemin(1.8));
                    g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(255, 236, 160));
                    g.draw(c.chemin(1.8));
                }
            }
        }
        if (s.arcActif != null) {
            CourbeVoie c = monde.courbe(s.arcActif);
            if (c != null) {
                g.setStroke(new BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 240, 120, (int) (60 + 90 * pulse)));
                g.draw(c.chemin(2.4));
                g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 250, 200));
                g.draw(c.chemin(2.4));
            }
        }
    }

    // ---------------------------------------------------------------- marqueurs en espace écran

    private static final Color[] GROUPES = {new Color(91, 192, 235), new Color(244, 162, 89), new Color(130, 220, 150),
        new Color(200, 140, 240), new Color(250, 120, 140), new Color(240, 220, 100), new Color(120, 160, 250)};

    private void marqueurs(Graphics2D g, Camera cam, EtatVue e, Environnement env) {
        Font police = new Font("SansSerif", Font.BOLD, 11);
        Font petite = new Font("SansSerif", Font.PLAIN, 10);
        EtapeAlgo s = e.etapeAlgo;
        double zoom = cam.getZoom();
        for (Point p : monde.getDomaine().getPoints()) {
            Point2D.Double sc = ecranDe(cam, p);
            double r = 6.5 + Math.min(3, zoom * 1.2);
            Color fill = Color.WHITE;
            Color bord = new Color(30, 56, 92);
            boolean important = p.equals(e.depart) || p.equals(e.arrivee) || p.equals(e.survol);
            if (s != null) {
                for (int k = 0; k < s.groupes.size(); k++) {
                    if (s.groupes.get(k).contains(p)) {
                        fill = GROUPES[k % GROUPES.length];
                    }
                }
                if (s.traites.contains(p)) {
                    fill = new Color(88, 214, 141);
                } else if (s.decouverts.contains(p)) {
                    fill = new Color(244, 162, 89);
                }
                if (p.equals(s.courant)) {
                    double pulse = 0.5 + 0.5 * Math.sin(e.temps * 7);
                    g.setColor(new Color(255, 255, 255, (int) (90 + 90 * pulse)));
                    g.fill(new Ellipse2D.Double(sc.x - r - 9 - 3 * pulse, sc.y - r - 9 - 3 * pulse,
                            (r + 9 + 3 * pulse) * 2, (r + 9 + 3 * pulse) * 2));
                    fill = Color.WHITE;
                    r += 3;
                    important = true;
                }
            }
            if (p.equals(e.depart)) {
                bord = new Color(40, 180, 100);
                fill = new Color(200, 255, 220);
                r += 2;
            }
            if (p.equals(e.arrivee)) {
                bord = new Color(230, 120, 40);
                fill = new Color(255, 230, 200);
                r += 2;
            }
            if (p.equals(e.survol)) {
                r += 3;
            }
            g.setColor(new Color(10, 20, 40, 90));
            g.fill(new Ellipse2D.Double(sc.x - r + 1.5, sc.y - r + 3, r * 2, r * 2));
            g.setColor(fill);
            g.fill(new Ellipse2D.Double(sc.x - r, sc.y - r, r * 2, r * 2));
            g.setColor(bord);
            g.setStroke(new BasicStroke(2.4f));
            g.draw(new Ellipse2D.Double(sc.x - r, sc.y - r, r * 2, r * 2));
            if (p.equals(e.depart) || p.equals(e.arrivee)) {
                g.setFont(police);
                g.setColor(bord);
                g.drawString(p.equals(e.depart) ? "D" : "A", (float) (sc.x - 3.6), (float) (sc.y + 4));
            }
            boolean nom = e.afficherNoms && (zoom > 0.55 || important);
            String etiquette = s != null ? s.etiquettes.get(p) : null;
            if (nom || etiquette != null) {
                g.setFont(police);
                FontMetrics fm = g.getFontMetrics();
                String txt = nom ? p.getNom() : "";
                int tw = Math.max(fm.stringWidth(txt), etiquette != null ? g.getFontMetrics(petite).stringWidth(etiquette) : 0);
                int hh = (nom ? 15 : 0) + (etiquette != null ? 14 : 0);
                double bx = sc.x - tw / 2.0 - 6;
                double by = sc.y - r - 6 - hh;
                g.setColor(new Color(12, 24, 41, important ? 235 : 190));
                g.fill(new RoundRectangle2D.Double(bx, by, tw + 12, hh, 9, 9));
                int ty = (int) by + 11;
                if (nom) {
                    g.setColor(Palette.TEXTE);
                    g.drawString(txt, (float) (sc.x - fm.stringWidth(txt) / 2.0), ty);
                    ty += 13;
                }
                if (etiquette != null) {
                    g.setFont(petite);
                    g.setColor(Palette.OR);
                    g.drawString(etiquette, (float) (sc.x - g.getFontMetrics().stringWidth(etiquette) / 2.0), ty);
                }
            }
        }
        // noms des voies au survol / en mode « afficher voies »
        for (Map.Entry<Voie, CourbeVoie> en : monde.getCourbes().entrySet()) {
            Voie v = en.getKey();
            if (e.afficherVoies || v == e.voieSurvol || v == e.voieSelectionnee) {
                Point2D.Double b = en.getValue().base(0.5, 6);
                Point2D.Double sc = cam.versEcran(b.x, b.y);
                String txt = v.getId();
                g.setFont(petite);
                FontMetrics fm = g.getFontMetrics();
                g.setColor(new Color(12, 24, 41, 220));
                g.fill(new RoundRectangle2D.Double(sc.x - fm.stringWidth(txt) / 2.0 - 5, sc.y - 18, fm.stringWidth(txt) + 10, 14, 7, 7));
                g.setColor(v.estOuverte() ? Palette.TEXTE : Palette.ALERTE);
                g.drawString(txt, (float) (sc.x - fm.stringWidth(txt) / 2.0), (float) (sc.y - 8));
            }
        }
    }
}
