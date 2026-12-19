package snowride.algo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import snowride.algo.trace.Trace;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Exploration en largeur (BFS) : source = cours, chapitre 4 (partie 1).
 * Complexité O(n + m) avec des listes d'adjacence (chaque sommet est enfilé au plus
 * une fois, chaque arc examiné au plus une fois).
 */
public final class Exploration {
    private Exploration() {
    }

    /**
     * Sommets accessibles depuis s (Desc(s), s inclus).
     *
     * @param g graphe
     * @param s sommet initial
     * @return ensemble ordonné par découverte
     */
    public static Set<Point> descendants(Graphe g, Point s) {
        return bfs(g, s, true, null);
    }

    /**
     * Sommets depuis lesquels s est accessible (Asc(s), s inclus) : BFS sur le graphe transposé.
     *
     * @param g graphe
     * @param s sommet initial
     * @return ensemble ordonné par découverte
     */
    public static Set<Point> ascendants(Graphe g, Point s) {
        return bfs(g, s, false, null);
    }

    /**
     * Chemin ayant le moins d'arcs entre s et t (BFS). Ne tient pas compte des durées :
     * il sert de référence pour montrer que le BFS ne suffit pas sur un graphe pondéré.
     *
     * @param g graphe
     * @param s départ
     * @param t arrivée
     * @return itinéraire (coût = nombre d'arcs) ou null si t est inaccessible
     */
    public static Itineraire pccNbArcs(Graphe g, Point s, Point t) {
        Map<Point, Voie> parent = new HashMap<>();
        Set<Point> vus = bfs(g, s, true, parent);
        if (!vus.contains(t)) {
            return null;
        }
        List<Voie> chemin = new ArrayList<>();
        Point cur = t;
        while (!cur.equals(s)) {
            Voie v = parent.get(cur);
            chemin.add(v);
            cur = v.getDepart();
        }
        Collections.reverse(chemin);
        return new Itineraire(s, chemin, chemin.size());
    }

    /** Pseudo-code du parcours en largeur. */
    public static final List<String> PSEUDO_CODE = List.of(
            "marquer s ; file ← [s]",
            "tant que la file n'est pas vide :",
            "    x ← défiler la file",
            "    pour chaque arc de x vers y :",
            "        si y n'est pas marqué :",
            "            marquer y ; pred[y] ← arc ; enfiler y");

    /**
     * BFS instrumenté (descendants).
     *
     * @param g graphe
     * @param s source
     * @param t trace (peut être null)
     * @return Desc(s)
     */
    public static Set<Point> descendants(Graphe g, Point s, Trace t) {
        return bfs(g, s, true, null, t, "Desc");
    }

    /**
     * BFS instrumenté sur le graphe transposé (ascendants).
     *
     * @param g graphe
     * @param s source
     * @param t trace (peut être null)
     * @return Asc(s)
     */
    public static Set<Point> ascendants(Graphe g, Point s, Trace t) {
        return bfs(g, s, false, null, t, "Asc");
    }

    private static Set<Point> bfs(Graphe g, Point s, boolean sensDirect, Map<Point, Voie> parent) {
        return bfs(g, s, sensDirect, parent, null, "");
    }

    private static Set<Point> bfs(Graphe g, Point s, boolean sensDirect, Map<Point, Voie> parent,
                                  Trace t, String nom) {
        Set<Point> decouverts = new LinkedHashSet<>();
        Deque<Point> file = new ArrayDeque<>();
        Map<Point, Integer> niveau = new HashMap<>();
        decouverts.add(s);
        file.add(s);
        niveau.put(s, 0);
        if (t != null) {
            t.nomFile = "File FIFO";
            t.decouverts.add(s);
            t.etiquettes.put(s, "0");
            t.file = noms(file);
            t.etape("Initialisation", "On marque la source " + s.getNom() + " (niveau 0) et on l'enfile. "
                    + (sensDirect ? "On suit les arcs dans leur sens." : "On suit les arcs à l'envers (graphe transposé)."), 0);
        }
        while (!file.isEmpty()) {
            Point x = file.poll();
            if (t != null) {
                t.courant = x;
                t.arcActif = null;
                t.decouverts.remove(x);
                t.traites.add(x);
                t.file = noms(file);
                t.etape("Défilement de " + x.getNom(), x.getNom() + " sort de la file (niveau " + niveau.get(x)
                        + "). On examine ses arcs.", 2);
            }
            for (Voie v : sensDirect ? g.succ(x) : g.pred(x)) {
                Point y = sensDirect ? v.getArrivee() : v.getDepart();
                boolean nouveau = decouverts.add(y);
                if (t != null) {
                    t.arcActif = v;
                    t.etape("Arc " + v.getId(), v.getId() + " relie " + x.getNom() + " et " + y.getNom() + " : "
                            + (nouveau ? "sommet nouveau." : "déjà marqué, on l'ignore."), nouveau ? 4 : 3);
                }
                if (nouveau) {
                    if (parent != null) {
                        parent.put(y, v);
                    }
                    file.add(y);
                    niveau.put(y, niveau.get(x) + 1);
                    if (t != null) {
                        t.decouverts.add(y);
                        t.predecesseurs.put(y, v);
                        t.etiquettes.put(y, Integer.toString(niveau.get(y)));
                        t.file = noms(file);
                        t.etape("Découverte de " + y.getNom(), y.getNom() + " est marqué (niveau "
                                + niveau.get(y) + ") et enfilé.", 5);
                    }
                }
            }
        }
        if (t != null) {
            t.courant = null;
            t.arcActif = null;
            t.file = new ArrayList<>();
            t.etape("Terminé", nom + "(" + s.getNom() + ") contient " + decouverts.size()
                    + " sommet(s) sur " + g.ordre() + ".", 1);
        }
        return decouverts;
    }

    private static List<String> noms(Deque<Point> file) {
        List<String> r = new ArrayList<>();
        for (Point p : file) {
            r.add(p.getNom());
        }
        return r;
    }
}
