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
 * Recherche d'un parcours de glisse : suite de voies (sans réutiliser deux fois la même voie)
 * comportant au moins un nombre donné de descentes, éventuellement avec retour au point de
 * départ, et de coût minimal.
 * <p>
 * Source : énumération par retour sur trace (backtracking / DFS exhaustif) avec élagage
 * par borne (branch and bound) ; cf. cours chapitre 4 (exploration) et Cormen et al.
 * Le problème est de type « chaîne/circuit avec contraintes » : exponentiel dans le pire
 * cas, d'où une limite sur le nombre de nœuds explorés ; le résultat indique si la
 * recherche a été exhaustive (optimum garanti) ou interrompue.
 */
public final class ParcoursGlisse {
    private ParcoursGlisse() {
    }

    /** Résultat d'une recherche de parcours. */
    public static final class Resultat {
        /** Meilleur parcours trouvé, ou null. */
        public final Itineraire itineraire;
        /** true si l'espace de recherche a été parcouru entièrement (optimum garanti). */
        public final boolean exhaustif;
        /** Nombre de nœuds explorés. */
        public final long noeuds;

        Resultat(Itineraire it, boolean exhaustif, long noeuds) {
            this.itineraire = it;
            this.exhaustif = exhaustif;
            this.noeuds = noeuds;
        }
    }

    private static final class Recherche {
        Graphe g;
        Point depart;
        int minDescentes;
        boolean retour;
        Criteres crit;
        long limite;
        long noeuds;
        Trace trace;
        boolean coupe;
        double meilleurCout = Double.POSITIVE_INFINITY;
        List<Voie> meilleur;
        final Deque<Voie> chemin = new ArrayDeque<>();
        final Set<Voie> utilisees = new HashSet<>();
    }

    /**
     * @param g            graphe filtré
     * @param depart       point de départ
     * @param minDescentes nombre minimal de pistes à descendre (au moins 1)
     * @param retour       true si le parcours doit se terminer au point de départ
     * @param c            critères (coût)
     * @param limiteNoeuds nombre maximal de nœuds explorés
     * @return le résultat de la recherche
     * @throws IllegalArgumentException si minDescentes &lt; 1
     */
    public static Resultat chercher(Graphe g, Point depart, int minDescentes, boolean retour,
                                    Criteres c, long limiteNoeuds) {
        return chercher(g, depart, minDescentes, retour, c, limiteNoeuds, null);
    }

    /** Pseudo-code du parcours de glisse (retour sur trace avec élagage). */
    public static final java.util.List<String> PSEUDO_CODE = java.util.List.of(
            "explorer(x, coût, nbDescentes) :",
            "    si assez de descentes (et x = départ si retour) : solution candidate",
            "    pour chaque arc a sortant de x non encore utilisé :",
            "        si coût + c(a) ≥ meilleur coût : élaguer",
            "        empiler a ; explorer(arrivée(a), …) ; dépiler a  (retour arrière)");

    /**
     * Version instrumentée (la trace est plafonnée, la recherche, elle, continue).
     *
     * @param g           graphe
     * @param depart      départ
     * @param minDescentes nombre minimal de descentes
     * @param retour      true si on doit revenir au départ
     * @param c           critères
     * @param limiteNoeuds limite de sécurité
     * @param t           trace (peut être null)
     * @return résultat habituel
     */
    public static Resultat chercher(Graphe g, Point depart, int minDescentes, boolean retour,
                                    Criteres c, long limiteNoeuds, Trace t) {
        if (minDescentes < 1) {
            throw new IllegalArgumentException("Au moins une descente est demandée");
        }
        Recherche r = new Recherche();
        r.g = g;
        r.depart = depart;
        r.minDescentes = minDescentes;
        r.retour = retour;
        r.crit = c;
        r.limite = limiteNoeuds;
        r.trace = t;
        if (t != null) {
            t.nomFile = "Pile des arcs empruntés";
            t.courant = depart;
            t.etape("Départ", "Recherche en profondeur depuis " + depart.getNom() + " avec retour arrière et élagage.", 0);
        }
        explorer(r, depart, 0.0, 0);
        Itineraire it = r.meilleur == null ? null : new Itineraire(depart, r.meilleur, r.meilleurCout);
        return new Resultat(it, !r.coupe, r.noeuds);
    }

    private static void explorer(Recherche r, Point courant, double cout, int nbDescentes) {
        if (r.noeuds++ >= r.limite) {
            r.coupe = true;
            return;
        }
        boolean but = !r.chemin.isEmpty() && nbDescentes >= r.minDescentes
                && (!r.retour || courant.equals(r.depart));
        if (but) {
            if (cout < r.meilleurCout) {
                r.meilleurCout = cout;
                r.meilleur = new ArrayList<>(r.chemin);
                if (r.trace != null) {
                    r.trace.courant = courant;
                    r.trace.arcActif = null;
                    r.trace.etape("Meilleure solution", "Parcours valide de coût " + Trace.fmt(cout)
                            + " : il devient le meilleur connu.", 1);
                }
            }
            return; // prolonger ne ferait qu'augmenter le coût
        }
        for (Voie v : r.g.succ(courant)) {
            if (r.utilisees.contains(v)) {
                continue;
            }
            double nc = cout + r.crit.cout(v);
            if (nc >= r.meilleurCout) {
                if (r.trace != null) {
                    r.trace.arcActif = v;
                    r.trace.etape("Élagage de " + v.getId(), "Coût partiel " + Trace.fmt(nc)
                            + " ≥ meilleur coût " + Trace.fmt(r.meilleurCout) + " : branche abandonnée.", 3);
                }
                continue; // élagage
            }
            r.chemin.addLast(v);
            r.utilisees.add(v);
            if (r.trace != null) {
                r.trace.courant = v.getArrivee();
                r.trace.arcActif = v;
                r.trace.chemin.clear();
                r.trace.chemin.addAll(r.chemin);
                r.trace.file = pile(r);
                r.trace.etape("Empiler " + v.getId(), "On emprunte " + v.getId() + " vers "
                        + v.getArrivee().getNom() + " (coût cumulé " + Trace.fmt(nc) + ").", 4);
            }
            explorer(r, v.getArrivee(), nc, nbDescentes + (v.estPiste() ? 1 : 0));
            r.utilisees.remove(v);
            r.chemin.removeLast();
            if (r.trace != null) {
                r.trace.courant = courant;
                r.trace.arcActif = v;
                r.trace.chemin.clear();
                r.trace.chemin.addAll(r.chemin);
                r.trace.file = pile(r);
                r.trace.etape("Retour arrière", "On dépile " + v.getId() + " et on essaie une autre branche depuis "
                        + courant.getNom() + ".", 4);
            }
            if (r.coupe) {
                return;
            }
        }
    }

    private static java.util.List<String> pile(Recherche r) {
        java.util.List<String> l = new ArrayList<>();
        for (Voie v : r.chemin) {
            l.add(v.getId());
        }
        return l;
    }
}
