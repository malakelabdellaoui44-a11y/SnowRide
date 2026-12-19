package snowride;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Scanner;

import snowride.controller.ControleurDomaine;
import snowride.model.DonneesInvalidesException;
import snowride.view.ScenarioDemo;
import snowride.view.VueConsole;

/**
 * Point d'entrée de SnowRide.
 * <ul>
 *   <li>sans argument : menu console sur les domaines du dossier {@code data} ;</li>
 *   <li>{@code --demo} : scénario multi-utilisateurs non interactif ;</li>
 *   <li>sinon : les arguments sont des fichiers de domaines à charger.</li>
 * </ul>
 */
public final class Main {
    private Main() {
    }

    /** @param args arguments de la ligne de commande */
    public static void main(String[] args) {
        PrintStream sortie = new PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8);
        try {
            if (args.length == 1 && args[0].equals("--demo")) {
                ScenarioDemo.executer("data", sortie);
                return;
            }
            String[] fichiers = args.length > 0 ? args
                    : new String[] {"data/domaine_alpin.txt", "data/domaine_mini.txt", "data/domaine_deconnecte.txt"};
            VueConsole.demarrer(new ControleurDomaine(), fichiers, new Scanner(System.in, "UTF-8"), sortie);
        } catch (IOException e) {
            System.err.println("Fichier illisible : " + e.getMessage());
            System.exit(1);
        } catch (DonneesInvalidesException e) {
            System.err.println("Données invalides : " + e.getMessage());
            System.exit(1);
        }
    }
}
