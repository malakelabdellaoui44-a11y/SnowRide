package snowride.algo.trace;

import java.util.List;
import java.util.Map;
import java.util.Set;

import snowride.model.Point;
import snowride.model.Voie;

/**
 * Photographie immuable d'un instant de l'exécution d'un algorithme.
 * Toutes les données viennent de l'exécution réelle (rien n'est simulé) : l'écran
 * pédagogique ne fait que rejouer ces photographies.
 */
public final class EtapeAlgo {
    /** Titre court de l'étape (ex. « Relaxation de PS3 »). */
    public final String titre;
    /** Explication en français de ce qui vient de se passer. */
    public final String explication;
    /** Indice de la ligne de pseudo-code en cours (-1 si aucune). */
    public final int ligne;
    /** Sommet en cours de traitement (peut être null). */
    public final Point courant;
    /** Arc examiné à cette étape (peut être null). */
    public final Voie arcActif;
    /** Sommets définitivement traités (marqués / visités). */
    public final Set<Point> traites;
    /** Sommets découverts mais pas encore traités. */
    public final Set<Point> decouverts;
    /** Étiquettes affichées sous les sommets (distance provisoire, niveau BFS, etc.). */
    public final Map<Point, String> etiquettes;
    /** Prédécesseurs connus : sommet -> arc par lequel on l'a atteint. */
    public final Map<Point, Voie> predecesseurs;
    /** Contenu de la structure de données (file, file de priorité, pile) sous forme de texte. */
    public final List<String> file;
    /** Nom de la structure (« File de priorité », « File FIFO »...). */
    public final String nomFile;
    /** Groupes de sommets à colorier (composantes, ensembles Desc/Asc...). */
    public final List<Set<Point>> groupes;
    /** Libellés des groupes (même ordre que {@code groupes}). */
    public final List<String> nomsGroupes;
    /** Arcs mis en évidence (arbre, chemin, arcs utilisés, arc fermé...). */
    public final Set<Voie> arcsMarques;
    /** Chemin en cours de reconstruction / solution courante. */
    public final List<Voie> chemin;

    EtapeAlgo(String titre, String explication, int ligne, Point courant, Voie arcActif,
              Set<Point> traites, Set<Point> decouverts, Map<Point, String> etiquettes,
              Map<Point, Voie> predecesseurs, List<String> file, String nomFile,
              List<Set<Point>> groupes, List<String> nomsGroupes, Set<Voie> arcsMarques,
              List<Voie> chemin) {
        this.titre = titre;
        this.explication = explication;
        this.ligne = ligne;
        this.courant = courant;
        this.arcActif = arcActif;
        this.traites = traites;
        this.decouverts = decouverts;
        this.etiquettes = etiquettes;
        this.predecesseurs = predecesseurs;
        this.file = file;
        this.nomFile = nomFile;
        this.groupes = groupes;
        this.nomsGroupes = nomsGroupes;
        this.arcsMarques = arcsMarques;
        this.chemin = chemin;
    }
}
