package snowride.gui.moteur;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import snowride.model.Domaine;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Calcule automatiquement la position plane (u, v) ∈ [0, 1]² de chaque point d'un domaine.
 * Le domaine ne contient aucune coordonnée : le placement est donc <b>déduit de la structure du
 * graphe</b>, ce qui le rend valable pour n'importe quel fichier chargé.
 * <ol>
 *   <li>Algorithme de Fruchterman-Reingold : les points se repoussent, les voies agissent comme des ressorts.</li>
 *   <li>Une force « d'altitude » pousse les sommets hauts vers le fond de la scène et les bas vers l'avant.</li>
 *   <li>Une relaxation finale impose une distance minimale (aucun chevauchement).</li>
 * </ol>
 * Le résultat est déterministe (graine = nom du domaine), donc identique à chaque lancement.
 */
public final class Disposition {
    /** Distance minimale entre deux points (en unités de [0,1]). */
    public static final double DISTANCE_MIN = 0.075;

    private final Map<Point, double[]> positions = new HashMap<>();

    /**
     * @param d domaine à placer
     */
    public Disposition(Domaine d) {
        calculer(d);
    }

    /**
     * @param p point
     * @return {u, v} dans [0,1]²
     */
    public double[] get(Point p) {
        return positions.get(p);
    }

    /** @return abscisse normalisée de p */
    public double u(Point p) {
        return positions.get(p)[0];
    }

    /** @return ordonnée normalisée de p */
    public double v(Point p) {
        return positions.get(p)[1];
    }

    private void calculer(Domaine d) {
        List<Point> pts = new java.util.ArrayList<>(d.getPoints());
        int n = pts.size();
        if (n == 0) {
            return;
        }
        if (n == 1) {
            positions.put(pts.get(0), new double[] {0.5, 0.5});
            return;
        }
        Random rnd = new Random(Bruit.graineDe(d.getNom()) ^ n);
        int altMin = Integer.MAX_VALUE;
        int altMax = Integer.MIN_VALUE;
        for (Point p : pts) {
            altMin = Math.min(altMin, p.getAltitude());
            altMax = Math.max(altMax, p.getAltitude());
        }
        double plage = Math.max(1, altMax - altMin);
        double[] x = new double[n];
        double[] y = new double[n];
        double[] cible = new double[n];
        Map<Point, Integer> idx = new HashMap<>();
        for (int i = 0; i < n; i++) {
            Point p = pts.get(i);
            idx.put(p, i);
            double h = (p.getAltitude() - altMin) / plage;
            cible[i] = 0.12 + 0.76 * (1 - h);
            double s = cible[i];
            x[i] = s + (rnd.nextDouble() - 0.5) * 0.5;
            y[i] = s + (rnd.nextDouble() - 0.5) * 0.5;
        }
        // arêtes non orientées distinctes
        boolean[][] lien = new boolean[n][n];
        for (Voie v : d.getVoies()) {
            int a = idx.get(v.getDepart());
            int b = idx.get(v.getArrivee());
            if (a != b) {
                lien[a][b] = true;
                lien[b][a] = true;
            }
        }
        double k = 0.9 / Math.sqrt(n);
        double temperature = 0.12;
        int iterations = 450;
        for (int it = 0; it < iterations; it++) {
            double[] dx = new double[n];
            double[] dy = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double ex = x[i] - x[j];
                    double ey = y[i] - y[j];
                    double dist = Math.max(1e-4, Math.sqrt(ex * ex + ey * ey));
                    double rep = k * k / dist;
                    dx[i] += ex / dist * rep;
                    dy[i] += ey / dist * rep;
                    dx[j] -= ex / dist * rep;
                    dy[j] -= ey / dist * rep;
                    if (lien[i][j]) {
                        double att = dist * dist / k;
                        dx[i] -= ex / dist * att;
                        dy[i] -= ey / dist * att;
                        dx[j] += ex / dist * att;
                        dy[j] += ey / dist * att;
                    }
                }
            }
            for (int i = 0; i < n; i++) {
                // force d'altitude le long de la diagonale (fond -> avant de la scène isométrique)
                double s = (x[i] + y[i]) / 2;
                double f = (cible[i] - s) * 1.6;
                dx[i] += f;
                dy[i] += f;
                // léger rappel vers le centre pour éviter la dérive
                dx[i] += (0.5 - x[i]) * 0.08;
                dy[i] += (0.5 - y[i]) * 0.08;
                double norme = Math.max(1e-6, Math.sqrt(dx[i] * dx[i] + dy[i] * dy[i]));
                double pas = Math.min(norme, temperature);
                x[i] = clamp(x[i] + dx[i] / norme * pas);
                y[i] = clamp(y[i] + dy[i] / norme * pas);
            }
            temperature = Math.max(0.002, temperature * 0.985);
        }
        // normalisation dans [0.1, 0.9]
        normaliser(x, 0.11, 0.89);
        normaliser(y, 0.11, 0.89);
        // relaxation : distance minimale
        double dmin = Math.min(DISTANCE_MIN, 0.55 / Math.sqrt(n));
        for (int pass = 0; pass < 200; pass++) {
            boolean bouge = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double ex = x[i] - x[j];
                    double ey = y[i] - y[j];
                    double dist = Math.sqrt(ex * ex + ey * ey);
                    if (dist < dmin) {
                        if (dist < 1e-6) {
                            ex = rnd.nextDouble() - 0.5;
                            ey = rnd.nextDouble() - 0.5;
                            dist = Math.sqrt(ex * ex + ey * ey);
                        }
                        double dep = (dmin - dist) / 2 + 1e-4;
                        x[i] = clamp2(x[i] + ex / dist * dep);
                        y[i] = clamp2(y[i] + ey / dist * dep);
                        x[j] = clamp2(x[j] - ex / dist * dep);
                        y[j] = clamp2(y[j] - ey / dist * dep);
                        bouge = true;
                    }
                }
            }
            if (!bouge) {
                break;
            }
        }
        for (int i = 0; i < n; i++) {
            positions.put(pts.get(i), new double[] {x[i], y[i]});
        }
    }

    private static double clamp(double a) {
        return Math.max(0.0, Math.min(1.0, a));
    }

    private static double clamp2(double a) {
        return Math.max(0.07, Math.min(0.93, a));
    }

    private static void normaliser(double[] t, double lo, double hi) {
        double mn = Double.MAX_VALUE;
        double mx = -Double.MAX_VALUE;
        for (double a : t) {
            mn = Math.min(mn, a);
            mx = Math.max(mx, a);
        }
        double r = Math.max(1e-6, mx - mn);
        for (int i = 0; i < t.length; i++) {
            t[i] = lo + (t[i] - mn) / r * (hi - lo);
        }
    }
}
