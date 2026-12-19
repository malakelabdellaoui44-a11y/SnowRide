package snowride.gui.vue;

import java.util.List;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;

import snowride.gui.moteur.Camera;
import snowride.gui.moteur.Environnement;
import snowride.gui.moteur.Voyage;
import snowride.gui.rendu.EtatVue;
import snowride.gui.rendu.Palette;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Temps;
import snowride.model.Voie;

/**
 * La scène : un seul canvas Swing animé à ~60 images/s qui dessine la station isométrique ou
 * le graphe mathématique (avec fondu entre les deux), gère la caméra (zoom, déplacement),
 * le survol, le clic, la mini-carte, le menu animé en arrière-plan et les bulles d'information.
 * Les panneaux (barre haute, mode, notifications) sont de vrais composants Swing posés par-dessus.
 */
public final class ScenePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final AppGraphique app;
    private ContexteDomaine ctx;
    private final Camera camS = new Camera();
    private final Camera camG = new Camera();
    private final EtatVue etat = new EtatVue();
    private final Timer boucle;
    private long dernier = System.nanoTime();
    private double horloge;
    private boolean vueGraphe;
    private double morph;
    private boolean enMenu = true;
    private Mode mode;
    private BufferedImage tampA;
    private BufferedImage tampB;
    private int sx;
    private int sy;
    private boolean glisse;
    private int dernierX;
    private int dernierY;
    private double distanceGlisse;
    private double traceVitesse = 1 / 2.6;
    private Runnable finTrace;
    private boolean traceEnCours;
    private double chargement;
    private String legende;
    private String sousLegende;
    private boolean suivreSkieur;
    private double traineTimer;
    private Rectangle zoneMini = new Rectangle();
    private boolean surMini;
    private int reservationGauche;

    private final BarreHaute barre;
    private final JPanel notifications = new JPanel();
    private final EcranMenu menu;

    /** @param app état de l'application */
    public ScenePanel(AppGraphique app) {
        this.app = app;
        setLayout(null);
        setDoubleBuffered(true);
        setBackground(new Color(8, 16, 30));
        barre = new BarreHaute(app, this);
        menu = new EcranMenu(app, this);
        notifications.setOpaque(false);
        notifications.setLayout(new javax.swing.BoxLayout(notifications, javax.swing.BoxLayout.Y_AXIS));
        add(barre);
        add(menu);
        add(notifications);
        barre.setVisible(false);
        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                dernierX = e.getX();
                dernierY = e.getY();
                distanceGlisse = 0;
                glisse = true;
                if (zoneMini.contains(e.getPoint()) && !enMenu && !vueGraphe) {
                    surMini = true;
                    centrerDepuisMini(e.getX(), e.getY());
                } else {
                    surMini = false;
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (surMini) {
                    centrerDepuisMini(e.getX(), e.getY());
                    return;
                }
                double dx = e.getX() - dernierX;
                double dy = e.getY() - dernierY;
                distanceGlisse += Math.abs(dx) + Math.abs(dy);
                if (distanceGlisse > 4 && !enMenu) {
                    cameraActive().deplacerEcran(dx, dy);
                    suivreSkieur = false;
                }
                dernierX = e.getX();
                dernierY = e.getY();
                mouvement(e.getX(), e.getY());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                mouvement(e.getX(), e.getY());
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (glisse && distanceGlisse <= 4 && !surMini && !enMenu && mode != null) {
                    Point p = pointSous(e.getX(), e.getY());
                    Voie v = p == null ? voieSous(e.getX(), e.getY()) : null;
                    mode.clic(p, v);
                    app.sons.jouer(Sons.Effet.CLIC);
                }
                glisse = false;
                surMini = false;
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (!enMenu) {
                    double f = Math.pow(1.0016, -e.getPreciseWheelRotation() * 60);
                    cameraActive().zoomer(f, e.getX(), e.getY());
                    suivreSkieur = false;
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                sx = -1;
                sy = -1;
                etat.survol = null;
                etat.voieSurvol = null;
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        addMouseWheelListener(ma);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                camS.tailleVue(getWidth(), getHeight());
                camG.tailleVue(getWidth(), getHeight());
                ajusterCameras(false);
            }
        });
        boucle = new Timer(14, e -> tic());
        boucle.start();
        setFocusable(true);
    }

    // ------------------------------------------------------------------ accès pour les modes

    /** @return état de l'application */
    public AppGraphique app() {
        return app;
    }

    /** @return contexte du domaine affiché (null pendant le chargement) */
    public ContexteDomaine ctx() {
        return ctx;
    }

    /** @return état partagé du rendu */
    public EtatVue etat() {
        return etat;
    }

    /** @return true si la vue graphe est demandée */
    public boolean isVueGraphe() {
        return vueGraphe;
    }

    /** @return barre haute */
    public BarreHaute barre() {
        return barre;
    }

    /** @return écran de menu */
    public EcranMenu menu() {
        return menu;
    }

    /** @return true si le menu principal est affiché */
    public boolean isEnMenu() {
        return enMenu;
    }

    /** @return la caméra de la vue active */
    public Camera cameraActive() {
        return vueGraphe ? camG : camS;
    }

    /** @return caméra de la station */
    public Camera cameraStation() {
        return camS;
    }

    /** Passe de la vue station à la vue graphe (fondu animé). */
    public void basculerVue(boolean graphe) {
        this.vueGraphe = graphe;
        barre.majVue();
    }

    /** Fait suivre le skieur par la caméra. */
    public void suivreSkieur(boolean s) {
        this.suivreSkieur = s;
    }

    /** Texte de légende en bas de l'écran (démo automatique). */
    public void legende(String titre, String texte) {
        this.legende = titre;
        this.sousLegende = texte;
    }

    /** Lance l'animation du tracé lumineux de l'itinéraire. */
    public void lancerTrace(Runnable fin) {
        etat.progressionTrace = 0;
        traceEnCours = true;
        finTrace = fin;
        app.sons.jouer(Sons.Effet.CALCUL);
    }

    /** Réinitialise la sélection visible (itinéraire, zones, étape...). */
    public void effacerSelection() {
        etat.itineraire = java.util.Collections.emptyList();
        etat.progressionTrace = 1;
        etat.inaccessibles = java.util.Collections.emptySet();
        etat.sansRetour = java.util.Collections.emptySet();
        etat.fermetureSimulee = null;
        etat.etapeAlgo = null;
        etat.voyage = null;
        etat.traine.clear();
        etat.voieSelectionnee = null;
    }

    /**
     * Affiche une notification (carte en haut à gauche) qui disparaît toute seule.
     *
     * @param titre   titre
     * @param texte   texte (HTML simple)
     * @param accent  couleur d'accent
     * @param secondes durée d'affichage
     * @param boutons boutons éventuels
     */
    public void notifier(String titre, String texte, Color accent, int secondes, Bouton... boutons) {
        Notification n = new Notification(titre, texte, accent, boutons);
        notifications.add(n, 0);
        notifications.add(javax.swing.Box.createRigidArea(new Dimension(0, 8)), 1);
        while (notifications.getComponentCount() > 8) {
            notifications.remove(notifications.getComponentCount() - 1);
        }
        Timer t = new Timer(secondes * 1000, e -> {
            retirer(n);
        });
        t.setRepeats(false);
        t.start();
        n.setFermeture(() -> retirer(n));
        revalidate();
        repaint();
    }

    private void retirer(Notification n) {
        int i = java.util.Arrays.asList(notifications.getComponents()).indexOf(n);
        if (i >= 0) {
            notifications.remove(i);
            if (i < notifications.getComponentCount()) {
                notifications.remove(i);
            }
            revalidate();
            repaint();
        }
    }

    // ------------------------------------------------------------------ modes et écrans

    /** Affiche le menu principal. */
    public void afficherMenu() {
        if (mode != null) {
            mode.desactiver();
            remove(mode.panneau());
        }
        mode = null;
        enMenu = true;
        vueGraphe = false;
        effacerSelection();
        barre.setVisible(false);
        menu.setVisible(true);
        notifications.removeAll();
        legende = null;
        app.env.setCycleAuto(true);
        app.env.setVitesseCycle(0.35);
        ajusterCameras(true);
        revalidate();
        repaint();
    }

    /** Active un mode. */
    public void activerMode(Mode m) {
        if (mode != null) {
            mode.desactiver();
            remove(mode.panneau());
        }
        mode = m;
        enMenu = false;
        menu.setVisible(false);
        barre.setVisible(true);
        add(m.panneau());
        app.env.setCycleAuto(false);
        app.env.setHeure(11.0);
        effacerSelection();
        m.activer();
        barre.majVue();
        ajusterCameras(true);
        revalidate();
        repaint();
    }

    /** @return mode actif ou null */
    public Mode mode() {
        return mode;
    }

    /** Appelé quand le domaine affiché change : recalcule le contexte de rendu. */
    public void domaineChange() {
        ctx = null;
        chargement = 0;
        effacerSelection();
        app.preparer(c -> {
            ctx = c;
            ajusterCameras(true);
            if (mode != null) {
                mode.domaineChange();
            }
        });
    }

    /** Recalcule le cadrage des caméras. */
    public void ajusterCameras(boolean immediat) {
        if (ctx == null || getWidth() < 10) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        int droite = enMenu || mode == null ? 0 : mode.largeurPanneau();
        reservationGauche = enMenu ? 460 : 0;
        double libre = Math.max(300, w - droite - reservationGauche);
        double hautHaut = enMenu ? 0 : 64;
        double libreH = Math.max(300, h - hautHaut);
        double lt = ctx.terrain.getLargeur();
        double ht = ctx.terrain.getHauteur();
        double zoom = Math.min(libre / lt, libreH / ht) * (enMenu ? 1.05 : 0.97);
        camS.limitesZoom(zoom * 0.55, 6);
        double cx = ctx.terrain.getMinX() + lt / 2 + (droite - reservationGauche) / (2 * zoom);
        double cy = ctx.terrain.getMinY() + ht / 2 - hautHaut / (2 * zoom) + (enMenu ? 0 : 6);
        if (immediat) {
            camS.placer(cx, cy, zoom);
        } else {
            camS.centrerSur(cx, cy, zoom);
        }
        double[] l = ctx.graphe.limites();
        double zg = Math.min((w - droite - 40) / (l[2] - l[0]), (h - hautHaut - 80) / (l[3] - l[1]));
        camG.limitesZoom(zg * 0.5, 5);
        double gcx = (l[0] + l[2]) / 2 + droite / (2 * zg);
        double gcy = (l[1] + l[3]) / 2 - hautHaut / (2 * zg) + 10;
        if (immediat) {
            camG.placer(gcx, gcy, zg);
        } else {
            camG.centrerSur(gcx, gcy, zg);
        }
    }

    /** Recentre la caméra courante sur tout le domaine. */
    public void recentrer() {
        ajusterCameras(false);
        suivreSkieur = false;
    }

    // ------------------------------------------------------------------ interactions

    private Point pointSous(double x, double y) {
        if (ctx == null) {
            return null;
        }
        return vueGraphe ? ctx.graphe.pointSous(camG, x, y) : ctx.station.pointSous(camS, x, y);
    }

    private Voie voieSous(double x, double y) {
        if (ctx == null) {
            return null;
        }
        return vueGraphe ? ctx.graphe.voieSous(camG, x, y) : ctx.station.voieSous(camS, x, y);
    }

    private void mouvement(int x, int y) {
        sx = x;
        sy = y;
        if (enMenu || ctx == null) {
            return;
        }
        Point p = pointSous(x, y);
        etat.survol = p;
        etat.voieSurvol = p == null ? voieSous(x, y) : null;
        setCursor(java.awt.Cursor.getPredefinedCursor(p != null || etat.voieSurvol != null
                ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
    }

    private void centrerDepuisMini(int x, int y) {
        if (ctx == null) {
            return;
        }
        double fx = (x - zoneMini.x) / (double) zoneMini.width;
        double fy = (y - zoneMini.y) / (double) zoneMini.height;
        double bx = ctx.terrain.getMinX() + Math.max(0, Math.min(1, fx)) * ctx.terrain.getLargeur();
        double by = ctx.terrain.getMinY() + Math.max(0, Math.min(1, fy)) * ctx.terrain.getHauteur();
        camS.centrerSur(bx, by);
        suivreSkieur = false;
    }

    // ------------------------------------------------------------------ boucle d'animation

    private void tic() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - dernier) / 1e9);
        dernier = now;
        horloge += dt;
        etat.temps = horloge;
        app.env.avancer(dt);
        chargement += dt;
        if (ctx != null) {
            ctx.station.mettreAJour(dt);
            double cible = vueGraphe ? 1 : 0;
            morph += (cible - morph) * Math.min(1, dt * 6);
            if (Math.abs(cible - morph) < 0.004) {
                morph = cible;
            }
            if (enMenu) {
                double t = horloge * 0.12;
                double lt = ctx.terrain.getLargeur();
                camS.placer(camS.getCx(), camS.getCy(), camS.getZoom());
                camS.centrerSur(camS.getCx() + Math.cos(t) * 0.12, camS.getCy() + Math.sin(t * 0.8) * 0.08);
                if (lt < 0) {
                    return;
                }
            }
            camS.avancer(dt);
            camG.avancer(dt);
            if (traceEnCours) {
                etat.progressionTrace = Math.min(1, etat.progressionTrace + dt * traceVitesse);
                if (etat.progressionTrace >= 1) {
                    traceEnCours = false;
                    if (finTrace != null) {
                        Runnable r = finTrace;
                        finTrace = null;
                        r.run();
                    }
                }
            }
            Voyage vo = etat.voyage;
            if (vo != null) {
                vo.avancer(dt);
                traineTimer += dt;
                if (traineTimer > 0.035) {
                    traineTimer = 0;
                    double[] sp = ctx.station.positionSkieur(vo);
                    if (sp != null && vo.surPiste() && vo.getEtat() == Voyage.Etat.EN_COURS) {
                        Point2D.Double b = snowride.gui.moteur.Projection.projeter(sp[0], sp[1], sp[2]);
                        etat.traine.addLast(new Point2D.Double(b.x, b.y));
                        while (etat.traine.size() > 46) {
                            etat.traine.removeFirst();
                        }
                    } else if (!etat.traine.isEmpty()) {
                        etat.traine.removeFirst();
                    }
                }
                if (suivreSkieur && !vueGraphe) {
                    double[] sp = ctx.station.positionSkieur(vo);
                    if (sp != null) {
                        Point2D.Double b = snowride.gui.moteur.Projection.projeter(sp[0], sp[1], sp[2]);
                        int droite = mode == null ? 0 : mode.largeurPanneau();
                        camS.centrerSur(b.x + droite / (2 * camS.getCibleZoom()), b.y - 30);
                    }
                }
            }
            if (mode != null) {
                mode.mettreAJour(dt);
            }
        }
        repaint();
    }

    // ------------------------------------------------------------------ dessin

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        int w = getWidth();
        int h = getHeight();
        if (ctx == null) {
            fondChargement(g, w, h);
            g.dispose();
            return;
        }
        double dt = 0.016;
        if (morph <= 0.004) {
            ctx.station.dessiner(g, w, h, camS, app.env, etat, dt);
        } else if (morph >= 0.996) {
            ctx.graphe.setCriteres(snowride.algo.Criteres.parDefaut());
            ctx.graphe.dessiner(g, w, h, camG, etat);
        } else {
            if (tampA == null || tampA.getWidth() != w || tampA.getHeight() != h) {
                tampA = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                tampB = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            }
            Graphics2D a = tampA.createGraphics();
            ctx.station.dessiner(a, w, h, camS, app.env, etat, dt);
            a.dispose();
            Graphics2D b = tampB.createGraphics();
            ctx.graphe.dessiner(b, w, h, camG, etat);
            b.dispose();
            g.drawImage(tampA, 0, 0, null);
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, (float) morph));
            g.drawImage(tampB, 0, 0, null);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
        }
        if (enMenu) {
            // voile dégradé à gauche pour la lisibilité du menu
            g.setPaint(new GradientPaint(0, 0, new Color(6, 14, 30, 225), reservationGauche + 220, 0, new Color(6, 14, 30, 0)));
            g.fillRect(0, 0, reservationGauche + 220, h);
        } else {
            peindreHud(g, w, h);
            if (mode != null) {
                mode.peindre(g, w, h);
            }
        }
        if (legende != null) {
            peindreLegende(g, w, h);
        }
        g.dispose();
    }

    private void fondChargement(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(8, 18, 36), 0, h, new Color(20, 44, 76)));
        g.fillRect(0, 0, w, h);
        double cx = w / 2.0;
        double cy = h / 2.0;
        for (int i = 0; i < 12; i++) {
            double a = chargement * 3 + i * Math.PI / 6;
            double r = 7 - i * 0.45;
            g.setColor(new Color(91, 192, 235, 255 - i * 19));
            g.fill(new Ellipse2D.Double(cx + Math.cos(a) * 34 - r / 2, cy + Math.sin(a) * 34 - r / 2, r, r));
        }
        g.setFont(Ui.police(15f, true));
        g.setColor(Palette.TEXTE);
        String t = "Préparation de la station…";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(t, (float) (cx - fm.stringWidth(t) / 2.0), (float) (cy + 80));
        g.setFont(Ui.police(12f, false));
        g.setColor(Palette.TEXTE_DOUX);
        String t2 = "relief, pistes, remontées, forêts";
        g.drawString(t2, (float) (cx - g.getFontMetrics().stringWidth(t2) / 2.0), (float) (cy + 100));
    }

    private void peindreHud(Graphics2D g, int w, int h) {
        // mini-carte
        if (!vueGraphe) {
            int mw = 210;
            int mh = (int) (mw * ctx.terrain.getHauteur() / ctx.terrain.getLargeur());
            int mx = 18 + reservationGauche;
            int my = h - mh - 18;
            zoneMini = new Rectangle(mx, my, mw, mh);
            g.setColor(new Color(8, 16, 30, 200));
            g.fill(new RoundRectangle2D.Double(mx - 6, my - 6, mw + 12, mh + 12, 18, 18));
            java.awt.Shape clip = g.getClip();
            g.clip(new RoundRectangle2D.Double(mx, my, mw, mh, 12, 12));
            BufferedImage img = app.env.nuit() ? ctx.terrain.nuit(2) : ctx.terrain.jour(2);
            g.drawImage(img, mx, my, mw, mh, null);
            g.setColor(new Color(255, 255, 255, 230));
            for (Point p : ctx.domaine.getPoints()) {
                Point2D.Double b = ctx.station.basePoint(p);
                double fx = (b.x - ctx.terrain.getMinX()) / ctx.terrain.getLargeur();
                double fy = (b.y - ctx.terrain.getMinY()) / ctx.terrain.getHauteur();
                g.fill(new Ellipse2D.Double(mx + fx * mw - 2, my + fy * mh - 2, 4, 4));
            }
            // cadre de la vue
            Point2D.Double a = camS.versBase(0, 0, false);
            Point2D.Double b2 = camS.versBase(w, h, false);
            double rx = mx + (a.x - ctx.terrain.getMinX()) / ctx.terrain.getLargeur() * mw;
            double ry = my + (a.y - ctx.terrain.getMinY()) / ctx.terrain.getHauteur() * mh;
            double rw = (b2.x - a.x) / ctx.terrain.getLargeur() * mw;
            double rh = (b2.y - a.y) / ctx.terrain.getHauteur() * mh;
            g.setColor(Palette.GLACE);
            g.setStroke(new java.awt.BasicStroke(1.6f));
            g.draw(new java.awt.geom.Rectangle2D.Double(rx, ry, rw, rh));
            g.setClip(clip);
        }
        // légende des pistes
        g.setFont(Ui.police(11.5f, true));
        int lx = 18 + reservationGauche + (vueGraphe ? 0 : 236);
        int ly = h - 36;
        g.setColor(new Color(8, 16, 30, 200));
        g.fill(new RoundRectangle2D.Double(lx - 10, ly - 16, 392, 32, 16, 16));
        String[] noms = {"Verte", "Bleue", "Rouge", "Noire"};
        snowride.model.Niveau[] niv = snowride.model.Niveau.values();
        int x = lx;
        for (int i = 0; i < niv.length; i++) {
            g.setColor(Palette.niveau(niv[i]));
            g.fill(new Ellipse2D.Double(x, ly - 5, 11, 11));
            g.setColor(new Color(255, 255, 255, 180));
            g.draw(new Ellipse2D.Double(x, ly - 5, 11, 11));
            g.setColor(Palette.TEXTE);
            g.drawString(noms[i], x + 16, ly + 4);
            x += 62;
        }
        g.setColor(new Color(150, 175, 205));
        g.drawLine(x, ly, x + 16, ly);
        g.setColor(Palette.TEXTE);
        g.drawString("Remontée", x + 22, ly + 4);
        x += 88;
        g.setColor(Palette.ALERTE);
        g.fill(new Ellipse2D.Double(x, ly - 5, 11, 11));
        g.setColor(Palette.TEXTE);
        g.drawString("Fermée", x + 16, ly + 4);
        // info-bulle
        infoBulle(g, w, h);
    }

    private void infoBulle(Graphics2D g, int w, int h) {
        if (sx < 0 || glisse && distanceGlisse > 4) {
            return;
        }
        String titre = null;
        String[] lignes = null;
        if (etat.survol != null) {
            Point p = etat.survol;
            int sorties = ctx.domaine.getSortantes(p).size();
            titre = p.getNom();
            lignes = new String[] {"Identifiant : " + p.getId(), "Altitude : " + p.getAltitude() + " m",
                "Services : " + (p.getServices().isEmpty() ? "aucun" : String.join(", ", p.getServices())),
                "Voies sortantes : " + sorties};
        } else if (etat.voieSurvol != null) {
            Voie v = etat.voieSurvol;
            titre = v.getNom() + "  (" + v.getId() + ")";
            String type = v instanceof Piste ? "Piste " + ((Piste) v).getNiveau().name().toLowerCase()
                    : "Remontée " + ((Remontee) v).getType().name().toLowerCase();
            lignes = new String[] {type, v.getDepart().getNom() + "  →  " + v.getArrivee().getNom(),
                "Durée : " + Temps.format(v.getDureeTotale()) + (v instanceof Piste ? "   Longueur : " + ((Piste) v).getLongueurM() + " m" : ""),
                "État : " + (v.estOuverte() ? "ouverte" : "FERMÉE")};
        }
        if (titre == null) {
            return;
        }
        g.setFont(Ui.police(13f, true));
        int tw = g.getFontMetrics().stringWidth(titre);
        g.setFont(Ui.police(11.5f, false));
        for (String l : lignes) {
            tw = Math.max(tw, g.getFontMetrics().stringWidth(l));
        }
        int bw = tw + 28;
        int bh = 30 + lignes.length * 17 + 6;
        int bx = Math.min(w - bw - 10, sx + 18);
        int by = Math.min(h - bh - 10, sy + 18);
        g.setColor(new Color(6, 14, 28, 240));
        g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, 14, 14));
        g.setColor(new Color(150, 200, 255, 70));
        g.draw(new RoundRectangle2D.Double(bx + 0.5, by + 0.5, bw - 1, bh - 1, 14, 14));
        g.setFont(Ui.police(13f, true));
        g.setColor(Palette.TEXTE);
        g.drawString(titre, bx + 14, by + 22);
        g.setFont(Ui.police(11.5f, false));
        int yy = by + 42;
        for (String l : lignes) {
            g.setColor(l.contains("FERMÉE") ? Palette.ALERTE : Palette.TEXTE_DOUX);
            g.drawString(l, bx + 14, yy);
            yy += 17;
        }
    }

    private void peindreLegende(Graphics2D g, int w, int h) {
        // Bandeau en haut de la carte : il ne recouvre ni la mini-carte, ni les notifications, ni le panneau du mode.
        int droite = enMenu || mode == null ? 20 : mode.largeurPanneau() + 34;
        int gauche = enMenu ? 500 : 392;
        int dispo = Math.max(360, w - gauche - droite);
        g.setFont(Ui.police(17f, true));
        int tw = g.getFontMetrics().stringWidth(legende) + 60;
        g.setFont(Ui.police(13f, false));
        FontMetrics fm = g.getFontMetrics();
        String texte = sousLegende == null ? "" : sousLegende;
        int bw = Math.min(dispo, Math.max(tw, Math.min(dispo, fm.stringWidth(texte) + 60)));
        List<String> lignes = new java.util.ArrayList<>();
        StringBuilder cour = new StringBuilder();
        for (String mot : texte.split(" ")) {
            if (cour.length() > 0 && fm.stringWidth(cour + " " + mot) > bw - 60) {
                lignes.add(cour.toString());
                cour = new StringBuilder();
            }
            cour.append(cour.length() > 0 ? " " : "").append(mot);
        }
        if (cour.length() > 0) {
            lignes.add(cour.toString());
        }
        int bh = 52 + 19 * Math.max(1, lignes.size());
        int bx = gauche + (dispo - bw) / 2;
        int by = 68;
        g.setColor(new Color(6, 14, 28, 235));
        g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, 22, 22));
        g.setColor(Palette.alpha(Palette.GLACE, 130));
        g.draw(new RoundRectangle2D.Double(bx + 0.5, by + 0.5, bw - 1, bh - 1, 22, 22));
        g.setColor(Palette.GLACE);
        g.fill(new RoundRectangle2D.Double(bx + 16, by + 16, 5, bh - 32, 5, 5));
        g.setFont(Ui.police(17f, true));
        g.setColor(Palette.TEXTE);
        g.drawString(legende, bx + 34, by + 31);
        g.setFont(Ui.police(13f, false));
        g.setColor(Palette.TEXTE_DOUX);
        int y = by + 53;
        for (String l : lignes) {
            g.drawString(l, bx + 34, y);
            y += 19;
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(1360, 840);
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        if (barre.isVisible()) {
            barre.setBounds(0, 0, w, 56);
        }
        if (menu.isVisible()) {
            menu.setBounds(0, 0, 480, h);
        }
        if (mode != null && !enMenu) {
            int pw = mode.largeurPanneau();
            mode.panneau().setBounds(w - pw - 14, 68, pw, h - 68 - 14);
        }
        Dimension nd = notifications.getPreferredSize();
        int droite = mode == null || enMenu ? 0 : mode.largeurPanneau() + 14;
        notifications.setBounds(16, enMenu ? h - 300 : 68, Math.min(360, Math.max(0, w - droite - 40)),
                Math.min(nd.height, h - 90));
    }

    /** Arrête l'animation (fermeture de la fenêtre). */
    public void arreter() {
        boucle.stop();
    }

    /** @return composant racine des notifications (pour les tests) */
    public JComponent zoneNotifications() {
        return notifications;
    }

    /** @return police utilisée pour les petits textes (utilitaire) */
    public static Font policePetite() {
        return Ui.police(11f, false);
    }

    /** @return environnement partagé */
    public Environnement env() {
        return app.env;
    }
}
