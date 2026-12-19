package snowride.algo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import snowride.model.Domaine;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Vue du domaine à un instant donné : seules les voies acceptées par le filtre
 * (ouvertes, respectant les préférences) sont conservées. On y stocke les listes de
 * successeurs <b>et</b> de prédécesseurs (graphe transposé), construites en O(n + m).
 * Le graphe est reconstruit à chaque requête, ce qui garantit que les résultats
 * reflètent l'état « temps réel » du domaine.
 */
public class Graphe {
    private final List<Point> sommets;
    private final Map<Point, List<Voie>> succ = new HashMap<>();
    private final Map<Point, List<Voie>> pred = new HashMap<>();
    private int nbArcs;

    /**
     * @param d      domaine
     * @param filtre voies à conserver
     */
    public Graphe(Domaine d, Predicate<Voie> filtre) {
        this.sommets = new ArrayList<>(d.getPoints());
        for (Point p : sommets) {
            succ.put(p, new ArrayList<>());
            pred.put(p, new ArrayList<>());
        }
        for (Voie v : d.getVoies()) {
            if (filtre.test(v)) {
                succ.get(v.getDepart()).add(v);
                pred.get(v.getArrivee()).add(v);
                nbArcs++;
            }
        }
    }

    /** @return les sommets dans l'ordre de déclaration */
    public List<Point> getSommets() {
        return Collections.unmodifiableList(sommets);
    }

    /**
     * @param p sommet
     * @return voies sortantes
     */
    public List<Voie> succ(Point p) {
        return succ.get(p);
    }

    /**
     * @param p sommet
     * @return voies entrantes (successeurs dans le graphe transposé)
     */
    public List<Voie> pred(Point p) {
        return pred.get(p);
    }

    /** @return l'ordre (nombre de sommets) */
    public int ordre() {
        return sommets.size();
    }

    /** @return la taille (nombre d'arcs conservés) */
    public int nbArcs() {
        return nbArcs;
    }
}
