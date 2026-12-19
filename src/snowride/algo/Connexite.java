package snowride.algo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import snowride.algo.trace.Trace;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Connexité : faible connexité (chapitre 4 partie 3) et forte connexité (chapitre 6).
 */
public final class Connexite {
    private Connexite() {
    }

    /**
     * Teste la faible connexité (orientation ignorée) : un seul parcours suffit, O(n + m).
     *
     * @param g graphe
     * @return true si le graphe non orienté sous-jacent est connexe
     */
    public static boolean estFaiblementConnexe(Graphe g) {
        if (g.ordre() == 0) {
            return true;
        }
        Set<Point> vus = new HashSet<>();
        explorerNonOriente(g, g.getSommets().get(0), vus);
        return vus.size() == g.ordre();
    }

    /**
     * Composantes (faiblement) connexes : une exploration par composante, soit au total O(n + m).
     *
     * @param g graphe
     * @return la liste des composantes
     */
    public static List<List<Point>> composantesConnexes(Graphe g) {
        List<List<Point>> composantes = new ArrayList<>();
        Set<Point> vus = new HashSet<>();
        for (Point s : g.getSommets()) {
            if (!vus.contains(s)) {
                composantes.add(explorerNonOriente(g, s, vus));
            }
        }
        return composantes;
    }

    /**
     * Teste la forte connexité : tous les sommets sont accessibles depuis s0 et s0 est accessible
     * depuis tous les sommets (BFS sur G puis sur le graphe transposé), O(n + m).
     *
     * @param g graphe
     * @return true si le graphe est fortement connexe
     */
    public static boolean estFortementConnexe(Graphe g) {
        if (g.ordre() == 0) {
            return true;
        }
        Point s0 = g.getSommets().get(0);
        return Exploration.descendants(g, s0).size() == g.ordre()
                && Exploration.ascendants(g, s0).size() == g.ordre();
    }

    /**
     * Composantes fortement connexes par la méthode du cours : CFC(s) = Desc(s) ∩ Asc(s).
     * Complexité O(k (n + m)) avec k le nombre de composantes (au pire O(n (n + m))).
     * Kosaraju ou Tarjan donneraient O(n + m) (voir l'analyse critique du rapport).
     *
     * @param g graphe
     * @return la liste des composantes fortement connexes
     */
    public static List<List<Point>> composantesFortementConnexes(Graphe g) {
        List<List<Point>> cfc = new ArrayList<>();
        Set<Point> affectes = new HashSet<>();
        for (Point s : g.getSommets()) {
            if (affectes.contains(s)) {
                continue;
            }
            Set<Point> asc = Exploration.ascendants(g, s);
            List<Point> comp = new ArrayList<>();
            for (Point p : Exploration.descendants(g, s)) {
                if (asc.contains(p)) {
                    comp.add(p);
                    affectes.add(p);
                }
            }
            cfc.add(comp);
        }
        return cfc;
    }

    /** Pseudo-code de la recherche des composantes fortement connexes (méthode du cours). */
    public static final List<String> PSEUDO_CODE_CFC = List.of(
            "pour chaque sommet s non encore affecté :",
            "    D ← Desc(s)   (BFS sur G)",
            "    A ← Asc(s)    (BFS sur le graphe transposé)",
            "    CFC(s) ← D ∩ A ; affecter ces sommets",
            "G est fortement connexe ⇔ il n'y a qu'une seule CFC");

    /**
     * Version instrumentée de {@link #composantesFortementConnexes(Graphe)} : même résultat,
     * mais chaque Desc, Asc et intersection est enregistré.
     *
     * @param g graphe
     * @param t trace (peut être null)
     * @return les composantes
     */
    public static List<List<Point>> composantesFortementConnexes(Graphe g, Trace t) {
        if (t == null) {
            return composantesFortementConnexes(g);
        }
        List<List<Point>> cfc = new ArrayList<>();
        Set<Point> affectes = new HashSet<>();
        t.etape("Départ", "Le graphe compte " + g.ordre() + " sommets et " + g.nbArcs()
                + " arcs ouverts. Pour chaque sommet non affecté, CFC(s) = Desc(s) ∩ Asc(s).", 0);
        for (Point s : g.getSommets()) {
            if (affectes.contains(s)) {
                continue;
            }
            t.courant = s;
            Set<Point> desc = Exploration.descendants(g, s);
            t.viderGroupes();
            t.groupe("Desc(" + s.getNom() + ")", desc);
            t.etape("Descendants de " + s.getNom(), "Le BFS depuis " + s.getNom() + " atteint " + desc.size()
                    + " sommet(s).", 1);
            Set<Point> asc = Exploration.ascendants(g, s);
            t.groupe("Asc(" + s.getNom() + ")", asc);
            t.etape("Ascendants de " + s.getNom(), "Le BFS sur le graphe transposé atteint " + asc.size()
                    + " sommet(s) : ceux depuis lesquels on peut rejoindre " + s.getNom() + ".", 2);
            List<Point> comp = new ArrayList<>();
            for (Point p : desc) {
                if (asc.contains(p)) {
                    comp.add(p);
                    affectes.add(p);
                }
            }
            cfc.add(comp);
            t.viderGroupes();
            for (int k = 0; k < cfc.size(); k++) {
                t.groupe("CFC " + (k + 1), new java.util.LinkedHashSet<>(cfc.get(k)));
            }
            t.traites.addAll(comp);
            t.etape("CFC n°" + cfc.size(), "Desc ∩ Asc = " + comp.size() + " sommet(s) : ils sont mutuellement "
                    + "accessibles, donc dans la même composante.", 3);
        }
        t.courant = null;
        t.etape("Conclusion", cfc.size() == 1 ? "Une seule CFC : le domaine est fortement connexe."
                : cfc.size() + " CFC : le domaine n'est PAS fortement connexe (certaines zones sont sans retour).", 4);
        return cfc;
    }

    private static List<Point> explorerNonOriente(Graphe g, Point s, Set<Point> vus) {
        List<Point> comp = new ArrayList<>();
        Deque<Point> file = new ArrayDeque<>();
        vus.add(s);
        file.add(s);
        while (!file.isEmpty()) {
            Point x = file.poll();
            comp.add(x);
            for (Voie v : g.succ(x)) {
                if (vus.add(v.getArrivee())) {
                    file.add(v.getArrivee());
                }
            }
            for (Voie v : g.pred(x)) {
                if (vus.add(v.getDepart())) {
                    file.add(v.getDepart());
                }
            }
        }
        return comp;
    }
}
