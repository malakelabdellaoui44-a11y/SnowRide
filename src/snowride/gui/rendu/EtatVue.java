package snowride.gui.rendu;

import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Set;

import snowride.algo.trace.EtapeAlgo;
import snowride.gui.moteur.Voyage;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Tout ce que le rendu doit savoir pour dessiner l'instant présent : sélection, itinéraire,
 * skieur, zones d'impact, étape d'algorithme affichée... Les écrans modifient cet objet, les
 * moteurs de rendu ne font que le lire (séparation modèle / vue).
 */
public final class EtatVue {
    /** Point survolé par la souris. */
    public Point survol;
    /** Voie survolée. */
    public Voie voieSurvol;
    /** Point de départ choisi. */
    public Point depart;
    /** Point d'arrivée choisi. */
    public Point arrivee;
    /** Itinéraire à illuminer. */
    public List<Voie> itineraire = Collections.emptyList();
    /** Avancement du tracé lumineux (0..1). */
    public double progressionTrace = 1;
    /** Skieur animé (peut être null). */
    public Voyage voyage;
    /** Points devenus inaccessibles (analyse de fermeture). */
    public Set<Point> inaccessibles = Collections.emptySet();
    /** Points sans retour possible. */
    public Set<Point> sansRetour = Collections.emptySet();
    /** Voie dont on simule la fermeture (aperçu avant confirmation). */
    public Voie fermetureSimulee;
    /** Étape d'algorithme à superposer (mode pédagogique). */
    public EtapeAlgo etapeAlgo;
    /** Afficher les noms des points. */
    public boolean afficherNoms = true;
    /** Horloge d'animation, en secondes. */
    public double temps;
    /** Traînée du skieur (positions de base récentes). */
    public final Deque<Point2D.Double> traine = new ArrayDeque<>();
    /** Voie sélectionnée (mode gestionnaire). */
    public Voie voieSelectionnee;
    /** Afficher les noms et durées sur les voies. */
    public boolean afficherVoies = false;
}
