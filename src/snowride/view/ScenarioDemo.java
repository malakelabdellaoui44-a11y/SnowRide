package snowride.view;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Paths;
import java.util.Scanner;

import snowride.algo.Criteres;
import snowride.algo.Itineraire;
import snowride.algo.ParcoursGlisse;
import snowride.controller.AccesRefuseException;
import snowride.controller.ControleurDomaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Niveau;
import snowride.model.Role;
import snowride.model.Utilisateur;

/**
 * Scénario de démonstration non interactif simulant un fonctionnement multi-utilisateurs :
 * un gestionnaire modifie l'état du domaine pendant que des usagers consultent les bornes.
 */
public final class ScenarioDemo {
    private ScenarioDemo() {
    }

    /**
     * Exécute le scénario.
     *
     * @param dossierDonnees dossier contenant les fichiers de domaines
     * @param out            flux d'affichage
     * @throws IOException               fichier illisible
     * @throws DonneesInvalidesException données invalides
     */
    public static void executer(String dossierDonnees, PrintStream out)
            throws IOException, DonneesInvalidesException {
        ControleurDomaine ctrl = new ControleurDomaine();
        ctrl.chargerDomaine(Paths.get(dossierDonnees, "domaine_alpin.txt"));
        VueConsole vue = new VueConsole(ctrl, new Scanner(""), out);
        Utilisateur borne1 = new Utilisateur("Borne 1", Role.USAGER);
        Utilisateur borne2 = new Utilisateur("Borne 2", Role.USAGER);
        Utilisateur marc = new Utilisateur("Marc (pisteur)", Role.GESTIONNAIRE);

        try {
            titre(out, "1. Borne 1 : pistes et remontées actuellement disponibles");
            vue.afficherVoies(ctrl.voiesOuvertes());

            titre(out, "2. Borne 1 : itinéraire Village -> Aiguille (le plus rapide)");
            out.println(ctrl.rechercherItineraire("village", "aiguille", Criteres.parDefaut()));

            titre(out, "3. Borne 2 : retour Aiguille -> Village, niveau maximal ROUGE");
            out.println(ctrl.rechercherItineraire("aiguille", "village", Criteres.parDefaut().niveauMax(Niveau.ROUGE)));

            titre(out, "4. Borne 2 : retour Aiguille -> Village, niveau maximal BLEUE (aucune solution)");
            Itineraire none = ctrl.rechercherItineraire("aiguille", "village", Criteres.parDefaut().niveauMax(Niveau.BLEUE));
            out.println(none == null ? "Aucun itinéraire possible." : none.toString());

            titre(out, "5. Borne 1 : parcours de 3 descentes minimum avec retour au village (niveau max BLEUE)");
            ParcoursGlisse.Resultat r = ctrl.rechercherParcours("village", 3, true, Criteres.parDefaut().niveauMax(Niveau.BLEUE));
            out.println(r.itineraire + "\n(" + r.noeuds + " noeuds explorés, exhaustif : " + r.exhaustif + ")");

            titre(out, "6. Une borne tente de fermer une piste (refusé)");
            try {
                ctrl.changerEtat(borne1, "PS1", Etat.FERME);
            } catch (AccesRefuseException e) {
                out.println("Erreur : " + e.getMessage());
            }

            titre(out, "7. Marc étudie la fermeture du Télésiège du Col (RM2), depuis le village");
            vue.afficherImpact(ctrl.analyserFermeture(marc, "RM2", "village"));

            titre(out, "8. Marc ferme RM2 : toutes les bornes sont prévenues");
            ctrl.changerEtat(marc, "RM2", Etat.FERME);

            titre(out, "9. Borne 1 : le même itinéraire Village -> Aiguille");
            Itineraire apres = ctrl.rechercherItineraire("village", "aiguille", Criteres.parDefaut());
            out.println(apres == null ? "Aucun itinéraire possible avec l'état actuel du domaine." : apres.toString());

            titre(out, "10. Marc : rapport de connexité après la fermeture");
            vue.afficherRapport(ctrl.rapportConnexite(marc));

            titre(out, "11. Marc rouvre RM2 puis ouvre la Face Nord (PS13)");
            ctrl.changerEtat(marc, "RM2", Etat.OUVERT);
            ctrl.changerEtat(marc, "PS13", Etat.OUVERT);
            out.println(ctrl.rechercherItineraire("crete", "lac", Criteres.parDefaut()));
            out.println("(consulté par " + borne2 + ")");
        } catch (AccesRefuseException e) {
            out.println("Erreur inattendue : " + e.getMessage());
        }
    }

    private static void titre(PrintStream out, String t) {
        out.println();
        out.println("--- " + t + " ---");
    }
}
