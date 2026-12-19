package snowride.gui.rendu;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import snowride.algo.Criteres;
import snowride.algo.trace.EtapeAlgo;
import snowride.algo.trace.Trace;
import snowride.gui.moteur.Camera;
import snowride.gui.moteur.Monde;
import snowride.gui.moteur.Projection;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Vue « mathématique » : le même domaine dessiné comme un graphe orienté pondéré.
 * Les positions viennent de la même disposition que la vue station (les sommets d'altitude
 * élevée sont en haut), ce qui rend la bascule entre les deux vues naturelle.
 * C'est cette vue qui montre, étape par étape, l'exécution réelle des algorithmes.
 */
public final class RenduGraphe {
    /** Rayon d'un sommet (en unités de base). */
    public static final double RAYON = 25;

    private final Monde monde;
    private final Map<Point, Point2D.Double> pos = new HashMap<>();
    private final Map<Voie, Double> courbure = new HashMap<>();
    private Criteres criteres = Criteres.parDefaut();

    /** @param monde monde dont on dessine le graphe */
    public RenduGraphe(Monde monde) {
        this.monde = monde;
        // Positions du graphe : on réutilise la disposition (même structure que la vue station), mais on
        // étire chaque axe pour bien occuper l'écran, puis on écarte les sommets trop proches.
        List<Point> pts = new java.util.ArrayList<>(monde.getDomaine().getPoints());
        int n = pts.size();
        double[] gx = new double[n];
        double[] gy = new double[n];
        double mnx = Double.MAX_VALUE;
        double mxx = -Double.MAX_VALUE;
        double mny = Double.MAX_VALUE;
        double mxy = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double[] q = monde.position(pts.get(i));
            gx[i] = q[0] - q[1];
            gy[i] = (q[0] + q[1]) - (q[2] - snowride.gui.moteur.Terrain.ZBASE) / 120.0;
            mnx = Math.min(mnx, gx[i]);
            mxx = Math.max(mxx, gx[i]);
            mny = Math.min(mny, gy[i]);
            mxy = Math.max(mxy, gy[i]);
        }
        double largeurG = Math.min(1700, 330 + 210 * Math.sqrt(Math.max(1, n)));
        double hauteurG = largeurG * 0.56;
        for (int i = 0; i < n; i++) {
            gx[i] = (gx[i] - (mnx + mxx) / 2) / Math.max(1e-6, mxx - mnx) * largeurG;
            gy[i] = (gy[i] - (mny + mxy) / 2) / Math.max(1e-6, mxy - mny) * hauteurG;
        }
        double dmin = 118;
        for (int pass = 0; pass < 300; pass++) {
            boolean bouge = false;
            for (int i = 0; i < n; i++) {
                for (int j2 = i + 1; j2 < n; j2++) {
                    double ex = gx[i] - gx[j2];
                    double ey = gy[i] - gy[j2];
                    double d = Math.hypot(ex, ey);
                    if (d < dmin) {
                        if (d < 1e-6) {
                            ex = 1;
                            ey = 0.3;
                            d = Math.hypot(ex, ey);
                        }
                        double dep = (dmin - d) / 2 + 0.2;
                        gx[i] += ex / d * dep;
                        gy[i] += ey / d * dep;
                        gx[j2] -= ex / d * dep;
                        gy[j2] -= ey / d * dep;
                        bouge = true;
                    }
                }
            }
            if (!bouge) {
                break;
            }
        }
        for (int i = 0; i < n; i++) {
            pos.put(pts.get(i), new Point2D.Double(gx[i], gy[i]));
        }
        Map<String, Integer> compte = new HashMap<>();
        for (Voie v : monde.getDomaine().getVoies()) {
            String a = v.getDepart().getId();
            String b = v.getArrivee().getId();
            String cle = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            int k = compte.merge(cle, 1, Integer::sum) - 1;
            double signe = a.compareTo(b) < 0 ? 1 : -1;
            // sens opposés = courbures opposées ; parallèles = courbures croissantes
            courbure.put(v, signe * (26 + 22 * k));
        }
    }

    /** Fixe les critères utilisés pour afficher les poids des arcs. */
    public void setCriteres(Criteres c) {
        this.criteres = c;
    }

    /** @return position de base du sommet p */
    public Point2D.Double base(Point p) {
        return pos.get(p);
    }

    /** @return centre et étendue : {minX, minY, maxX, maxY} */
    public double[] limites() {
        double mnx = Double.MAX_VALUE;
        double mny = Double.MAX_VALUE;
        double mxx = -Double.MAX_VALUE;
        double mxy = -Double.MAX_VALUE;
        for (Point2D.Double q : pos.values()) {
            mnx = Math.min(mnx, q.x);
            mny = Math.min(mny, q.y);
            mxx = Math.max(mxx, q.x);
            mxy = Math.max(mxy, q.y);
        }
        return new double[] {mnx - 60, mny - 60, mxx + 60, mxy + 60};
    }

    /** @return le sommet sous (ex, ey) en espace écran, ou null */
    public Point pointSous(Camera cam, double ex, double ey) {
        Point meilleur = null;
        double dm = RAYON * cam.getZoom() + 6;
        for (Map.Entry<Point, Point2D.Double> en : pos.entrySet()) {
            Point2D.Double s = cam.versEcran(en.getValue().x, en.getValue().y);
            double d = Math.hypot(s.x - ex, s.y - ey);
            if (d < dm) {
                dm = d;
                meilleur = en.getKey();
            }
        }
        return meilleur;
    }

    /** @return l'arc sous (ex, ey), ou null */
    public Voie voieSous(Camera cam, double ex, double ey) {
        Voie meilleure = null;
        double dm = 9;
        for (Voie v : monde.getDomaine().getVoies()) {
            QuadCurve2D.Double c = arc(v);
            for (int i = 1; i < 20; i++) {
                double t = i / 20.0;
                double x = (1 - t) * (1 - t) * c.x1 + 2 * (1 - t) * t * c.ctrlx + t * t * c.x2;
                double y = (1 - t) * (1 - t) * c.y1 + 2 * (1 - t) * t * c.ctrly + t * t * c.y2;
                Point2D.Double s = cam.versEcran(x, y);
                double d = Math.hypot(s.x - ex, s.y - ey);
                if (d < dm) {
                    dm = d;
                    meilleure = v;
                }
            }
        }
        return meilleure;
    }

    private QuadCurve2D.Double arc(Voie v) {
        Point2D.Double a = pos.get(v.getDepart());
        Point2D.Double b = pos.get(v.getArrivee());
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double len = Math.max(1, Math.hypot(dx, dy));
        double nx = -dy / len;
        double ny = dx / len;
        double k = courbure.getOrDefault(v, 24.0);
        double mx = (a.x + b.x) / 2 + nx * k;
        double my = (a.y + b.y) / 2 + ny * k;
        // les extrémités sont ramenées sur le bord des disques
        double[] da = {mx - a.x, my - a.y};
        double[] db = {mx - b.x, my - b.y};
        double la = Math.max(1, Math.hypot(da[0], da[1]));
        double lb = Math.max(1, Math.hypot(db[0], db[1]));
        return new QuadCurve2D.Double(a.x + da[0] / la * RAYON, a.y + da[1] / la * RAYON, mx, my,
                b.x + db[0] / lb * (RAYON + 4), b.y + db[1] / lb * (RAYON + 4));
    }

    /**
     * Dessine le graphe.
     *
     * @param g0  contexte
     * @param w   largeur
     * @param h   hauteur
     * @param cam caméra de la vue graphe
     * @param e   état (étape d'algorithme, sélection)
     */
    public void dessiner(Graphics2D g0, int w, int h, Camera cam, EtatVue e) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(8, 16, 30), 0, h, new Color(16, 34, 58)));
        g.fillRect(0, 0, w, h);
        Graphics2D m = (Graphics2D) g.create();
        m.transform(cam.transformation());
        grille(m, cam, w, h);
        EtapeAlgo s = e.etapeAlgo;
        double pulse = 0.5 + 0.5 * Math.sin(e.temps * 6);
        for (Voie v : monde.getDomaine().getVoies()) {
            arc(m, v, e, s, pulse);
        }
        for (Point p : monde.getDomaine().getPoints()) {
            sommet(m, p, e, s, pulse);
        }
        m.dispose();
        // étiquettes de poids en espace écran (texte net)
        Font f = new Font("SansSerif", Font.BOLD, 11);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        for (Voie v : monde.getDomaine().getVoies()) {
            QuadCurve2D.Double c = arc(v);
            double mx = 0.25 * c.x1 + 0.5 * c.ctrlx + 0.25 * c.x2;
            double my = 0.25 * c.y1 + 0.5 * c.ctrly + 0.25 * c.y2;
            Point2D.Double sc = cam.versEcran(mx, my);
            String txt = Trace.fmt(criteres.cout(v));
            boolean actif = s != null && (v.equals(s.arcActif) || s.chemin.contains(v));
            double tw = fm.stringWidth(txt) + 10;
            g.setColor(actif ? new Color(255, 214, 110, 240) : new Color(12, 26, 46, 215));
            g.fill(new RoundRectangle2D.Double(sc.x - tw / 2, sc.y - 8.5, tw, 17, 9, 9));
            g.setColor(actif ? new Color(20, 24, 36) : (v.estOuverte() ? Palette.TEXTE : Palette.ALERTE));
            g.drawString(txt, (float) (sc.x - fm.stringWidth(txt) / 2.0), (float) (sc.y + 4));
        }
        Font fp = new Font("SansSerif", Font.BOLD, 11);
        Font fe = new Font("SansSerif", Font.BOLD, 12);
        for (Point p : monde.getDomaine().getPoints()) {
            Point2D.Double sc = cam.versEcran(pos.get(p).x, pos.get(p).y);
            double r = RAYON * cam.getZoom();
            g.setFont(fp);
            FontMetrics fm2 = g.getFontMetrics();
            String id = p.getId().length() > 8 ? p.getId().substring(0, 8) : p.getId();
            g.setFont(id.length() > 5 ? new Font("SansSerif", Font.BOLD, 9) : fp);
            fm2 = g.getFontMetrics();
            g.setColor(Palette.TEXTE);
            g.drawString(id, (float) (sc.x - fm2.stringWidth(id) / 2.0), (float) (sc.y + 4));
            if (cam.getZoom() > 0.45 && e.afficherNoms) {
                g.setColor(Palette.TEXTE_DOUX);
                g.drawString(p.getNom(), (float) (sc.x - fm2.stringWidth(p.getNom()) / 2.0), (float) (sc.y + r + 14));
            }
            String et = s != null ? s.etiquettes.get(p) : null;
            if (et != null) {
                g.setFont(fe);
                FontMetrics fm3 = g.getFontMetrics();
                double tw = fm3.stringWidth(et) + 12;
                g.setColor(new Color(255, 205, 86, 245));
                g.fill(new RoundRectangle2D.Double(sc.x - tw / 2, sc.y - r - 24, tw, 18, 10, 10));
                g.setColor(new Color(24, 26, 38));
                g.drawString(et, (float) (sc.x - fm3.stringWidth(et) / 2.0), (float) (sc.y - r - 11));
            }
        }
        g.dispose();
    }

    private void grille(Graphics2D g, Camera cam, int w, int h) {
        Point2D.Double a = cam.versBase(0, 0, false);
        Point2D.Double b = cam.versBase(w, h, false);
        double pas = 100;
        g.setStroke(new BasicStroke((float) (1 / Math.max(0.3, cam.getZoom()))));
        g.setColor(new Color(60, 100, 150, 28));
        for (double x = Math.floor(a.x / pas) * pas; x < b.x; x += pas) {
            g.draw(new Line2D.Double(x, a.y, x, b.y));
        }
        for (double y = Math.floor(a.y / pas) * pas; y < b.y; y += pas) {
            g.draw(new Line2D.Double(a.x, y, b.x, y));
        }
    }

    private void arc(Graphics2D g, Voie v, EtatVue e, EtapeAlgo s, double pulse) {
        QuadCurve2D.Double c = arc(v);
        boolean ouverte = v.estOuverte();
        Color col = v instanceof Piste ? Palette.niveau(((Piste) v).getNiveau()) : new Color(150, 175, 205);
        if (v instanceof Piste && ((Piste) v).getNiveau() == snowride.model.Niveau.NOIRE) {
            col = new Color(120, 126, 150);
        }
        float larg = 2.2f;
        Color tr = col;
        if (!ouverte) {
            tr = new Color(190, 70, 70, 190);
        }
        if (s != null) {
            if (s.predecesseurs.containsValue(v)) {
                g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(91, 192, 235, 80));
                g.draw(c);
                tr = new Color(120, 210, 255);
                larg = 3.4f;
            }
            if (s.arcsMarques.contains(v)) {
                g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(235, 60, 70, 110));
                g.draw(c);
                tr = new Color(255, 110, 110);
            }
            if (s.chemin.contains(v)) {
                g.setStroke(new BasicStroke(11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 205, 86, 110));
                g.draw(c);
                tr = new Color(255, 226, 140);
                larg = 4f;
            }
            if (v.equals(s.arcActif)) {
                g.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 240, 120, (int) (60 + 90 * pulse)));
                g.draw(c);
                tr = new Color(255, 250, 190);
                larg = 4.4f;
            }
        }
        if (e.itineraire != null && e.itineraire.contains(v) && s == null) {
            g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(91, 192, 235, 90));
            g.draw(c);
            larg = 3.6f;
            tr = Color.WHITE;
        }
        if (v == e.fermetureSimulee) {
            g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(235, 60, 70, (int) (60 + 70 * pulse)));
            g.draw(c);
        }
        if (v == e.voieSurvol || v == e.voieSelectionnee) {
            g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 70));
            g.draw(c);
        }
        boolean tiret = v instanceof snowride.model.Remontee || !ouverte;
        g.setStroke(tiret ? new BasicStroke(larg, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {7f, 5f}, 0f)
                : new BasicStroke(larg, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(tr);
        g.draw(c);
        // pointe de flèche à l'arrivée
        double dx = c.x2 - c.ctrlx;
        double dy = c.y2 - c.ctrly;
        double l = Math.max(1e-6, Math.hypot(dx, dy));
        dx /= l;
        dy /= l;
        double ax = c.x2;
        double ay = c.y2;
        Path2D.Double fl = new Path2D.Double();
        fl.moveTo(ax, ay);
        fl.lineTo(ax - dx * 11 - dy * 5.2, ay - dy * 11 + dx * 5.2);
        fl.lineTo(ax - dx * 11 + dy * 5.2, ay - dy * 11 - dx * 5.2);
        fl.closePath();
        g.setStroke(new BasicStroke(1f));
        g.setColor(tr);
        g.fill(fl);
    }

    private void sommet(Graphics2D g, Point p, EtatVue e, EtapeAlgo s, double pulse) {
        Point2D.Double q = pos.get(p);
        Color fond = new Color(22, 48, 80);
        Color bord = new Color(91, 192, 235);
        boolean courant = false;
        if (s != null) {
            for (int k = 0; k < s.groupes.size(); k++) {
                if (s.groupes.get(k).contains(p)) {
                    bord = grp(k);
                    fond = Palette.melange(new Color(22, 48, 80), grp(k), 0.45);
                }
            }
            if (s.traites.contains(p)) {
                fond = new Color(36, 120, 84);
                bord = new Color(88, 214, 141);
            } else if (s.decouverts.contains(p)) {
                fond = new Color(150, 96, 40);
                bord = new Color(244, 162, 89);
            }
            courant = p.equals(s.courant);
        }
        if (p.equals(e.depart)) {
            bord = new Color(88, 214, 141);
        }
        if (p.equals(e.arrivee)) {
            bord = new Color(244, 162, 89);
        }
        if (e.inaccessibles.contains(p)) {
            fond = new Color(120, 30, 40);
            bord = new Color(235, 87, 87);
        } else if (e.sansRetour.contains(p)) {
            fond = new Color(130, 80, 20);
            bord = new Color(255, 160, 40);
        }
        if (courant) {
            g.setColor(new Color(255, 255, 255, (int) (60 + 90 * pulse)));
            double rr = RAYON + 9 + 4 * pulse;
            g.fill(new Ellipse2D.Double(q.x - rr, q.y - rr, rr * 2, rr * 2));
            fond = new Color(60, 90, 130);
            bord = Color.WHITE;
        }
        double r = RAYON + (p.equals(e.survol) ? 3 : 0);
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(q.x - r + 2, q.y - r + 3, r * 2, r * 2));
        g.setColor(fond);
        g.fill(new Ellipse2D.Double(q.x - r, q.y - r, r * 2, r * 2));
        g.setColor(bord);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(q.x - r, q.y - r, r * 2, r * 2));
    }

    private static Color grp(int k) {
        Color[] c = {new Color(91, 192, 235), new Color(244, 162, 89), new Color(130, 220, 150), new Color(200, 140, 240),
            new Color(250, 120, 140), new Color(240, 220, 100), new Color(120, 160, 250)};
        return c[k % c.length];
    }
}
