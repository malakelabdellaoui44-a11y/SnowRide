package snowride.algo;

import java.util.LinkedHashSet;
import java.util.Set;

import snowride.algo.trace.Trace;
import snowride.model.Domaine;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Étude des conséquences de la fermeture d'une voie sur l'accessibilité des zones du domaine,
 * à partir d'un point de référence (typiquement le village). On compare deux graphes : avant
 * et après la fermeture (Desc / Asc par BFS et composantes fortement connexes).
 */
public final class AnalyseFermeture {
    private AnalyseFermeture() {
    }

    /** Conséquences d'une fermeture. */
    public static final class Impact {
        /** Voie fermée. */
        public final Voie voie;
        /** Point de référence. */
        public final Point base;
        /** Points accessibles depuis la base avant, mais plus après. */
        public final Set<Point> inaccessibles;
        /** Points encore accessibles depuis la base mais d'où l'on ne peut plus y revenir. */
        public final Set<Point> sansRetour;
        /** Nombre de composantes fortement connexes avant la fermeture. */
        public final int cfcAvant;
        /** Nombre de composantes fortement connexes après la fermeture. */
        public final int cfcApres;

        Impact(Voie voie, Point base, Set<Point> inaccessibles, Set<Point> sansRetour, int avant, int apres) {
            this.voie = voie;
            this.base = base;
            this.inaccessibles = inaccessibles;
            this.sansRetour = sansRetour;
            this.cfcAvant = avant;
            this.cfcApres = apres;
        }

        /** @return true si la fermeture ne change rien à l'accessibilité */
        public boolean sansConsequence() {
            return inaccessibles.isEmpty() && sansRetour.isEmpty() && cfcAvant == cfcApres;
        }
    }

    /**
     * Analyse l'effet de la fermeture de {@code fermee} (sans modifier le domaine).
     *
     * @param d      domaine
     * @param fermee voie dont on simule la fermeture
     * @param base   point de référence
     * @param c      critères appliqués aux voies restantes
     * @return l'impact de la fermeture
     */
    public static Impact analyser(Domaine d, Voie fermee, Point base, Criteres c) {
        return analyser(d, fermee, base, c, null);
    }

    /** Pseudo-code de l'analyse. */
    public static final java.util.List<String> PSEUDO_CODE = java.util.List.of(
            "G ← graphe actuel ; G' ← G privé de la voie fermée",
            "Desc(base) dans G et dans G'",
            "inaccessibles ← Desc_G(base) \\ Desc_G'(base)",
            "Asc(base) dans G et dans G'",
            "sans retour ← {p ∈ Desc_G'(base) : p ∈ Asc_G(base) et p ∉ Asc_G'(base)}",
            "comparer le nombre de CFC avant / après");

    /**
     * Version instrumentée de l'analyse (même résultat).
     *
     * @param d     domaine
     * @param fermee voie simulée fermée
     * @param base  point de référence
     * @param c     critères
     * @param t     trace (peut être null)
     * @return l'impact
     */
    public static Impact analyser(Domaine d, Voie fermee, Point base, Criteres c, Trace t) {
        Graphe avant = new Graphe(d, c);
        Graphe apres = new Graphe(d, v -> c.test(v) && v != fermee);

        Set<Point> descAvant = Exploration.descendants(avant, base);
        Set<Point> descApres = Exploration.descendants(apres, base);
        Set<Point> ascAvant = Exploration.ascendants(avant, base);
        Set<Point> ascApres = Exploration.ascendants(apres, base);

        if (t != null) {
            t.arcsMarques.add(fermee);
            t.courant = base;
            t.groupe("Desc avant", descAvant);
            t.etape("Simulation", "On simule la fermeture de " + fermee.getId() + " sans modifier le domaine : "
                    + "deux graphes sont comparés.", 0);
            t.viderGroupes();
            t.groupe("Desc après", descApres);
            t.etape("Accessibilité depuis " + base.getNom(), descAvant.size() + " sommets accessibles avant, "
                    + descApres.size() + " après.", 1);
        }
        Set<Point> inaccessibles = new LinkedHashSet<>(descAvant);
        inaccessibles.removeAll(descApres);

        Set<Point> sansRetour = new LinkedHashSet<>();
        for (Point p : descApres) {
            if (ascAvant.contains(p) && !ascApres.contains(p)) {
                sansRetour.add(p);
            }
        }
        int cAvant = Connexite.composantesFortementConnexes(avant).size();
        int cApres = Connexite.composantesFortementConnexes(apres).size();
        if (t != null) {
            t.viderGroupes();
            t.groupe("Devient inaccessible", inaccessibles);
            t.etape("Zones inaccessibles", inaccessibles.size() + " point(s) ne sont plus joignables depuis "
                    + base.getNom() + ".", 2);
            t.groupe("Sans retour possible", sansRetour);
            t.etape("Points sans retour", sansRetour.size() + " point(s) restent atteignables mais on ne peut "
                    + "plus en revenir vers " + base.getNom() + ".", 4);
            t.etape("Connexité", "Composantes fortement connexes : " + cAvant + " avant, " + cApres + " après.", 5);
        }
        return new Impact(fermee, base, inaccessibles, sansRetour, cAvant, cApres);
    }
}
