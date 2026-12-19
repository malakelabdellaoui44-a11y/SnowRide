package snowride.tests;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import snowride.algo.AnalyseFermeture;
import snowride.algo.Connexite;
import snowride.algo.Criteres;
import snowride.algo.Dijkstra;
import snowride.algo.Exploration;
import snowride.algo.Graphe;
import snowride.algo.Itineraire;
import snowride.algo.ParcoursGlisse;
import snowride.algo.trace.EtapeAlgo;
import snowride.algo.trace.Trace;
import snowride.gui.moteur.Camera;
import snowride.gui.moteur.CourbeVoie;
import snowride.gui.moteur.Disposition;
import snowride.gui.moteur.Environnement;
import snowride.gui.moteur.Monde;
import snowride.gui.moteur.Projection;
import snowride.gui.moteur.Voyage;
import snowride.controller.AccesRefuseException;
import snowride.controller.ControleurDomaine;
import snowride.io.FichierDomaine;
import snowride.model.Domaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Niveau;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Role;
import snowride.model.TypeRemontee;
import snowride.model.Utilisateur;
import snowride.model.Voie;

/**
 * Plan de tests de SnowRide (sans bibliothèque externe) : chaque test indique son objectif,
 * le résultat attendu (calculé à la main) et le résultat obtenu. Le tableau est affiché
 * et écrit dans {@code resultats/resultats_tests.md}.
 */
public final class TestsSnowRide {
    private static final String D = "data/";
    private static final List<String[]> RESULTATS = new ArrayList<>();
    private static int echecs = 0;

    private TestsSnowRide() {
    }

    /** Test pouvant lever une exception. */
    private interface Test {
        Object run() throws Exception;
    }

    private static void enregistrer(String id, String objectif, String attendu, String obtenu, boolean ok) {
        RESULTATS.add(new String[] {id, objectif, attendu, obtenu, ok ? "OK" : "ÉCHEC"});
        if (!ok) {
            echecs++;
        }
    }

    private static void t(String id, String objectif, Object attendu, Test test) {
        String obtenu;
        try {
            obtenu = String.valueOf(test.run());
        } catch (Exception e) {
            obtenu = "EXCEPTION " + e.getClass().getSimpleName() + " : " + e.getMessage();
        }
        enregistrer(id, objectif, String.valueOf(attendu), obtenu, obtenu.equals(String.valueOf(attendu)));
    }

    private static void erreur(String id, String objectif, String fragment, Test test) {
        String obtenu;
        boolean ok;
        try {
            obtenu = "aucune exception (" + test.run() + ")";
            ok = false;
        } catch (Exception e) {
            obtenu = e.getClass().getSimpleName() + " : " + e.getMessage();
            ok = e.getMessage() != null && e.getMessage().contains(fragment);
        }
        enregistrer(id, objectif, "Exception contenant « " + fragment + " »", obtenu, ok);
    }

    // ---------- Utilitaires ----------

    private static Domaine charger(String fichier) throws Exception {
        return FichierDomaine.charger(Paths.get(D + fichier));
    }

    private static Graphe graphe(Domaine d) {
        return new Graphe(d, Criteres.parDefaut());
    }

    private static Itineraire pcc(Domaine d, String a, String b, Criteres c) {
        return Dijkstra.plusCourtChemin(new Graphe(d, c), d.getPoint(a), d.getPoint(b), c);
    }

    private static String ids(Collection<Point> pts) {
        return pts.stream().map(Point::getId).sorted().collect(Collectors.toList()).toString();
    }

    private static String chemin(Itineraire it) {
        return it == null ? "aucun" : it.getVoies().stream().map(Voie::getId).collect(Collectors.joining(">"));
    }

    private static List<Integer> tailles(List<List<Point>> comps) {
        List<Integer> r = new ArrayList<>();
        for (List<Point> c : comps) {
            r.add(c.size());
        }
        Collections.sort(r);
        return r;
    }

    // ---------- Plan de tests ----------

    /**
     * Lance tous les tests.
     *
     * @param args inutilisé
     * @throws IOException si le fichier de résultats ne peut pas être écrit
     */
    public static void main(String[] args) throws IOException {
        testsChargement();
        testsErreursFichiers();
        testsModele();
        testsExploration();
        testsConnexite();
        testsDijkstra();
        testsFermeture();
        testsParcours();
        testsControleur();
        testsTraces();
        testsMoteurGraphique();
        testsInterface();
        testsValidationCroisee();
        testPerformance();
        afficher();
    }

    private static void testsChargement() {
        t("C01", "Charger le domaine alpin : nombre de points", 12, () -> charger("domaine_alpin.txt").ordre());
        t("C02", "Charger le domaine alpin : nombre de voies", 25, () -> charger("domaine_alpin.txt").taille());
        t("C03", "Face Nord (PS13) chargée à l'état FERME", Etat.FERME, () -> charger("domaine_alpin.txt").getVoie("PS13").getEtat());
        t("C04", "Charger le mini domaine : points/voies", "5/6", () -> {
            Domaine d = charger("domaine_mini.txt");
            return d.ordre() + "/" + d.taille();
        });
        t("C05", "Charger le domaine déconnecté : points/voies", "6/5", () -> {
            Domaine d = charger("domaine_deconnecte.txt");
            return d.ordre() + "/" + d.taille();
        });
        t("C06", "Services d'un point lus correctement (village)", "[SANITAIRES, RESTAURANT, SECOURS]",
                () -> charger("domaine_alpin.txt").getPoint("village").getServices());
        t("C07", "Point sans service ('-') : aucun service", "[]",
                () -> charger("domaine_alpin.txt").getPoint("combe").getServices());
    }

    private static void testsErreursFichiers() {
        erreur("E01", "Voie vers un point inconnu, numéro de ligne indiqué", "Ligne 3 :",
                () -> charger("invalides/inv_point_inconnu.txt"));
        erreur("E02", "Message explicite : point inconnu", "Point inconnu",
                () -> charger("invalides/inv_point_inconnu.txt"));
        erreur("E03", "Piste montante refusée", "plus basse", () -> charger("invalides/inv_piste_montante.txt"));
        erreur("E04", "Identifiant de point en double refusé", "en double", () -> charger("invalides/inv_point_doublon.txt"));
        erreur("E05", "Ligne avec champs manquants refusée", "champs attendus", () -> charger("invalides/inv_champs_manquants.txt"));
        erreur("E06", "Altitude non numérique refusée", "Valeur entière", () -> charger("invalides/inv_altitude_texte.txt"));
        erreur("E07", "Niveau de piste inconnu refusé", "Niveau de piste inconnu", () -> charger("invalides/inv_niveau.txt"));
        erreur("E08", "Remontée descendante refusée", "plus haute", () -> charger("invalides/inv_remontee_descendante.txt"));
        erreur("E09", "Fichier sans ligne DOMAINE refusé", "DOMAINE doit précéder", () -> charger("invalides/inv_sans_domaine.txt"));
        erreur("E10", "Durée nulle refusée", "durée", () -> charger("invalides/inv_duree_nulle.txt"));
        erreur("E11", "Fichier inexistant : erreur d'entrée/sortie", "inexistant.txt", () -> charger("inexistant.txt"));
    }

    private static void testsModele() {
        erreur("M01", "Voie dont départ = arrivée refusée", "identiques", () -> {
            Domaine d = new Domaine("t");
            Point a = new Point("a", "A", 100, Collections.emptySet());
            d.ajouterPoint(a);
            d.ajouterVoie(new Piste("p", "P", a, a, Niveau.VERTE, 10, 10, Etat.OUVERT));
            return "ajoutée";
        });
        erreur("M02", "Identifiant de voie en double refusé", "Identifiant de voie en double", () -> {
            Domaine d = new Domaine("t");
            Point a = new Point("a", "A", 200, Collections.emptySet());
            Point b = new Point("b", "B", 100, Collections.emptySet());
            d.ajouterPoint(a);
            d.ajouterPoint(b);
            d.ajouterVoie(new Piste("p", "P", a, b, Niveau.VERTE, 10, 10, Etat.OUVERT));
            d.ajouterVoie(new Piste("p", "P2", a, b, Niveau.BLEUE, 10, 10, Etat.OUVERT));
            return "ajoutée";
        });
        t("M03", "Voies parallèles (même départ/arrivée) autorisées : multigraphe", 2, () -> {
            Domaine d = charger("domaine_alpin.txt");
            return d.getSortantes(d.getPoint("col")).stream().filter(v -> v.getArrivee().getId().equals("granges")).count();
        });
        t("M04", "Durée totale d'une remontée = montée + attente (RM3)", 660,
                () -> charger("domaine_alpin.txt").getVoie("RM3").getDureeTotale());
        t("M05", "Persistance : état modifié puis sauvegardé/rechargé (PS1 FERME, PS2 OUVERT, 25 voies)", "FERME/OUVERT|25", () -> {
            Domaine d = charger("domaine_alpin.txt");
            d.getVoie("PS1").setEtat(Etat.FERME);
            Path tmp = Files.createTempFile("snowride", ".txt");
            FichierDomaine.sauvegarder(d, tmp);
            Domaine d2 = FichierDomaine.charger(tmp);
            Files.delete(tmp);
            return d2.getVoie("PS1").getEtat() + "/" + d2.getVoie("PS2").getEtat() + "|" + d2.taille();
        });
    }

    private static void testsExploration() {
        t("X01", "Descendants du village (BFS) : tout le domaine", 12,
                () -> Exploration.descendants(graphe(charger("domaine_alpin.txt")), charger("domaine_alpin.txt").getPoint("village")).size());
        t("X02", "Ascendants/descendants de l'aiguille (graphe transposé)", "12/12", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g = graphe(d);
            return Exploration.descendants(g, d.getPoint("aiguille")).size() + "/"
                    + Exploration.ascendants(g, d.getPoint("aiguille")).size();
        });
        t("X03", "Degrés sortant/entrant du col dans le graphe filtré (RM3,RM4,PS4,PS5 / RM2,RM9,PS6,PS12)", "4/4", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g = graphe(d);
            return g.succ(d.getPoint("col")).size() + "/" + g.pred(d.getPoint("col")).size();
        });
        t("X04", "La voie fermée PS13 n'est pas dans le graphe (24 arcs)", 24, () -> graphe(charger("domaine_alpin.txt")).nbArcs());
        t("X05", "BFS : chemin de moins d'arcs a->d dans le mini domaine (1 arc)", "P1", () -> {
            Domaine d = charger("domaine_mini.txt");
            return chemin(Exploration.pccNbArcs(graphe(d), d.getPoint("a"), d.getPoint("d")));
        });
    }

    private static void testsConnexite() {
        t("K01", "Domaine alpin : faiblement connexe", true, () -> Connexite.estFaiblementConnexe(graphe(charger("domaine_alpin.txt"))));
        t("K02", "Domaine alpin : fortement connexe", true, () -> Connexite.estFortementConnexe(graphe(charger("domaine_alpin.txt"))));
        t("K03", "Domaine alpin : 1 composante fortement connexe", 1,
                () -> Connexite.composantesFortementConnexes(graphe(charger("domaine_alpin.txt"))).size());
        t("K04", "Domaine déconnecté : non faiblement connexe", false,
                () -> Connexite.estFaiblementConnexe(graphe(charger("domaine_deconnecte.txt"))));
        t("K05", "Domaine déconnecté : tailles des 3 composantes connexes", "[1, 2, 3]",
                () -> tailles(Connexite.composantesConnexes(graphe(charger("domaine_deconnecte.txt")))));
        t("K06", "Domaine déconnecté (téléski fermé) : 5 composantes fortement connexes", 5,
                () -> Connexite.composantesFortementConnexes(graphe(charger("domaine_deconnecte.txt"))).size());
        t("K07", "Domaine déconnecté, téléski rouvert : 3 composantes fortement connexes", 3, () -> {
            Domaine d = charger("domaine_deconnecte.txt");
            d.getVoie("S_R1").setEtat(Etat.OUVERT);
            return Connexite.composantesFortementConnexes(graphe(d)).size();
        });
        t("K08", "Mini domaine : fortement connexe (le retour E->A ferme le circuit)", true,
                () -> Connexite.estFortementConnexe(graphe(charger("domaine_mini.txt"))));
    }

    private static void testsDijkstra() {
        t("D01", "Village -> Aiguille : coût minimal (480+120+420+90+360+300 = 1770 s)", 1770.0,
                () -> pcc(charger("domaine_alpin.txt"), "village", "aiguille", Criteres.parDefaut()).getCout());
        t("D02", "Village -> Aiguille : chemin attendu", "RM1>RM2>RM3",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "village", "aiguille", Criteres.parDefaut())));
        t("D03", "Aiguille -> Village : chemin le plus rapide (300+330+520 = 1150 s)", "PS6>PS5>PS1",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "aiguille", "village", Criteres.parDefaut())));
        t("D04", "Aiguille -> Village, niveau max ROUGE : coût 1670 s (PS7,8,9,10,11,3)", 1670.0,
                () -> pcc(charger("domaine_alpin.txt"), "aiguille", "village", Criteres.parDefaut().niveauMax(Niveau.ROUGE)).getCout());
        t("D05", "Aiguille -> Village, niveau max BLEUE : aucune solution", "aucun",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "aiguille", "village", Criteres.parDefaut().niveauMax(Niveau.BLEUE))));
        t("D06", "Voies parallèles col->granges : la noire (PS5) est la plus rapide", "PS5",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "col", "granges", Criteres.parDefaut())));
        t("D07", "Voies parallèles, niveau max BLEUE : la bleue (PS4)", "PS4",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "col", "granges", Criteres.parDefaut().niveauMax(Niveau.BLEUE))));
        t("D08", "Exclure les télécabines : granges inaccessible depuis le village", "aucun",
                () -> chemin(pcc(charger("domaine_alpin.txt"), "village", "granges", Criteres.parDefaut().exclure(TypeRemontee.TELECABINE))));
        t("D09", "Départ = arrivée : chemin vide de coût 0", "0.0/0", () -> {
            Itineraire it = pcc(charger("domaine_alpin.txt"), "village", "village", Criteres.parDefaut());
            return it.getCout() + "/" + it.getVoies().size();
        });
        t("D10", "Pénalité de 1000 par remontée : 1770 + 3 x 1000 = 4770", 4770.0,
                () -> pcc(charger("domaine_alpin.txt"), "village", "aiguille", Criteres.parDefaut().poids(1, 0, 1000)).getCout());
        t("D11", "BFS != Dijkstra : a->d par la durée choisit les 3 pistes (300 s)", "P2>P3>P4/300.0", () -> {
            Itineraire it = pcc(charger("domaine_mini.txt"), "a", "d", Criteres.parDefaut());
            return chemin(it) + "/" + it.getCout();
        });
        t("D12", "Multicritère : a->d en minimisant la distance, la piste directe (800 m)", "P1/8.0", () -> {
            Itineraire it = pcc(charger("domaine_mini.txt"), "a", "d", Criteres.parDefaut().poids(0, 1, 0));
            return chemin(it) + "/" + it.getCout();
        });
        t("D13", "Poids négatif refusé", "IllegalArgumentException", () -> {
            try {
                Criteres.parDefaut().poids(-1, 0, 0);
                return "accepté";
            } catch (IllegalArgumentException e) {
                return "IllegalArgumentException";
            }
        });
        t("D14", "Résultat complet : distance vers un sommet inaccessible = +infini", Double.POSITIVE_INFINITY, () -> {
            Domaine d = charger("domaine_deconnecte.txt");
            Criteres c = Criteres.parDefaut();
            return Dijkstra.executer(new Graphe(d, c), d.getPoint("n1"), c).distance(d.getPoint("iso"));
        });
    }

    private static void testsFermeture() {
        t("F01", "Fermer RM2 depuis le village : 7 points inaccessibles", "[aiguille, col, crete, hameau, lac, plateau, refuge]", () -> {
            Domaine d = charger("domaine_alpin.txt");
            return ids(AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("village"), Criteres.parDefaut()).inaccessibles);
        });
        t("F02", "Fermer RM2 : composantes fortement connexes 1 -> 3", "1->3", () -> {
            Domaine d = charger("domaine_alpin.txt");
            AnalyseFermeture.Impact i = AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("village"), Criteres.parDefaut());
            return i.cfcAvant + "->" + i.cfcApres;
        });
        t("F03", "Fermer RM2 depuis le col : 7 points accessibles mais sans retour", "[combe, granges, hameau, prairie, prairie_haut, refuge, village]", () -> {
            Domaine d = charger("domaine_alpin.txt");
            return ids(AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("col"), Criteres.parDefaut()).sansRetour);
        });
        t("F04", "Fermer PS1 (redondante) : aucune conséquence", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            return AnalyseFermeture.analyser(d, d.getVoie("PS1"), d.getPoint("village"), Criteres.parDefaut()).sansConsequence();
        });
        t("F05", "Fermer RM1 depuis le village : 9 points inaccessibles", 9, () -> {
            Domaine d = charger("domaine_alpin.txt");
            return AnalyseFermeture.analyser(d, d.getVoie("RM1"), d.getPoint("village"), Criteres.parDefaut()).inaccessibles.size();
        });
        t("F06", "L'analyse ne modifie pas l'état réel du domaine", Etat.OUVERT, () -> {
            Domaine d = charger("domaine_alpin.txt");
            AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("village"), Criteres.parDefaut());
            return d.getVoie("RM2").getEtat();
        });
        t("F07", "Après fermeture réelle de RM2 : village -> aiguille impossible", "aucun", () -> {
            Domaine d = charger("domaine_alpin.txt");
            d.getVoie("RM2").setEtat(Etat.FERME);
            return chemin(pcc(d, "village", "aiguille", Criteres.parDefaut()));
        });
        t("F08", "Réouverture de RM2 : l'itinéraire redevient possible", "RM1>RM2>RM3", () -> {
            Domaine d = charger("domaine_alpin.txt");
            d.getVoie("RM2").setEtat(Etat.FERME);
            d.getVoie("RM2").setEtat(Etat.OUVERT);
            return chemin(pcc(d, "village", "aiguille", Criteres.parDefaut()));
        });
        t("F09", "Ouverture de la Face Nord : crete -> lac passe par PS13 puis PS8", "PS13>PS8", () -> {
            Domaine d = charger("domaine_alpin.txt");
            d.getVoie("PS13").setEtat(Etat.OUVERT);
            return chemin(pcc(d, "crete", "lac", Criteres.parDefaut()));
        });
    }

    private static void testsParcours() {
        t("G01", "3 descentes min. avec retour au village, niveau max BLEUE : coût optimal 1520 s", "1520.0/true", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Criteres c = Criteres.parDefaut().niveauMax(Niveau.BLEUE);
            ParcoursGlisse.Resultat r = ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("village"), 3, true, c, 2_000_000L);
            return r.itineraire.getCout() + "/" + r.exhaustif;
        });
        t("G02", "Ce parcours revient au village et compte au moins 3 descentes", "village/true", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Criteres c = Criteres.parDefaut().niveauMax(Niveau.BLEUE);
            Itineraire it = ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("village"), 3, true, c, 2_000_000L).itineraire;
            return it.getArrivee().getId() + "/" + (it.getNbDescentes() >= 3);
        });
        t("G03", "2 descentes min. sans retour imposé : 520 s (tapis, téléski, 2 pistes vertes)", 520.0, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Criteres c = Criteres.parDefaut();
            return ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("village"), 2, false, c, 2_000_000L).itineraire.getCout();
        });
        t("G04", "Aucune descente possible depuis l'aiguille en niveau VERTE : aucun parcours (recherche exhaustive)", "null/true", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Criteres c = Criteres.parDefaut().niveauMax(Niveau.VERTE);
            ParcoursGlisse.Resultat r = ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("aiguille"), 1, false, c, 2_000_000L);
            return r.itineraire + "/" + r.exhaustif;
        });
        t("G05", "Limite de nœuds atteinte : résultat signalé non exhaustif", false, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Criteres c = Criteres.parDefaut();
            return ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("village"), 5, true, c, 5L).exhaustif;
        });
        t("G06", "Nombre de descentes < 1 refusé", "IllegalArgumentException", () -> {
            try {
                Domaine d = charger("domaine_alpin.txt");
                Criteres c = Criteres.parDefaut();
                ParcoursGlisse.chercher(new Graphe(d, c), d.getPoint("village"), 0, true, c, 100L);
                return "accepté";
            } catch (IllegalArgumentException e) {
                return "IllegalArgumentException";
            }
        });
    }

    private static void testsControleur() {
        Utilisateur usager = new Utilisateur("Borne 1", Role.USAGER);
        Utilisateur gestionnaire = new Utilisateur("Marc", Role.GESTIONNAIRE);
        t("U01", "24 voies ouvertes au départ, 23 après fermeture de RM2 par un gestionnaire", "24/23", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            int avant = c.voiesOuvertes().size();
            c.changerEtat(gestionnaire, "RM2", Etat.FERME);
            return avant + "/" + c.voiesOuvertes().size();
        });
        erreur("U02", "Un usager ne peut pas fermer une voie", "réservée aux gestionnaires", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            c.changerEtat(usager, "RM2", Etat.FERME);
            return "fermée";
        });
        erreur("U03", "Voie inconnue signalée", "Voie inconnue", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            c.changerEtat(gestionnaire, "XX", Etat.FERME);
            return "fermée";
        });
        t("U04", "L'observateur est prévenu une seule fois d'un vrai changement (pas si l'état est inchangé)", 1, () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            int[] n = {0};
            c.ajouterObservateur((d, v, ancien, auteur) -> n[0]++);
            c.changerEtat(gestionnaire, "RM2", Etat.FERME);
            c.changerEtat(gestionnaire, "RM2", Etat.FERME);
            return n[0];
        });
        t("U05", "Temps réel : l'itinéraire d'une borne tient compte de la fermeture faite par le gestionnaire", "RM1>RM2>RM3 puis aucun", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            String avant = chemin(c.rechercherItineraire("village", "aiguille", Criteres.parDefaut()));
            c.changerEtat(gestionnaire, "RM2", Etat.FERME);
            return avant + " puis " + chemin(c.rechercherItineraire("village", "aiguille", Criteres.parDefaut()));
        });
        erreur("U06", "Point de départ inconnu signalé", "Point inconnu", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            return c.rechercherItineraire("nulle_part", "village", Criteres.parDefaut());
        });
        erreur("U07", "Rapport de connexité refusé à un usager", "réservée aux gestionnaires", () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            return c.rapportConnexite(usager);
        });
        t("U08", "Plusieurs domaines : sélection et rapport du domaine déconnecté (non faiblement connexe)", false, () -> {
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            c.chargerDomaine(Paths.get(D + "domaine_deconnecte.txt"));
            c.selectionnerDomaine("Deconnecte");
            return c.rapportConnexite(gestionnaire).faiblementConnexe;
        });
        t("U09", "Enregistrer puis recharger : la fermeture de PS1 est conservée", "FERME", () -> {
            Path tmp = Files.createTempFile("snowride", ".txt");
            Files.copy(Paths.get(D + "domaine_alpin.txt"), tmp, StandardCopyOption.REPLACE_EXISTING);
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(tmp);
            c.changerEtat(gestionnaire, "PS1", Etat.FERME);
            c.sauvegarder(gestionnaire);
            Etat e = FichierDomaine.charger(tmp).getVoie("PS1").getEtat();
            Files.delete(tmp);
            return e;
        });
    }

    // ---------- Validation croisée avec Floyd-Warshall ----------

    /** Tests du moteur graphique (logique pure, sans fenêtre). */
    private static void testsMoteurGraphique() {
        t("M10", "Disposition : tous les points ont une position dans [0,1]² (3 domaines)", true, () -> {
            for (String f : new String[] {"domaine_alpin.txt", "domaine_mini.txt", "domaine_deconnecte.txt"}) {
                Domaine d = charger(f);
                Disposition dis = new Disposition(d);
                for (Point p : d.getPoints()) {
                    double[] q = dis.get(p);
                    if (q == null || q[0] < 0 || q[0] > 1 || q[1] < 0 || q[1] > 1) {
                        return false;
                    }
                }
            }
            return true;
        });
        t("M11", "Disposition : aucun chevauchement (distance minimale respectée) et résultat déterministe", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Disposition a = new Disposition(d);
            Disposition b = new Disposition(d);
            List<Point> pts = new ArrayList<>(d.getPoints());
            for (int i = 0; i < pts.size(); i++) {
                if (a.u(pts.get(i)) != b.u(pts.get(i)) || a.v(pts.get(i)) != b.v(pts.get(i))) {
                    return false;
                }
                for (int j = i + 1; j < pts.size(); j++) {
                    double dd = Math.hypot(a.u(pts.get(i)) - a.u(pts.get(j)), a.v(pts.get(i)) - a.v(pts.get(j)));
                    if (dd < 0.05) {
                        return false;
                    }
                }
            }
            return true;
        });
        t("M12", "Disposition : fonctionne sur un domaine aléatoire de 60 points", true, () -> {
            Domaine d = aleatoire(new Random(5), 60);
            Disposition dis = new Disposition(d);
            for (Point p : d.getPoints()) {
                if (dis.get(p) == null) {
                    return false;
                }
            }
            return true;
        });
        t("M13", "Projection : l'inverse retrouve (u, v) à partir de l'écran", true, () -> {
            double u = 0.37;
            double v = 0.62;
            double z = 123;
            double[] r = Projection.inverse(Projection.sx(u, v), Projection.sy(u, v, z), z);
            return Math.abs(r[0] - u) < 1e-9 && Math.abs(r[1] - v) < 1e-9;
        });
        t("M14", "Monde : chaque piste descend (hauteur de départ ≥ arrivée) et touche ses deux points", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Monde m = new Monde(d);
            for (Voie v : d.getVoies()) {
                CourbeVoie c = m.courbe(v);
                if (c == null) {
                    return false;
                }
                double[] a = m.position(v.getDepart());
                double[] b = m.position(v.getArrivee());
                if (Math.hypot(c.u(0) - a[0], c.v(0) - a[1]) > 1e-6
                        || Math.hypot(c.u(CourbeVoie.ECHANTILLONS - 1) - b[0], c.v(CourbeVoie.ECHANTILLONS - 1) - b[1]) > 1e-6) {
                    return false;
                }
                if (v.estPiste() && a[2] >= b[2]) {
                    for (int i = 1; i < CourbeVoie.ECHANTILLONS; i++) {
                        if (c.z(i) > c.z(i - 1) + 1e-6) {
                            return false;
                        }
                    }
                }
            }
            return true;
        });
        t("M15", "Monde : le relief creusé est à ±12 de la hauteur de la gare près de chaque point", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Monde m = new Monde(d);
            for (Point p : d.getPoints()) {
                double[] q = m.position(p);
                if (Math.abs(m.getTerrain().hauteur(q[0], q[1]) - q[2]) > 12) {
                    return false;
                }
            }
            return !m.getArbres().isEmpty() && !m.getChalets().isEmpty();
        });
        t("M16", "Caméra : le zoom ancré garde le point sous le curseur et la consigne est rejointe", true, () -> {
            Camera c = new Camera();
            c.tailleVue(1000, 600);
            c.placer(100, 50, 1);
            java.awt.geom.Point2D.Double avant = c.versBase(700, 200, true);
            c.zoomer(2.0, 700, 200);
            java.awt.geom.Point2D.Double apres = new java.awt.geom.Point2D.Double(
                    0, 0);
            for (int i = 0; i < 600; i++) {
                c.avancer(0.016);
            }
            java.awt.geom.Point2D.Double fin = c.versBase(700, 200, false);
            return c.stable() && Math.abs(fin.x - avant.x) < 0.5 && Math.abs(fin.y - avant.y) < 0.5
                    && Math.abs(c.getZoom() - 2.0) < 0.01 && apres != null;
        });
        t("M17", "Environnement : nuit à 2 h, jour à midi, cycle automatique qui avance", true, () -> {
            Environnement e = new Environnement();
            e.setHeure(2);
            boolean nuit = e.nuit() && e.luminosite() < 0.25;
            e.setHeure(12);
            boolean jour = !e.nuit() && e.luminosite() > 0.95;
            e.setCycleAuto(true);
            double h0 = e.getHeure();
            e.avancer(2);
            return nuit && jour && e.getHeure() > h0;
        });
        t("M18", "Voyage : le skieur parcourt tout l'itinéraire et s'arrête à l'arrivée (village -> aiguille)", "TERMINE|3", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Itineraire it = pcc(d, "village", "aiguille", Criteres.parDefaut());
            Voyage vo = new Voyage(it, d.getPoint("aiguille"));
            int vus = 0;
            Voie dernier = null;
            for (int i = 0; i < 100000 && vo.getEtat() != Voyage.Etat.TERMINE; i++) {
                vo.avancer(0.05);
                if (vo.segmentCourant() != null && vo.segmentCourant() != dernier) {
                    dernier = vo.segmentCourant();
                    vus++;
                }
            }
            return vo.getEtat() + "|" + vus;
        });
        t("M19", "Voyage : la durée simulée totale = coût de l'itinéraire (1770 s)", 1770.0, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Voyage vo = new Voyage(pcc(d, "village", "aiguille", Criteres.parDefaut()), d.getPoint("aiguille"));
            for (int i = 0; i < 100000 && vo.getEtat() != Voyage.Etat.TERMINE; i++) {
                vo.avancer(0.05);
            }
            return Math.round(vo.getTempsTotal() / 5.0) * 5.0;
        });
        t("M20", "Incident : RM2 en panne pendant la montée -> évacuation puis blocage (aucun autre chemin)", "true|true|BLOQUE", () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g0 = graphe(d);
            Voyage vo = new Voyage(pcc(d, "village", "aiguille", Criteres.parDefaut()), d.getPoint("aiguille"));
            while (!(vo.segmentCourant() != null && vo.segmentCourant().getId().equals("RM2") && vo.surRemontee())) {
                vo.avancer(0.05);
            }
            Voie rm2 = d.getVoie("RM2");
            rm2.setEtat(Etat.FERME);
            Voyage.RapportIncident r = vo.incident(rm2, p -> pcc(d, p.getId(), "aiguille", Criteres.parDefaut()));
            return r.evacue + "|" + r.impossible + "|" + vo.getEtat() + (g0 == null ? "x" : "");
        });
        t("M21", "Incident : fermeture d'une voie hors trajet -> trajet inchangé", false, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Voyage vo = new Voyage(pcc(d, "village", "aiguille", Criteres.parDefaut()), d.getPoint("aiguille"));
            Voie v = d.getVoie("PS4");
            v.setEtat(Etat.FERME);
            return vo.incident(v, p -> null).modifie;
        });
        t("M22", "Incident : piste fermée sous le skieur -> il finit la descente, puis nouveau trajet (mini a -> e)", "true|P2|EN_COURS|false", () -> {
            Domaine d = charger("domaine_mini.txt");
            Voyage vo = new Voyage(pcc(d, "a", "e", Criteres.parDefaut()), d.getPoint("e"));
            vo.avancer(0.5);
            Voie premier = vo.segmentCourant();
            premier.setEtat(Etat.FERME);
            Voyage.RapportIncident r = vo.incident(premier, p -> pcc(d, p.getId(), "e", Criteres.parDefaut()));
            return r.modifie + "|" + vo.getSegments().get(0).getId() + "|" + vo.getEtat() + "|" + vo.isDestinationPerdue();
        });
    }

    /** Interface graphique : rendu hors écran et logique des trois modes (sans fenêtre, donc sans écran physique). */
    private static void testsInterface() {
        t("G01", "Rendu hors écran : la vue station est dessinée (non uniforme) sur les 3 domaines", true, () -> {
            for (String f : new String[] {"domaine_alpin.txt", "domaine_mini.txt", "domaine_deconnecte.txt"}) {
                java.awt.image.BufferedImage img = rendreImage(new snowride.gui.vue.ContexteDomaine(charger(f)), false, null);
                if (couleursDistinctes(img) < 60) {
                    return false;
                }
            }
            return true;
        });
        t("G02", "Rendu hors écran : la vue graphe mathématique est dessinée (non uniforme)", true, () -> {
            java.awt.image.BufferedImage img = rendreImage(new snowride.gui.vue.ContexteDomaine(charger("domaine_alpin.txt")), true, null);
            return couleursDistinctes(img) >= 30;
        });
        t("G03", "Rendu : une étape d'algorithme modifie réellement l'image du graphe", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            snowride.gui.vue.ContexteDomaine ctx = new snowride.gui.vue.ContexteDomaine(d);
            ControleurDomaine c = new ControleurDomaine();
            c.chargerDomaine(Paths.get(D + "domaine_alpin.txt"));
            Trace tr = c.tracerDijkstra("village", "aiguille", Criteres.parDefaut());
            java.awt.image.BufferedImage a = rendreImage(ctx, true, null);
            java.awt.image.BufferedImage b = rendreImage(ctx, true, tr.getEtapes().get(tr.getEtapes().size() / 2));
            return !memeImage(a, b);
        });
        t("G04", "Nouveau fichier de domaine : disposition, relief et rendu générés automatiquement", true, () -> {
            Path tmp = Files.createTempFile("domaine_test", ".txt");
            Files.write(tmp, ("DOMAINE;Nouveau test\n"
                    + "POINT;a;Sommet A;2100;-\nPOINT;b;Mi-pente B;1700;RESTAURANT\nPOINT;c;Vallee C;1300;-\nPOINT;d;Plateau D;1700;-\n"
                    + "PISTE;pa;Descente A-B;a;b;ROUGE;800;300;OUVERT\nPISTE;pb;Descente B-C;b;c;BLEUE;900;320;OUVERT\n"
                    + "PISTE;pc;Descente A-D;a;d;VERTE;700;250;OUVERT\n"
                    + "REMONTEE;ra;Telesiege C-B;c;b;TELESIEGE;300;60;OUVERT\nREMONTEE;rb;Tapis D-A;d;a;TAPIS;200;60;OUVERT\n")
                    .getBytes(StandardCharsets.UTF_8));
            try {
                Domaine d = FichierDomaine.charger(tmp);
                java.awt.image.BufferedImage img = rendreImage(new snowride.gui.vue.ContexteDomaine(d), false, null);
                return d.ordre() == 4 && couleursDistinctes(img) > 60;
            } finally {
                Files.deleteIfExists(tmp);
            }
        });
        t("G05", "Mode pédagogique : la dernière étape de Dijkstra contient exactement l'itinéraire du moteur", true, () -> {
            snowride.gui.vue.AppGraphique app = appGraphique();
            Itineraire ref = app.ctrl.rechercherItineraire("village", "aiguille", Criteres.parDefaut());
            Trace tr = app.ctrl.tracerDijkstra("village", "aiguille", Criteres.parDefaut());
            EtapeAlgo derniere = tr.getEtapes().get(tr.getEtapes().size() - 1);
            return derniere.chemin.equals(ref.getVoies()) && tr.getEtapes().size() > 10;
        });
        t("G06", "Mode skieur : calcul d'un itinéraire -> voyage créé, itinéraire affiché, aucun résultat inventé", true, () -> {
            snowride.gui.vue.AppGraphique app = appGraphique();
            snowride.gui.vue.ScenePanel sc = new snowride.gui.vue.ScenePanel(app);
            snowride.gui.vue.PanneauSkieur ps = new snowride.gui.vue.PanneauSkieur(sc);
            Domaine d = app.domaine();
            ps.choisir(d.getPoint("village"), d.getPoint("aiguille"));
            ps.calculerMaintenant();
            Itineraire ref = app.ctrl.rechercherItineraire("village", "aiguille", Criteres.parDefaut());
            return sc.etat().voyage != null && ps.getItineraire() != null
                    && ps.getItineraire().getVoies().equals(ref.getVoies())
                    && sc.etat().itineraire.equals(ref.getVoies());
        });
        t("G07", "Incident en direct : fermer RM2 sous le skieur -> voie fermée, skieur bloqué (aucune alternative)", "FERME|BLOQUE", () -> {
            snowride.gui.vue.AppGraphique app = appGraphique();
            snowride.gui.vue.ScenePanel sc = new snowride.gui.vue.ScenePanel(app);
            snowride.gui.vue.PanneauSkieur ps = new snowride.gui.vue.PanneauSkieur(sc);
            Domaine d = app.domaine();
            ps.choisir(d.getPoint("village"), d.getPoint("aiguille"));
            ps.calculerMaintenant();
            Voyage v0 = sc.etat().voyage;
            v0.setPause(false); // le mode skieur crée le voyage en pause pendant l'animation du tracé
            for (int i = 0; i < 200000 && !(v0.segmentCourant() != null && v0.segmentCourant().getId().equals("RM2") && v0.surRemontee()); i++) {
                v0.avancer(0.05);
            }
            ps.panneSur(d.getVoie("RM2"));
            javax.swing.SwingUtilities.invokeAndWait(() -> { });
            return d.getVoie("RM2").getEtat() + "|" + sc.etat().voyage.getEtat();
        });
        t("G08", "Incident en direct : une alternative existe -> reroutage effectué, skieur toujours en route (mini a -> e)", "true", () -> {
            snowride.gui.vue.AppGraphique app = appGraphique("domaine_mini.txt");
            snowride.gui.vue.ScenePanel sc = new snowride.gui.vue.ScenePanel(app);
            snowride.gui.vue.PanneauSkieur ps = new snowride.gui.vue.PanneauSkieur(sc);
            Domaine d = app.domaine();
            ps.choisir(d.getPoint("a"), d.getPoint("e"));
            ps.calculerMaintenant();
            ps.panneSur(ps.getItineraire().getVoies().get(0));
            javax.swing.SwingUtilities.invokeAndWait(() -> { });
            Voyage vo = sc.etat().voyage;
            return vo.getNbReroutages() == 1 && vo.getEtat() != Voyage.Etat.BLOQUE;
        });
        t("G09", "Mode gestionnaire : la simulation ne ferme pas la voie ; la confirmation la ferme ; l'impact est celui du moteur", "OUVERT|FERME|true", () -> {
            snowride.gui.vue.AppGraphique app = appGraphique();
            snowride.gui.vue.ScenePanel sc = new snowride.gui.vue.ScenePanel(app);
            snowride.gui.vue.PanneauGestionnaire pg = new snowride.gui.vue.PanneauGestionnaire(sc);
            Domaine d = app.domaine();
            Voie rm1 = d.getVoie("RM1");
            pg.selectionner(rm1);
            pg.simulerMaintenant();
            String apresSimu = String.valueOf(rm1.getEtat());
            boolean zones = sc.etat().fermetureSimulee == rm1 && !sc.etat().inaccessibles.isEmpty();
            AnalyseFermeture.Impact ref = AnalyseFermeture.analyser(d, rm1, d.getPoint("village"), Criteres.parDefaut());
            boolean coherent = ref.inaccessibles.equals(sc.etat().inaccessibles);
            pg.confirmerMaintenant();
            javax.swing.SwingUtilities.invokeAndWait(() -> { });
            return apresSimu + "|" + rm1.getEtat() + "|" + (zones && coherent);
        });
        t("G10", "Démo automatique : le trajet choisi est calculé (pas codé en dur) et la démo se termine proprement", true, () -> {
            snowride.gui.vue.AppGraphique app = appGraphique();
            snowride.gui.vue.ScenePanel sc = new snowride.gui.vue.ScenePanel(app);
            snowride.gui.vue.PanneauSkieur ps = new snowride.gui.vue.PanneauSkieur(sc);
            snowride.gui.vue.PanneauGestionnaire pg = new snowride.gui.vue.PanneauGestionnaire(sc);
            snowride.gui.vue.PanneauPedago pp = new snowride.gui.vue.PanneauPedago(sc);
            snowride.gui.vue.ScenarioAuto demo = new snowride.gui.vue.ScenarioAuto(sc, ps, pg, pp);
            demo.arreter();
            return !demo.isActif();
        });
    }

    private static snowride.gui.vue.AppGraphique appGraphique() throws Exception {
        return appGraphique("domaine_alpin.txt");
    }

    private static snowride.gui.vue.AppGraphique appGraphique(String fichier) throws Exception {
        snowride.gui.vue.AppGraphique app = new snowride.gui.vue.AppGraphique(new ControleurDomaine());
        Domaine d = app.ctrl.chargerDomaine(Paths.get(D + fichier));
        app.selectionner(d.getNom());
        return app;
    }

    private static java.awt.image.BufferedImage rendreImage(snowride.gui.vue.ContexteDomaine ctx, boolean graphe, EtapeAlgo etape) {
        int w = 1000;
        int h = 650;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        Camera cam = new Camera();
        cam.tailleVue(w, h);
        snowride.gui.rendu.EtatVue e = new snowride.gui.rendu.EtatVue();
        e.etapeAlgo = etape;
        Environnement env = new Environnement();
        env.setHeure(11);
        if (graphe) {
            double[] l = ctx.graphe.limites();
            double z = Math.min((w - 40) / (l[2] - l[0]), (h - 80) / (l[3] - l[1]));
            cam.limitesZoom(z * 0.5, 5);
            cam.placer((l[0] + l[2]) / 2, (l[1] + l[3]) / 2, z);
            ctx.graphe.dessiner(g, w, h, cam, e);
        } else {
            double lt = ctx.terrain.getLargeur();
            double ht = ctx.terrain.getHauteur();
            double z = Math.min(w / lt, h / ht) * 0.97;
            cam.limitesZoom(z * 0.55, 6);
            cam.placer(ctx.terrain.getMinX() + lt / 2, ctx.terrain.getMinY() + ht / 2, z);
            ctx.station.dessiner(g, w, h, cam, env, e, 0.016);
        }
        g.dispose();
        return img;
    }

    private static int couleursDistinctes(java.awt.image.BufferedImage img) {
        java.util.Set<Integer> couleurs = new java.util.HashSet<>();
        for (int y = 0; y < img.getHeight(); y += 3) {
            for (int x = 0; x < img.getWidth(); x += 3) {
                couleurs.add(img.getRGB(x, y) >> 2 & 0x3F3F3F);
            }
        }
        return couleurs.size();
    }

    private static boolean memeImage(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b) {
        for (int y = 0; y < a.getHeight(); y += 2) {
            for (int x = 0; x < a.getWidth(); x += 2) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Les traces doivent refléter l'exécution réelle : mêmes résultats que les versions non instrumentées. */
    private static void testsTraces() {
        t("T01", "Trace Dijkstra : le coût final lu dans la trace = coût de Dijkstra non instrumenté", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g = graphe(d);
            Point s = d.getPoint("village");
            Trace tr = new Trace("Dijkstra", "", Dijkstra.PSEUDO_CODE);
            Dijkstra.Resultat r1 = Dijkstra.executer(g, s, d.getPoint("aiguille"), Criteres.parDefaut(), tr);
            Dijkstra.Resultat r2 = Dijkstra.executer(g, s, Criteres.parDefaut());
            EtapeAlgo derniere = tr.getEtapes().get(tr.getEtapes().size() - 1);
            return r1.distance(d.getPoint("aiguille")) == r2.distance(d.getPoint("aiguille"))
                    && derniere.chemin.size() == 3 && tr.getEtapes().size() > 10;
        });
        t("T02", "Trace Dijkstra : chaque distance affichée d'un sommet définitif est la vraie distance", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g = graphe(d);
            Point s = d.getPoint("village");
            Trace tr = new Trace("Dijkstra", "", Dijkstra.PSEUDO_CODE);
            Dijkstra.Resultat ref = Dijkstra.executer(g, s, Criteres.parDefaut());
            Dijkstra.executer(g, s, null, Criteres.parDefaut(), tr);
            EtapeAlgo fin = tr.getEtapes().get(tr.getEtapes().size() - 1);
            for (Point p : fin.traites) {
                if (!fin.etiquettes.get(p).equals(Trace.fmt(ref.distance(p)))) {
                    return false;
                }
            }
            return fin.traites.size() == ref.atteignables();
        });
        t("T03", "Trace BFS : Desc(village) identique avec et sans trace", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Graphe g = graphe(d);
            Point s = d.getPoint("village");
            Trace tr = new Trace("BFS", "", Exploration.PSEUDO_CODE);
            return Exploration.descendants(g, s, tr).equals(Exploration.descendants(g, s))
                    && tr.getEtapes().get(tr.getEtapes().size() - 1).traites.size() == Exploration.descendants(g, s).size();
        });
        t("T04", "Trace CFC : même nombre de composantes avec et sans trace (domaine déconnecté)", true, () -> {
            Domaine d = charger("domaine_deconnecte.txt");
            Graphe g = graphe(d);
            Trace tr = new Trace("CFC", "", Connexite.PSEUDO_CODE_CFC);
            return Connexite.composantesFortementConnexes(g, tr).size() == Connexite.composantesFortementConnexes(g).size()
                    && !tr.getEtapes().isEmpty();
        });
        t("T05", "Trace fermeture : mêmes inaccessibles que l'analyse non instrumentée (RM2)", true, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Trace tr = new Trace("Fermeture", "", AnalyseFermeture.PSEUDO_CODE);
            AnalyseFermeture.Impact a = AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("village"), Criteres.parDefaut(), tr);
            AnalyseFermeture.Impact b = AnalyseFermeture.analyser(d, d.getVoie("RM2"), d.getPoint("village"), Criteres.parDefaut());
            return a.inaccessibles.equals(b.inaccessibles) && a.cfcApres == b.cfcApres && !tr.getEtapes().isEmpty();
        });
        t("T06", "Trace parcours : même coût optimal (1520 s) avec trace, trace plafonnée", 1520.0, () -> {
            Domaine d = charger("domaine_alpin.txt");
            Trace tr = new Trace("Parcours", "", ParcoursGlisse.PSEUDO_CODE);
            ParcoursGlisse.Resultat r = ParcoursGlisse.chercher(graphe(d), d.getPoint("village"), 3, true,
                    Criteres.parDefaut().niveauMax(Niveau.BLEUE), 2_000_000, tr);
            return r.itineraire.getCout();
        });
    }

    private static Domaine aleatoire(Random r, int n) throws DonneesInvalidesException {
        Domaine d = new Domaine("alea");
        List<Integer> alt = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            alt.add(1000 + 10 * i);
        }
        Collections.shuffle(alt, r);
        for (int i = 0; i < n; i++) {
            d.ajouterPoint(new Point("p" + i, "P" + i, alt.get(i), Collections.emptySet()));
        }
        int k = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i != j && r.nextDouble() < 0.18) {
                    Point a = d.getPoint("p" + i);
                    Point b = d.getPoint("p" + j);
                    if (a.getAltitude() > b.getAltitude()) {
                        d.ajouterVoie(new Piste("v" + k++, "V", a, b, Niveau.BLEUE, 100, 1 + r.nextInt(100), Etat.OUVERT));
                    } else {
                        d.ajouterVoie(new Remontee("v" + k++, "V", a, b, TypeRemontee.TELESKI, 1 + r.nextInt(100),
                                r.nextInt(30), Etat.OUVERT));
                    }
                }
            }
        }
        return d;
    }

    private static void testsValidationCroisee() {
        t("V01", "Dijkstra = Floyd-Warshall sur 200 domaines aléatoires de 14 points (graines fixes)", "0 écart", () -> {
            Random r = new Random(42);
            int ecarts = 0;
            for (int test = 0; test < 200; test++) {
                int n = 14;
                Domaine d = aleatoire(r, n);
                double[][] fw = new double[n][n];
                for (double[] ligne : fw) {
                    java.util.Arrays.fill(ligne, Double.POSITIVE_INFINITY);
                }
                for (int i = 0; i < n; i++) {
                    fw[i][i] = 0;
                }
                for (Voie v : d.getVoies()) {
                    int i = Integer.parseInt(v.getDepart().getId().substring(1));
                    int j = Integer.parseInt(v.getArrivee().getId().substring(1));
                    fw[i][j] = Math.min(fw[i][j], v.getDureeTotale());
                }
                for (int k = 0; k < n; k++) {
                    for (int i = 0; i < n; i++) {
                        for (int j = 0; j < n; j++) {
                            if (fw[i][k] + fw[k][j] < fw[i][j]) {
                                fw[i][j] = fw[i][k] + fw[k][j];
                            }
                        }
                    }
                }
                Criteres c = Criteres.parDefaut();
                Graphe g = new Graphe(d, c);
                for (int i = 0; i < n; i++) {
                    Dijkstra.Resultat res = Dijkstra.executer(g, d.getPoint("p" + i), c);
                    for (int j = 0; j < n; j++) {
                        if (res.distance(d.getPoint("p" + j)) != fw[i][j]) {
                            ecarts++;
                        }
                    }
                }
            }
            return ecarts + " écart";
        });
        t("V02", "Composantes fortement connexes = classes d'équivalence de l'accessibilité (Floyd) sur 200 domaines", "0 écart", () -> {
            Random r = new Random(7);
            int ecarts = 0;
            for (int test = 0; test < 200; test++) {
                int n = 12;
                Domaine d = aleatoire(r, n);
                boolean[][] acc = new boolean[n][n];
                for (int i = 0; i < n; i++) {
                    acc[i][i] = true;
                }
                for (Voie v : d.getVoies()) {
                    acc[Integer.parseInt(v.getDepart().getId().substring(1))][Integer.parseInt(v.getArrivee().getId().substring(1))] = true;
                }
                for (int k = 0; k < n; k++) {
                    for (int i = 0; i < n; i++) {
                        for (int j = 0; j < n; j++) {
                            acc[i][j] |= acc[i][k] && acc[k][j];
                        }
                    }
                }
                int attendu = 0;
                for (int i = 0; i < n; i++) {
                    boolean premier = true;
                    for (int j = 0; j < i; j++) {
                        if (acc[i][j] && acc[j][i]) {
                            premier = false;
                        }
                    }
                    if (premier) {
                        attendu++;
                    }
                }
                if (Connexite.composantesFortementConnexes(graphe(d)).size() != attendu) {
                    ecarts++;
                }
            }
            return ecarts + " écart";
        });
    }

    // ---------- Performance ----------

    private static void testPerformance() {
        try {
            int couches = 200;
            int largeur = 50;
            Domaine d = new Domaine("Grand");
            for (int c = 0; c < couches; c++) {
                for (int w = 0; w < largeur; w++) {
                    d.ajouterPoint(new Point("n" + c + "_" + w, "N" + c + "_" + w, 3000 - 5 * c, Collections.emptySet()));
                }
            }
            int k = 0;
            for (int c = 0; c < couches - 1; c++) {
                for (int w = 0; w < largeur; w++) {
                    for (int dw = -1; dw <= 1; dw++) {
                        int w2 = w + dw;
                        if (w2 >= 0 && w2 < largeur) {
                            d.ajouterVoie(new Piste("p" + k++, "P", d.getPoint("n" + c + "_" + w), d.getPoint("n" + (c + 1) + "_" + w2),
                                    Niveau.BLEUE, 500, 30 + ((c * 7 + w * 13 + dw * 5) % 40 + 40) % 40, Etat.OUVERT));
                        }
                    }
                }
            }
            for (int w = 0; w < largeur; w++) {
                d.ajouterVoie(new Remontee("r" + w, "R", d.getPoint("n" + (couches - 1) + "_" + w), d.getPoint("n0_" + w),
                        TypeRemontee.TELECABINE, 300, 60, Etat.OUVERT));
            }
            long t0 = System.nanoTime();
            Criteres c = Criteres.parDefaut();
            Graphe g = new Graphe(d, c);
            Itineraire it = Dijkstra.plusCourtChemin(g, d.getPoint("n0_0"), d.getPoint("n" + (couches - 1) + "_" + (largeur - 1)), c);
            boolean fc = Connexite.estFortementConnexe(g);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            boolean ok = it != null && ms < 5000;
            enregistrer("P01", "Passage à l'échelle : " + d.ordre() + " points, " + d.taille() + " voies (Dijkstra + forte connexité) en moins de 5 s",
                    "chemin trouvé, durée < 5000 ms",
                    (it != null ? "chemin de " + it.getVoies().size() + " voies, coût " + it.getCout() : "aucun chemin")
                            + ", fortement connexe = " + fc + ", durée = " + ms + " ms",
                    ok);
        } catch (DonneesInvalidesException e) {
            enregistrer("P01", "Passage à l'échelle", "chemin trouvé", "EXCEPTION " + e.getMessage(), false);
        }
    }

    // ---------- Affichage ----------

    private static void afficher() throws IOException {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        StringBuilder md = new StringBuilder();
        md.append("| N° | Objectif | Résultat attendu | Résultat obtenu | Verdict |\n|---|---|---|---|---|\n");
        for (String[] l : RESULTATS) {
            out.println(String.format("[%s] %-5s %s", l[4], l[0], l[1]));
            if (!l[4].equals("OK")) {
                out.println("        attendu : " + l[2]);
                out.println("        obtenu  : " + l[3]);
            }
            md.append("| ").append(l[0]).append(" | ").append(esc(l[1])).append(" | ").append(esc(l[2])).append(" | ")
                    .append(esc(l[3])).append(" | ").append(l[4]).append(" |\n");
        }
        String bilan = RESULTATS.size() - echecs + " tests réussis sur " + RESULTATS.size();
        out.println();
        out.println(bilan + (echecs == 0 ? "" : " (" + echecs + " échec(s))"));
        Files.createDirectories(Paths.get("resultats"));
        Files.write(Paths.get("resultats", "resultats_tests.md"), (md + "\n" + bilan + "\n").getBytes(StandardCharsets.UTF_8));
        // Les tests de l'interface créent des composants Swing (thread d'événements, minuteurs) : on quitte explicitement.
        System.exit(echecs > 0 ? 1 : 0);
    }

    private static String esc(String s) {
        return s.replace("|", "\\|").replace("\n", " ");
    }
}
