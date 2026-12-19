package snowride.controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import snowride.algo.AnalyseFermeture;
import snowride.algo.Connexite;
import snowride.algo.Criteres;
import snowride.algo.Exploration;
import snowride.algo.trace.Trace;
import snowride.algo.Dijkstra;
import snowride.algo.Graphe;
import snowride.algo.Itineraire;
import snowride.algo.ParcoursGlisse;
import snowride.io.FichierDomaine;
import snowride.model.Domaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Point;
import snowride.model.Utilisateur;
import snowride.model.Voie;

/**
 * Contrôleur (MVC) : unique point d'entrée des vues vers le modèle et les algorithmes.
 * Il gère plusieurs domaines, vérifie les droits selon le rôle de l'utilisateur et prévient
 * les observateurs lors d'un changement d'état. Aucune classe de ce package ni du modèle ne
 * dépend de la vue : on peut remplacer l'IHM sans toucher au métier.
 */
public class ControleurDomaine {
    /** Limite de nœuds pour la recherche de parcours de glisse. */
    public static final long LIMITE_PARCOURS = 2_000_000L;

    private final Map<String, Domaine> domaines = new LinkedHashMap<>();
    private final Map<String, Path> fichiers = new LinkedHashMap<>();
    private Domaine courant;
    private final List<ObservateurDomaine> observateurs = new ArrayList<>();

    /** Rapport de connexité destiné aux gestionnaires. */
    public static final class RapportConnexite {
        /** Faible connexité. */
        public final boolean faiblementConnexe;
        /** Composantes connexes. */
        public final List<List<Point>> composantes;
        /** Forte connexité. */
        public final boolean fortementConnexe;
        /** Composantes fortement connexes. */
        public final List<List<Point>> cfc;

        RapportConnexite(boolean fc, List<List<Point>> cc, boolean sc, List<List<Point>> cfc) {
            this.faiblementConnexe = fc;
            this.composantes = cc;
            this.fortementConnexe = sc;
            this.cfc = cfc;
        }
    }

    /** @param o observateur à prévenir des changements d'état */
    public void ajouterObservateur(ObservateurDomaine o) {
        observateurs.add(o);
    }

    /**
     * Charge un domaine depuis un fichier et le sélectionne.
     *
     * @param chemin fichier
     * @return le domaine chargé
     * @throws IOException               fichier illisible
     * @throws DonneesInvalidesException données invalides
     */
    public Domaine chargerDomaine(Path chemin) throws IOException, DonneesInvalidesException {
        Domaine d = FichierDomaine.charger(chemin);
        domaines.put(d.getNom(), d);
        fichiers.put(d.getNom(), chemin);
        courant = d;
        return d;
    }

    /** @return les noms des domaines chargés */
    public List<String> nomsDomaines() {
        return new ArrayList<>(domaines.keySet());
    }

    /**
     * @param nom nom du domaine à sélectionner
     * @throws DonneesInvalidesException si le domaine n'est pas chargé
     */
    public void selectionnerDomaine(String nom) throws DonneesInvalidesException {
        Domaine d = domaines.get(nom);
        if (d == null) {
            throw new DonneesInvalidesException("Domaine inconnu : " + nom);
        }
        courant = d;
    }

    /** @return le domaine courant (null si aucun chargé) */
    public Domaine getDomaine() {
        return courant;
    }

    // ---------------- Fonctions des gestionnaires ----------------

    /**
     * Ouvre ou ferme une voie (gestionnaires uniquement) et prévient les observateurs.
     *
     * @param u      utilisateur
     * @param idVoie identifiant de la voie
     * @param etat   nouvel état
     * @throws AccesRefuseException      si u n'est pas gestionnaire
     * @throws DonneesInvalidesException si la voie n'existe pas
     */
    public void changerEtat(Utilisateur u, String idVoie, Etat etat)
            throws AccesRefuseException, DonneesInvalidesException {
        exigerGestionnaire(u);
        Voie v = voie(idVoie);
        Etat ancien = v.getEtat();
        v.setEtat(etat);
        if (ancien != etat) {
            for (ObservateurDomaine o : observateurs) {
                o.etatModifie(courant, v, ancien, u.getNom());
            }
        }
    }

    /**
     * Étudie l'effet de la fermeture d'une voie (gestionnaires uniquement), sans la fermer.
     *
     * @param u      utilisateur
     * @param idVoie voie à fermer virtuellement
     * @param idBase point de référence
     * @return l'impact
     * @throws AccesRefuseException      si u n'est pas gestionnaire
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public AnalyseFermeture.Impact analyserFermeture(Utilisateur u, String idVoie, String idBase)
            throws AccesRefuseException, DonneesInvalidesException {
        exigerGestionnaire(u);
        return AnalyseFermeture.analyser(courant, voie(idVoie), point(idBase), Criteres.parDefaut());
    }

    /**
     * Rapport de connexité sur l'état actuel du domaine (gestionnaires uniquement).
     *
     * @param u utilisateur
     * @return rapport de faible et forte connexité
     * @throws AccesRefuseException si u n'est pas gestionnaire
     */
    public RapportConnexite rapportConnexite(Utilisateur u) throws AccesRefuseException {
        exigerGestionnaire(u);
        Graphe g = new Graphe(courant, Criteres.parDefaut());
        return new RapportConnexite(Connexite.estFaiblementConnexe(g), Connexite.composantesConnexes(g),
                Connexite.estFortementConnexe(g), Connexite.composantesFortementConnexes(g));
    }

    /**
     * Enregistre l'état courant du domaine dans son fichier d'origine.
     *
     * @param u utilisateur
     * @throws AccesRefuseException si u n'est pas gestionnaire
     * @throws IOException          erreur d'écriture
     */
    public void sauvegarder(Utilisateur u) throws AccesRefuseException, IOException {
        exigerGestionnaire(u);
        FichierDomaine.sauvegarder(courant, fichiers.get(courant.getNom()));
    }

    // ---------------- Fonctions des usagers ----------------

    /** @return les voies actuellement ouvertes (pistes puis remontées) */
    public List<Voie> voiesOuvertes() {
        List<Voie> r = new ArrayList<>();
        for (Voie v : courant.getVoies()) {
            if (v.estOuverte()) {
                r.add(v);
            }
        }
        r.sort((a, b) -> Boolean.compare(!a.estPiste(), !b.estPiste()));
        return Collections.unmodifiableList(r);
    }

    /**
     * Itinéraire optimal entre deux points selon les préférences, sur l'état actuel du domaine.
     *
     * @param idDepart identifiant du départ
     * @param idArrivee identifiant de l'arrivée
     * @param c        préférences
     * @return itinéraire ou null s'il n'existe pas
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public Itineraire rechercherItineraire(String idDepart, String idArrivee, Criteres c)
            throws DonneesInvalidesException {
        Point s = point(idDepart);
        Point t = point(idArrivee);
        return Dijkstra.plusCourtChemin(new Graphe(courant, c), s, t, c);
    }

    /**
     * Parcours de glisse comportant au moins {@code nbDescentes} pistes.
     *
     * @param idDepart    départ
     * @param nbDescentes nombre minimal de descentes
     * @param retour      true pour un retour au point de départ
     * @param c           préférences
     * @return résultat de la recherche
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public ParcoursGlisse.Resultat rechercherParcours(String idDepart, int nbDescentes, boolean retour,
                                                       Criteres c) throws DonneesInvalidesException {
        Point s = point(idDepart);
        return ParcoursGlisse.chercher(new Graphe(courant, c), s, nbDescentes, retour, c, LIMITE_PARCOURS);
    }

    // ---------------- Exécutions instrumentées (écran pédagogique) ----------------
    // Ces méthodes exécutent les VRAIS algorithmes sur l'état courant du domaine et renvoient
    // la trace de leurs étapes : l'interface graphique ne simule rien, elle rejoue ces traces.

    /**
     * Dijkstra pas à pas.
     *
     * @param idDepart  source
     * @param idArrivee cible (arrêt anticipé)
     * @param c         préférences
     * @return trace d'exécution
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public Trace tracerDijkstra(String idDepart, String idArrivee, Criteres c) throws DonneesInvalidesException {
        Point s = point(idDepart);
        Point t = point(idArrivee);
        Trace tr = new Trace("Dijkstra", "O((n + m) · log n) avec un tas binaire (n = sommets, m = arcs)",
                snowride.algo.Dijkstra.PSEUDO_CODE);
        snowride.algo.Dijkstra.executer(new Graphe(courant, c), s, t, c, tr);
        return tr;
    }

    /**
     * Parcours en largeur pas à pas.
     *
     * @param idSource    source
     * @param descendants true pour Desc(s), false pour Asc(s) (graphe transposé)
     * @param c           préférences
     * @return trace d'exécution
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public Trace tracerExploration(String idSource, boolean descendants, Criteres c) throws DonneesInvalidesException {
        Point s = point(idSource);
        Trace tr = new Trace(descendants ? "Parcours en largeur (descendants)" : "Parcours en largeur (ascendants)",
                "O(n + m) : chaque sommet est enfilé une fois, chaque arc examiné une fois", Exploration.PSEUDO_CODE);
        Graphe g = new Graphe(courant, c);
        if (descendants) {
            Exploration.descendants(g, s, tr);
        } else {
            Exploration.ascendants(g, s, tr);
        }
        return tr;
    }

    /**
     * Recherche des composantes fortement connexes pas à pas.
     *
     * @param c préférences
     * @return trace d'exécution
     */
    public Trace tracerForteConnexite(Criteres c) {
        Trace tr = new Trace("Forte connexité (CFC)", "O(k · (n + m)) où k est le nombre de composantes",
                snowride.algo.Connexite.PSEUDO_CODE_CFC);
        snowride.algo.Connexite.composantesFortementConnexes(new Graphe(courant, c), tr);
        return tr;
    }

    /**
     * Analyse de fermeture pas à pas (sans modifier l'état du domaine).
     *
     * @param u       utilisateur (doit être gestionnaire)
     * @param idVoie  voie dont on simule la fermeture
     * @param idBase  point de référence
     * @param c       préférences
     * @return trace d'exécution
     * @throws AccesRefuseException      si u n'est pas gestionnaire
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public Trace tracerFermeture(Utilisateur u, String idVoie, String idBase, Criteres c)
            throws AccesRefuseException, DonneesInvalidesException {
        exigerGestionnaire(u);
        Trace tr = new Trace("Impact d'une fermeture", "4 parcours en largeur + 2 calculs de CFC : O(k · (n + m))",
                snowride.algo.AnalyseFermeture.PSEUDO_CODE);
        snowride.algo.AnalyseFermeture.analyser(courant, voie(idVoie), point(idBase), c, tr);
        return tr;
    }

    /**
     * Parcours de glisse pas à pas.
     *
     * @param idDepart    départ
     * @param nbDescentes nombre minimal de descentes
     * @param retour      retour au départ exigé
     * @param c           préférences
     * @return trace d'exécution (plafonnée)
     * @throws DonneesInvalidesException identifiant inconnu
     */
    public Trace tracerParcours(String idDepart, int nbDescentes, boolean retour, Criteres c)
            throws DonneesInvalidesException {
        Point s = point(idDepart);
        Trace tr = new Trace("Parcours de glisse", "Exponentielle au pire (retour sur trace), fortement réduite par l'élagage",
                snowride.algo.ParcoursGlisse.PSEUDO_CODE);
        snowride.algo.ParcoursGlisse.chercher(new Graphe(courant, c), s, nbDescentes, retour, c, 20_000, tr);
        return tr;
    }

    // ---------------- Outils internes ----------------

    private void exigerGestionnaire(Utilisateur u) throws AccesRefuseException {
        if (!u.estGestionnaire()) {
            throw new AccesRefuseException("Action réservée aux gestionnaires : " + u);
        }
    }

    private Voie voie(String id) throws DonneesInvalidesException {
        Voie v = courant.getVoie(id);
        if (v == null) {
            throw new DonneesInvalidesException("Voie inconnue : " + id);
        }
        return v;
    }

    private Point point(String id) throws DonneesInvalidesException {
        Point p = courant.getPoint(id);
        if (p == null) {
            throw new DonneesInvalidesException("Point inconnu : " + id);
        }
        return p;
    }
}
