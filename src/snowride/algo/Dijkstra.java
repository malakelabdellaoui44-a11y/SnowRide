package snowride.algo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import snowride.algo.trace.Trace;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Algorithme de Dijkstra (cours, chapitre 5 ; Cormen et al., « Introduction to Algorithms »,
 * chap. 24.3). File de priorité = tas binaire (PriorityQueue) avec insertions multiples
 * (« lazy deletion ») : complexité O((n + m) log n) contre O(n²) avec un simple tableau.
 * Valide car tous les coûts sont positifs ou nuls.
 */
public final class Dijkstra {
    private Dijkstra() {
    }

    /** Résultat d'une exécution : distances et arcs prédécesseurs depuis une source. */
    public static final class Resultat {
        private final Point source;
        private final Map<Point, Double> dist;
        private final Map<Point, Voie> pred;

        Resultat(Point source, Map<Point, Double> dist, Map<Point, Voie> pred) {
            this.source = source;
            this.dist = dist;
            this.pred = pred;
        }

        /** @return nombre de sommets atteints (source incluse) */
        public int atteignables() {
            return dist.size();
        }

        /**
         * @param t sommet
         * @return true si t est accessible
         */
        public boolean atteignable(Point t) {
            return dist.containsKey(t);
        }

        /**
         * @param t sommet
         * @return coût minimal depuis la source, +infini si inaccessible
         */
        public double distance(Point t) {
            Double d = dist.get(t);
            return d == null ? Double.POSITIVE_INFINITY : d;
        }

        /**
         * @param t arrivée
         * @return le plus court chemin vers t, ou null si inaccessible
         */
        public Itineraire chemin(Point t) {
            if (!atteignable(t)) {
                return null;
            }
            List<Voie> voies = new ArrayList<>();
            Point cur = t;
            while (!cur.equals(source)) {
                Voie v = pred.get(cur);
                voies.add(v);
                cur = v.getDepart();
            }
            Collections.reverse(voies);
            return new Itineraire(source, voies, dist.get(t));
        }
    }

    private static final class Entree implements Comparable<Entree> {
        final Point p;
        final double d;

        Entree(Point p, double d) {
            this.p = p;
            this.d = d;
        }

        @Override
        public int compareTo(Entree o) {
            return Double.compare(d, o.d);
        }
    }

    /**
     * Calcule les plus courts chemins depuis s vers tous les sommets accessibles.
     *
     * @param g graphe (déjà filtré)
     * @param s source
     * @param c critères (fonction de coût)
     * @return distances et prédécesseurs
     */
    public static Resultat executer(Graphe g, Point s, Criteres c) {
        return executer(g, s, null, c);
    }

    /**
     * Plus court chemin de s à t, avec arrêt dès que t est définitivement marqué.
     *
     * @param g graphe
     * @param s départ
     * @param t arrivée
     * @param c critères
     * @return l'itinéraire optimal, ou null s'il n'existe aucun chemin
     */
    public static Itineraire plusCourtChemin(Graphe g, Point s, Point t, Criteres c) {
        return executer(g, s, t, c).chemin(t);
    }

    /** Pseudo-code affiché dans l'écran pédagogique (les indices servent à surligner la ligne active). */
    public static final List<String> PSEUDO_CODE = List.of(
            "pour chaque sommet x : dist[x] ← +∞",
            "dist[s] ← 0 ; file ← {(s, 0)}",
            "tant que la file n'est pas vide :",
            "    (x, d) ← extraire le minimum de la file",
            "    si x est déjà définitif : ignorer (entrée périmée)",
            "    marquer x définitif",
            "    pour chaque arc (x → y) de coût c :",
            "        si dist[x] + c < dist[y] :",
            "            dist[y] ← dist[x] + c ; pred[y] ← arc ; insérer (y, dist[y])",
            "reconstruire le chemin en remontant pred depuis la cible");

    /**
     * Version instrumentée : identique à {@link #executer(Graphe, Point, Point, Criteres)} mais
     * enregistre chaque étape réelle dans la trace (la trace peut être null).
     *
     * @param g     graphe
     * @param s     source
     * @param cible cible d'arrêt anticipé (peut être null)
     * @param c     critères
     * @param t     trace (peut être null)
     * @return le résultat habituel
     */
    public static Resultat executer(Graphe g, Point s, Point cible, Criteres c, Trace t) {
        Map<Point, Double> dist = new HashMap<>();
        Map<Point, Voie> pred = new HashMap<>();
        Set<Point> definitifs = new HashSet<>();
        PriorityQueue<Entree> tas = new PriorityQueue<>();
        dist.put(s, 0.0);
        tas.add(new Entree(s, 0.0));
        if (t != null) {
            t.nomFile = "File de priorité (tas binaire)";
            for (Point p : g.getSommets()) {
                t.etiquettes.put(p, "∞");
            }
            t.etape("Initialisation", "Toutes les distances valent +∞ sauf la source " + s.getNom()
                    + " (0). On place (" + s.getNom() + ", 0) dans la file de priorité.", 0);
            t.etiquettes.put(s, "0");
            t.decouverts.add(s);
            t.file = contenu(tas);
            t.etape("Source posée", "dist[" + s.getNom() + "] = 0 : première entrée de la file.", 1);
        }
        while (!tas.isEmpty()) {
            Entree e = tas.poll();
            if (t != null) {
                t.courant = e.p;
                t.arcActif = null;
                t.file = contenu(tas);
                t.etape("Extraction du minimum", "On extrait (" + e.p.getNom() + ", " + fmt(e.d)
                        + ") : c'est la plus petite entrée de la file.", 3);
            }
            if (!definitifs.add(e.p)) {
                if (t != null) {
                    t.etape("Entrée périmée", e.p.getNom() + " est déjà définitif : cette entrée est ignorée "
                            + "(suppression paresseuse).", 4);
                }
                continue;
            }
            if (t != null) {
                t.decouverts.remove(e.p);
                t.traites.add(e.p);
                t.etape("Sommet définitif", e.p.getNom() + " devient définitif avec dist = " + fmt(e.d)
                        + " (aucun chemin plus court n'existe car les coûts sont positifs).", 5);
            }
            if (e.p.equals(cible)) {
                if (t != null) {
                    t.etape("Cible atteinte", "La cible " + cible.getNom() + " est définitive : on arrête "
                            + "l'algorithme sans explorer le reste du domaine.", 2);
                }
                break;
            }
            for (Voie v : g.succ(e.p)) {
                Point y = v.getArrivee();
                if (definitifs.contains(y)) {
                    if (t != null) {
                        t.arcActif = v;
                        t.etape("Arc vers un sommet définitif", v.getId() + " mène à " + y.getNom()
                                + " déjà définitif : rien à faire.", 6);
                    }
                    continue;
                }
                double nd = e.d + c.cout(v);
                Double actuel = dist.get(y);
                boolean mieux = actuel == null || nd < actuel;
                if (t != null) {
                    t.arcActif = v;
                    t.etape("Examen de " + v.getId(), "Coût de " + v.getId() + " = " + fmt(c.cout(v)) + ". "
                            + fmt(e.d) + " + " + fmt(c.cout(v)) + " = " + fmt(nd) + " contre dist["
                            + y.getNom() + "] = " + (actuel == null ? "∞" : fmt(actuel)) + ".", 7);
                }
                if (mieux) {
                    dist.put(y, nd);
                    pred.put(y, v);
                    tas.add(new Entree(y, nd));
                    if (t != null) {
                        t.etiquettes.put(y, fmt(nd));
                        t.predecesseurs.put(y, v);
                        t.decouverts.add(y);
                        t.file = contenu(tas);
                        t.etape("Relaxation réussie", "dist[" + y.getNom() + "] ← " + fmt(nd)
                                + ", pred[" + y.getNom() + "] ← " + v.getId() + ", insertion dans la file.", 8);
                    }
                } else if (t != null) {
                    t.etape("Relaxation inutile", "Le chemin connu vers " + y.getNom()
                            + " est déjà au moins aussi bon : on ne change rien.", 7);
                }
            }
        }
        Resultat r = new Resultat(s, dist, pred);
        if (t != null) {
            t.courant = null;
            t.arcActif = null;
            t.file = new ArrayList<>();
            if (cible != null && r.atteignable(cible)) {
                Itineraire it = r.chemin(cible);
                t.etape("Chemin optimal trouvé", "Coût minimal de " + s.getNom() + " à " + cible.getNom()
                        + " : " + fmt(r.distance(cible)) + ". On le reconstruit en remontant les prédécesseurs.", 9);
                List<Voie> inverse = new ArrayList<>(it.getVoies());
                Collections.reverse(inverse);
                List<Voie> partiel = new ArrayList<>();
                for (Voie v : inverse) {
                    partiel.add(0, v);
                    t.chemin.clear();
                    t.chemin.addAll(partiel);
                    t.etape("Reconstruction", "On remonte jusqu'à " + v.getDepart().getNom() + " via "
                            + v.getId() + ".", 9);
                }
            } else if (cible != null) {
                t.etape("Cible inaccessible", cible.getNom() + " n'a jamais reçu de distance finie : "
                        + "il n'existe aucun chemin avec les voies ouvertes.", 9);
            } else {
                t.etape("Terminé", "La file est vide : toutes les distances finales sont calculées.", 2);
            }
        }
        return r;
    }

    private static Resultat executer(Graphe g, Point s, Point cible, Criteres c) {
        return executer(g, s, cible, c, null);
    }

    private static List<String> contenu(PriorityQueue<Entree> tas) {
        List<Entree> l = new ArrayList<>(tas);
        Collections.sort(l);
        List<String> r = new ArrayList<>();
        for (Entree e : l) {
            r.add(e.p.getNom() + " (" + fmt(e.d) + ")");
        }
        return r;
    }

    private static String fmt(double d) {
        return Trace.fmt(d);
    }
}
