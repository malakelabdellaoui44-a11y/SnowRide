package snowride.gui.moteur;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import snowride.model.Domaine;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Voie;

/**
 * Le « monde » 3D d'un domaine : positions des points, relief, tracé de chaque voie et décor.
 * Il est entièrement calculé à partir du {@link Domaine} chargé : aucune coordonnée n'est écrite
 * à la main, donc tout domaine (existant ou nouveau fichier) obtient automatiquement sa station.
 */
public final class Monde {
    private static final int G = 220;

    private final Domaine domaine;
    private final Disposition disposition;
    private final Terrain terrain;
    private final Bruit bruit;
    private final Map<Voie, CourbeVoie> courbes = new LinkedHashMap<>();
    private final Map<Voie, List<double[]>> pylones = new HashMap<>();
    private final List<Decor.Arbre> arbres = new ArrayList<>();
    private final List<Decor.Rocher> rochers = new ArrayList<>();
    private final List<Decor.Chalet> chalets = new ArrayList<>();
    private final boolean[][] occupe = new boolean[G][G];

    /** @param d domaine à représenter */
    public Monde(Domaine d) {
        this.domaine = d;
        this.bruit = new Bruit(Bruit.graineDe(d.getNom()));
        this.disposition = new Disposition(d);
        this.terrain = new Terrain(d, disposition, bruit);
        construireCourbes();
        terrain.creuser(courbes.values(), d.getPoints(), disposition);
        ajusterCables();
        marquerOccupation();
        semer(d);
    }

    private void construireCourbes() {
        Map<String, List<Voie>> groupes = new HashMap<>();
        for (Voie v : domaine.getVoies()) {
            String a = v.getDepart().getId();
            String b = v.getArrivee().getId();
            String cle = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            groupes.computeIfAbsent(cle, k -> new ArrayList<>()).add(v);
        }
        int n = 0;
        for (Voie v : domaine.getVoies()) {
            String a = v.getDepart().getId();
            String b = v.getArrivee().getId();
            String cle = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            List<Voie> g = groupes.get(cle);
            int rang = g.indexOf(v);
            courbes.put(v, CourbeVoie.construire(v.getDepart(), v.getArrivee(), disposition,
                    terrain.zSommet(v.getDepart()), terrain.zSommet(v.getArrivee()), v instanceof Remontee,
                    rang, g.size(), bruit, 7 + n++));
        }
    }

    private void ajusterCables() {
        for (Map.Entry<Voie, CourbeVoie> e : courbes.entrySet()) {
            if (!(e.getKey() instanceof Remontee)) {
                continue;
            }
            CourbeVoie c = e.getValue();
            double[] z = new double[CourbeVoie.ECHANTILLONS];
            for (int i = 0; i < z.length; i++) {
                double sol = terrain.hauteur(c.u(i), c.v(i));
                double ligne = c.z(i) + 14;
                z[i] = Math.max(ligne, sol + 22);
            }
            for (int pass = 0; pass < 6; pass++) { // lissage du câble
                for (int i = 1; i < z.length - 1; i++) {
                    z[i] = (z[i - 1] + 2 * z[i] + z[i + 1]) / 4;
                }
            }
            z[0] = terrain.hauteur(c.u(0), c.v(0)) + 16;
            z[z.length - 1] = terrain.hauteur(c.u(z.length - 1), c.v(z.length - 1)) + 16;
            c.fixerHauteurs(z);
            List<double[]> py = new ArrayList<>();
            int nb = Math.max(2, (int) Math.round(c.getLongueurBase() / 150));
            for (int k = 0; k <= nb; k++) {
                double f = k / (double) nb;
                double[] p = c.position(f);
                py.add(new double[] {p[0], p[1], terrain.hauteur(p[0], p[1]), p[2], f});
            }
            pylones.put(e.getKey(), py);
        }
    }

    private void marquer(double u, double v, double r) {
        int cr = (int) Math.ceil(r * G);
        int ci = (int) Math.round(u * G);
        int cj = (int) Math.round(v * G);
        for (int i = ci - cr; i <= ci + cr; i++) {
            for (int j = cj - cr; j <= cj + cr; j++) {
                if (i >= 0 && j >= 0 && i < G && j < G && Math.hypot(i - ci, j - cj) <= cr) {
                    occupe[i][j] = true;
                }
            }
        }
    }

    private boolean estOccupe(double u, double v) {
        int i = (int) Math.round(u * G);
        int j = (int) Math.round(v * G);
        return i < 0 || j < 0 || i >= G || j >= G || occupe[i][j];
    }

    private void marquerOccupation() {
        for (CourbeVoie c : courbes.values()) {
            for (int i = 0; i < CourbeVoie.ECHANTILLONS; i++) {
                marquer(c.u(i), c.v(i), c.estRemontee() ? 0.014 : 0.026);
            }
        }
        for (Point p : domaine.getPoints()) {
            marquer(disposition.u(p), disposition.v(p), 0.045);
        }
    }

    private void semer(Domaine d) {
        Random rnd = new Random(Bruit.graineDe(d.getNom()) + 99);
        // chalets autour des points
        for (Point p : d.getPoints()) {
            double rel = (terrain.zSommet(p) - Terrain.ZBASE) / Terrain.ZPLAGE;
            int nb = !p.getServices().isEmpty() ? 5 : (rel < 0.55 ? 2 : 1);
            int essais = 0;
            int poses = 0;
            while (poses < nb && essais++ < 60) {
                double ang = rnd.nextDouble() * Math.PI * 2;
                double r = 0.05 + rnd.nextDouble() * 0.045;
                double u = disposition.u(p) + Math.cos(ang) * r;
                double v = disposition.v(p) + Math.sin(ang) * r;
                if (u < 0.05 || v < 0.05 || u > 0.95 || v > 0.95 || terrain.pente(u, v) > 0.5) {
                    continue;
                }
                if (chaletTropProche(u, v)) {
                    continue;
                }
                if (estOccupe(u, v) && essais < 40) {
                    continue;
                }
                chalets.add(new Decor.Chalet(u, v, terrain.hauteur(u, v), 0.85 + rnd.nextDouble() * 0.5,
                        rnd.nextInt(3), rnd.nextInt(2)));
                marquer(u, v, 0.014);
                poses++;
            }
        }
        // forêt et rochers
        double pas = 0.0085;
        for (double u = 0.03; u < 0.97; u += pas) {
            for (double v = 0.03; v < 0.97; v += pas) {
                double uu = u + (rnd.nextDouble() - 0.5) * pas * 1.4;
                double vv = v + (rnd.nextDouble() - 0.5) * pas * 1.4;
                if (estOccupe(uu, vv)) {
                    continue;
                }
                double z = terrain.hauteur(uu, vv);
                double rel = (z - Terrain.ZBASE) / Terrain.ZPLAGE;
                double pente = terrain.pente(uu, vv);
                double foret = bruit.fbm(uu * 6.5 + 3, vv * 6.5 + 1, 3);
                double limite = 0.72 - Math.max(0, pente - 0.3) * 0.4;
                if (rel < limite && foret > 0.42 && pente < 0.62 && rnd.nextDouble() < 0.9 - rel * 0.55) {
                    arbres.add(new Decor.Arbre(uu, vv, z, 0.75 + rnd.nextDouble() * 0.7 - rel * 0.25, rnd.nextInt(3)));
                } else if ((pente > 0.42 || rel > 0.55) && rnd.nextDouble() < 0.05) {
                    rochers.add(new Decor.Rocher(uu, vv, z, 0.7 + rnd.nextDouble() * 1.0, rnd.nextInt(3)));
                }
            }
        }
    }

    private boolean chaletTropProche(double u, double v) {
        for (Decor.Chalet c : chalets) {
            if (Math.hypot(c.u - u, c.v - v) < 0.03) {
                return true;
            }
        }
        return false;
    }

    /** @return domaine représenté */
    public Domaine getDomaine() {
        return domaine;
    }

    /** @return positions planes des points */
    public Disposition getDisposition() {
        return disposition;
    }

    /** @return relief */
    public Terrain getTerrain() {
        return terrain;
    }

    /** @return courbes de toutes les voies */
    public Map<Voie, CourbeVoie> getCourbes() {
        return courbes;
    }

    /** @return courbe d'une voie */
    public CourbeVoie courbe(Voie v) {
        return courbes.get(v);
    }

    /** @return pylônes d'une remontée : {u, v, zSol, zCâble, fraction} */
    public List<double[]> pylones(Voie v) {
        return pylones.getOrDefault(v, new ArrayList<>());
    }

    /** @return sapins */
    public List<Decor.Arbre> getArbres() {
        return arbres;
    }

    /** @return rochers */
    public List<Decor.Rocher> getRochers() {
        return rochers;
    }

    /** @return chalets */
    public List<Decor.Chalet> getChalets() {
        return chalets;
    }

    /**
     * @param p point du domaine
     * @return {u, v, z} de la plateforme du point
     */
    public double[] position(Point p) {
        return new double[] {disposition.u(p), disposition.v(p), terrain.zSommet(p)};
    }
}
