package snowride.algo.trace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import snowride.model.Point;
import snowride.model.Voie;

/**
 * Enregistreur d'exécution. Un algorithme instrumenté met à jour les champs publics
 * « état courant » puis appelle {@link #etape}, qui en prend une photographie
 * ({@link EtapeAlgo}). Le nombre d'étapes est plafonné pour garder la mémoire bornée.
 */
public final class Trace {
    /** Nombre maximal d'étapes conservées. */
    public static final int PLAFOND = 20000;

    private final String algo;
    private final String complexite;
    private final List<String> pseudoCode;
    private final List<EtapeAlgo> etapes = new ArrayList<>();
    private boolean tronquee;

    // ---- état courant, modifié par l'algorithme ----
    public Point courant;
    public Voie arcActif;
    public final Set<Point> traites = new LinkedHashSet<>();
    public final Set<Point> decouverts = new LinkedHashSet<>();
    public final Map<Point, String> etiquettes = new LinkedHashMap<>();
    public final Map<Point, Voie> predecesseurs = new LinkedHashMap<>();
    public List<String> file = new ArrayList<>();
    public String nomFile = "";
    public final List<Set<Point>> groupes = new ArrayList<>();
    public final List<String> nomsGroupes = new ArrayList<>();
    public final Set<Voie> arcsMarques = new LinkedHashSet<>();
    public final List<Voie> chemin = new ArrayList<>();

    /**
     * @param algo       nom de l'algorithme
     * @param complexite complexité à afficher
     * @param pseudoCode lignes de pseudo-code
     */
    public Trace(String algo, String complexite, List<String> pseudoCode) {
        this.algo = algo;
        this.complexite = complexite;
        this.pseudoCode = pseudoCode;
    }

    /** @return nom de l'algorithme */
    public String getAlgo() {
        return algo;
    }

    /** @return complexité */
    public String getComplexite() {
        return complexite;
    }

    /** @return pseudo-code */
    public List<String> getPseudoCode() {
        return pseudoCode;
    }

    /** @return étapes enregistrées (lecture seule) */
    public List<EtapeAlgo> getEtapes() {
        return Collections.unmodifiableList(etapes);
    }

    /** @return true si le plafond a été atteint (les étapes suivantes ne sont plus conservées) */
    public boolean estTronquee() {
        return tronquee;
    }

    /** Efface les groupes courants. */
    public void viderGroupes() {
        groupes.clear();
        nomsGroupes.clear();
    }

    /** Ajoute un groupe à colorier. */
    public void groupe(String nom, Set<Point> sommets) {
        nomsGroupes.add(nom);
        groupes.add(new LinkedHashSet<>(sommets));
    }

    /**
     * Prend une photographie de l'état courant.
     *
     * @param titre       titre court
     * @param explication explication
     * @param ligne       ligne de pseudo-code (-1 si aucune)
     */
    public void etape(String titre, String explication, int ligne) {
        if (etapes.size() >= PLAFOND) {
            tronquee = true;
            return;
        }
        List<Set<Point>> g = new ArrayList<>();
        for (Set<Point> s : groupes) {
            g.add(Collections.unmodifiableSet(new LinkedHashSet<>(s)));
        }
        etapes.add(new EtapeAlgo(titre, explication, ligne, courant, arcActif,
                Collections.unmodifiableSet(new LinkedHashSet<>(traites)),
                Collections.unmodifiableSet(new LinkedHashSet<>(decouverts)),
                Collections.unmodifiableMap(new HashMap<>(etiquettes)),
                Collections.unmodifiableMap(new HashMap<>(predecesseurs)),
                Collections.unmodifiableList(new ArrayList<>(file)), nomFile,
                Collections.unmodifiableList(g),
                Collections.unmodifiableList(new ArrayList<>(nomsGroupes)),
                Collections.unmodifiableSet(new LinkedHashSet<>(arcsMarques)),
                Collections.unmodifiableList(new ArrayList<>(chemin))));
    }

    /**
     * Formate un coût sans décimale inutile.
     *
     * @param d valeur
     * @return texte
     */
    public static String fmt(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : String.format(java.util.Locale.FRANCE, "%.1f", d);
    }
}
