package snowride.gui.moteur;

import java.util.Collection;
import java.util.List;

import snowride.model.Domaine;
import snowride.model.Point;

/**
 * Champ de hauteurs du relief (grille régulière). Le relief est construit à partir des
 * altitudes <b>réelles</b> des points du domaine : interpolation par distance inverse
 * pondérée (IDW), amortie sur les bords pour former une île, enrichie d'un bruit fractal,
 * puis les pistes et les plateformes des gares sont « creusées » dans la montagne.
 */
public final class Terrain {
    /** Nombre de cellules par côté. */
    public static final int N = 150;
    /** Hauteur minimale de la base. */
    public static final double ZBASE = 40;
    /** Amplitude entre la plus basse et la plus haute altitude. */
    public static final double ZPLAGE = 250;

    private final double[][] h = new double[N + 1][N + 1];
    private final int altMin;
    private final int altMax;
    private final Bruit bruit;

    /**
     * @param d     domaine
     * @param dis   disposition des points
     * @param bruit bruit déterministe
     */
    public Terrain(Domaine d, Disposition dis, Bruit bruit) {
        this.bruit = bruit;
        int mn = Integer.MAX_VALUE;
        int mx = Integer.MIN_VALUE;
        for (Point p : d.getPoints()) {
            mn = Math.min(mn, p.getAltitude());
            mx = Math.max(mx, p.getAltitude());
        }
        if (d.getPoints().isEmpty()) {
            mn = 0;
            mx = 1000;
        }
        this.altMin = mn;
        this.altMax = Math.max(mx, mn + 200);
        generer(d, dis);
    }

    /** @return hauteur monde associée à une altitude en mètres */
    public double zAlt(int altitude) {
        return ZBASE + (altitude - altMin) / (double) (altMax - altMin) * ZPLAGE;
    }

    /** @return hauteur du sommet p (plateforme de gare) */
    public double zSommet(Point p) {
        return zAlt(p.getAltitude());
    }

    private static double lisse(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private void generer(Domaine d, Disposition dis) {
        List<Point> pts = new java.util.ArrayList<>(d.getPoints());
        for (int i = 0; i <= N; i++) {
            for (int j = 0; j <= N; j++) {
                double u = i / (double) N;
                double v = j / (double) N;
                double num = 0;
                double den = 0;
                for (Point p : pts) {
                    double du = u - dis.u(p);
                    double dv = v - dis.v(p);
                    double w = 1.0 / Math.pow(du * du + dv * dv + 0.012, 1.25);
                    num += w * zSommet(p);
                    den += w;
                }
                double base = pts.isEmpty() ? ZBASE : num / den;
                double rel = Math.max(0, (base - ZBASE) / ZPLAGE);
                double bosses = (bruit.fbm(u * 5.5, v * 5.5, 5) - 0.5) * 120 * (0.35 + rel)
                        + (bruit.fbm(u * 14 + 9, v * 14 + 3, 3) - 0.5) * 26;
                double hauteur = base + bosses;
                double bord = Math.min(Math.min(u, 1 - u), Math.min(v, 1 - v));
                double e = lisse(0.0, 0.2, bord);
                double hBord = ZBASE * 0.75 + bruit.fbm(u * 8, v * 8, 3) * 25;
                h[i][j] = Math.max(ZBASE * 0.6, hBord + (hauteur - hBord) * e);
            }
        }
    }

    /**
     * Creuse les plateformes des gares et les pistes dans le relief.
     *
     * @param courbes pistes à creuser
     * @param sommets points du domaine
     * @param dis     disposition
     */
    public void creuser(Collection<CourbeVoie> courbes, Collection<Point> sommets, Disposition dis) {
        for (Point p : sommets) {
            appliquer(dis.u(p), dis.v(p), zSommet(p), 0.02, 0.055, 1.0);
        }
        for (CourbeVoie c : courbes) {
            for (int i = 0; i < CourbeVoie.ECHANTILLONS; i++) {
                appliquer(c.u(i), c.v(i), c.z(i), 0.011, 0.034, 0.96);
            }
        }
    }

    private void appliquer(double u, double v, double cible, double r0, double r1, double force) {
        int i0 = Math.max(0, (int) Math.floor((u - r1) * N));
        int i1 = Math.min(N, (int) Math.ceil((u + r1) * N));
        int j0 = Math.max(0, (int) Math.floor((v - r1) * N));
        int j1 = Math.min(N, (int) Math.ceil((v + r1) * N));
        for (int i = i0; i <= i1; i++) {
            for (int j = j0; j <= j1; j++) {
                double d = Math.hypot(i / (double) N - u, j / (double) N - v);
                double w = (1 - lisse(r0, r1, d)) * force;
                if (w > 0) {
                    h[i][j] += (cible - h[i][j]) * w;
                }
            }
        }
    }

    /** @return hauteur interpolée en (u, v) ∈ [0,1]² */
    public double hauteur(double u, double v) {
        double x = Math.max(0, Math.min(1, u)) * N;
        double y = Math.max(0, Math.min(1, v)) * N;
        int i = Math.min(N - 1, (int) x);
        int j = Math.min(N - 1, (int) y);
        double fx = x - i;
        double fy = y - j;
        double a = h[i][j] + (h[i + 1][j] - h[i][j]) * fx;
        double b = h[i][j + 1] + (h[i + 1][j + 1] - h[i][j + 1]) * fx;
        return a + (b - a) * fy;
    }

    /** @return valeur brute de la grille */
    public double brut(int i, int j) {
        return h[i][j];
    }

    /** @return pente locale (≈ 0 plat, 1 très raide) */
    public double pente(double u, double v) {
        double e = 1.0 / N;
        double gx = (hauteur(u + e, v) - hauteur(u - e, v)) / (2 * e * Projection.TAILLE);
        double gy = (hauteur(u, v + e) - hauteur(u, v - e)) / (2 * e * Projection.TAILLE);
        return Math.min(1, Math.hypot(gx, gy) * 1.4);
    }

    /** @return hauteur maximale du relief */
    public double hauteurMax() {
        double m = 0;
        for (double[] ligne : h) {
            for (double x : ligne) {
                m = Math.max(m, x);
            }
        }
        return m;
    }
}
