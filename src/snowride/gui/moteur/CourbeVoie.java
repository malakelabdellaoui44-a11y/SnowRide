package snowride.gui.moteur;

import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import snowride.model.Point;

/**
 * Tracé d'une voie dans le monde : suite de points (u, v, z) régulièrement espacés le long de
 * la courbe. Une piste est une courbe sinueuse (spline de Catmull-Rom passant par des points
 * de contrôle décalés par un bruit déterministe) ; une remontée est un câble presque droit.
 * Le paramètre {@code f ∈ [0, 1]} représente la fraction de la longueur parcourue.
 */
public final class CourbeVoie {
    /** Nombre d'échantillons par courbe. */
    public static final int ECHANTILLONS = 72;

    private final double[] u = new double[ECHANTILLONS];
    private final double[] v = new double[ECHANTILLONS];
    private final double[] z = new double[ECHANTILLONS];
    private final boolean remontee;
    private double longueurBase;

    private CourbeVoie(boolean remontee) {
        this.remontee = remontee;
    }

    /** @return true pour un câble de remontée */
    public boolean estRemontee() {
        return remontee;
    }

    /**
     * Construit le tracé d'une voie.
     *
     * @param a            point de départ
     * @param b            point d'arrivée
     * @param dis          disposition (positions u, v)
     * @param zA           hauteur du départ
     * @param zB           hauteur de l'arrivée
     * @param remontee     true pour une remontée
     * @param rang         rang de cette voie parmi les voies parallèles (même départ/arrivée)
     * @param nbParalleles nombre de voies parallèles
     * @param bruit        bruit déterministe
     * @param graine       graine propre à la voie
     * @return la courbe
     */
    public static CourbeVoie construire(Point a, Point b, Disposition dis, double zA, double zB,
                                        boolean remontee, int rang, int nbParalleles, Bruit bruit, int graine) {
        CourbeVoie c = new CourbeVoie(remontee);
        double ua = dis.u(a);
        double va = dis.v(a);
        double ub = dis.u(b);
        double vb = dis.v(b);
        double dx = ub - ua;
        double dy = vb - va;
        double len = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy));
        double nx = -dy / len;
        double ny = dx / len;
        double decalageParallele = (rang - (nbParalleles - 1) / 2.0) * 0.022;
        int nCtrl = remontee ? 2 : Math.max(4, (int) Math.round(len / 0.06) + 2);
        List<double[]> ctrl = new ArrayList<>();
        for (int i = 0; i < nCtrl; i++) {
            double t = i / (double) (nCtrl - 1);
            double fenetre = Math.sin(Math.PI * t); // 0 aux extrémités : la voie touche bien les points
            double amp = remontee ? 0 : 0.55 * len * Math.min(0.55, 0.2 + len);
            double off = (bruit.valeur(graine * 3.7 + i * 1.9, graine * 1.3) - 0.5) * 2 * amp * fenetre
                    + Math.sin(t * Math.PI * (2 + graine % 3) + graine) * 0.012 * fenetre * (remontee ? 0 : 1);
            off += decalageParallele * fenetre;
            ctrl.add(new double[] {ua + dx * t + nx * off, va + dy * t + ny * off});
        }
        // Catmull-Rom -> échantillonnage dense, puis ré-échantillonnage à pas constant
        List<double[]> dense = new ArrayList<>();
        int sub = 24;
        for (int i = 0; i < nCtrl - 1; i++) {
            double[] p0 = ctrl.get(Math.max(0, i - 1));
            double[] p1 = ctrl.get(i);
            double[] p2 = ctrl.get(i + 1);
            double[] p3 = ctrl.get(Math.min(nCtrl - 1, i + 2));
            for (int k = 0; k < sub; k++) {
                double s = k / (double) sub;
                dense.add(new double[] {cr(p0[0], p1[0], p2[0], p3[0], s), cr(p0[1], p1[1], p2[1], p3[1], s)});
            }
        }
        dense.add(ctrl.get(nCtrl - 1));
        double[] cum = new double[dense.size()];
        for (int i = 1; i < dense.size(); i++) {
            cum[i] = cum[i - 1] + Math.hypot(dense.get(i)[0] - dense.get(i - 1)[0], dense.get(i)[1] - dense.get(i - 1)[1]);
        }
        double total = Math.max(1e-9, cum[cum.length - 1]);
        int j = 0;
        for (int i = 0; i < ECHANTILLONS; i++) {
            double cible = total * i / (ECHANTILLONS - 1);
            while (j < cum.length - 2 && cum[j + 1] < cible) {
                j++;
            }
            double seg = Math.max(1e-12, cum[j + 1] - cum[j]);
            double w = Math.max(0, Math.min(1, (cible - cum[j]) / seg));
            c.u[i] = dense.get(j)[0] + (dense.get(j + 1)[0] - dense.get(j)[0]) * w;
            c.v[i] = dense.get(j)[1] + (dense.get(j + 1)[1] - dense.get(j)[1]) * w;
            double t = i / (double) (ECHANTILLONS - 1);
            c.z[i] = zA + (zB - zA) * (remontee ? t : t * t * (3 - 2 * t) * 0.35 + t * 0.65);
        }
        c.recalculerLongueur();
        return c;
    }

    private static double cr(double p0, double p1, double p2, double p3, double t) {
        return 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t
                + (-p0 + 3 * p1 - 3 * p2 + p3) * t * t * t);
    }

    private void recalculerLongueur() {
        double l = 0;
        for (int i = 1; i < ECHANTILLONS; i++) {
            l += Math.hypot(Projection.sx(u[i], v[i]) - Projection.sx(u[i - 1], v[i - 1]),
                    Projection.sy(u[i], v[i], z[i]) - Projection.sy(u[i - 1], v[i - 1], z[i - 1]));
        }
        longueurBase = l;
    }

    /** Remplace les hauteurs (utilisé pour les câbles de remontées après le relief). */
    public void fixerHauteurs(double[] nouvelles) {
        System.arraycopy(nouvelles, 0, z, 0, ECHANTILLONS);
        recalculerLongueur();
    }

    /** @return abscisse monde de l'échantillon i */
    public double u(int i) {
        return u[i];
    }

    /** @return ordonnée monde de l'échantillon i */
    public double v(int i) {
        return v[i];
    }

    /** @return hauteur de l'échantillon i */
    public double z(int i) {
        return z[i];
    }

    /** @return longueur du tracé à l'écran de base (en pixels) */
    public double getLongueurBase() {
        return longueurBase;
    }

    /**
     * Position interpolée.
     *
     * @param f fraction de la longueur, entre 0 et 1
     * @return {u, v, z}
     */
    public double[] position(double f) {
        double x = Math.max(0, Math.min(1, f)) * (ECHANTILLONS - 1);
        int i = Math.min(ECHANTILLONS - 2, (int) x);
        double w = x - i;
        return new double[] {u[i] + (u[i + 1] - u[i]) * w, v[i] + (v[i + 1] - v[i]) * w, z[i] + (z[i + 1] - z[i]) * w};
    }

    /**
     * Position en coordonnées de base.
     *
     * @param f fraction
     * @param dz élévation supplémentaire (sprite au-dessus du sol)
     * @return point de base
     */
    public Point2D.Double base(double f, double dz) {
        double[] p = position(f);
        return Projection.projeter(p[0], p[1], p[2] + dz);
    }

    /**
     * Direction locale (en base) sous forme d'angle, utile pour orienter un skieur.
     *
     * @param f fraction
     * @return angle en radians
     */
    public double angle(double f) {
        Point2D.Double a = base(Math.max(0, f - 0.02), 0);
        Point2D.Double b = base(Math.min(1, f + 0.02), 0);
        return Math.atan2(b.y - a.y, b.x - a.x);
    }

    /**
     * Chemin de base du tracé entre deux fractions.
     *
     * @param f0 début
     * @param f1 fin
     * @param dz élévation
     * @return chemin Java2D
     */
    public Path2D.Double chemin(double f0, double f1, double dz) {
        Path2D.Double p = new Path2D.Double();
        int pas = Math.max(2, (int) Math.ceil(Math.abs(f1 - f0) * (ECHANTILLONS - 1)) * 2);
        for (int i = 0; i <= pas; i++) {
            Point2D.Double q = base(f0 + (f1 - f0) * i / pas, dz);
            if (i == 0) {
                p.moveTo(q.x, q.y);
            } else {
                p.lineTo(q.x, q.y);
            }
        }
        return p;
    }

    /** @return chemin complet */
    public Path2D.Double chemin(double dz) {
        return chemin(0, 1, dz);
    }
}
