package snowride;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import snowride.controller.ControleurDomaine;
import snowride.gui.vue.AppGraphique;
import snowride.gui.vue.FenetrePrincipale;

/**
 * <b>Point d'entrée de l'application graphique SnowRide</b> (Swing + Java2D, sans dépendance externe).
 * Le mode console d'origine reste disponible : via {@link Main}, ou depuis le menu graphique (« Mode console »).
 *
 * <p>Usage : {@code java -cp out snowride.MainGraphique [dossier-de-données]} (par défaut : {@code data}).
 */
public final class MainGraphique {
    private MainGraphique() {
    }

    /** @param args dossier de données optionnel */
    public static void main(String[] args) {
        System.setProperty("sun.java2d.opengl", "false");
        Path dossier = Paths.get(args.length > 0 ? args[0] : "data");
        if (!Files.isDirectory(dossier)) {
            // lancement depuis un autre répertoire de travail (IntelliJ) : on remonte chercher « data »
            Path essai = Paths.get("").toAbsolutePath();
            while (essai != null && !Files.isDirectory(essai.resolve("data"))) {
                essai = essai.getParent();
            }
            if (essai != null) {
                dossier = essai.resolve("data");
            } else {
                // double-clic sur le JAR : le dossier data est à côté (ou au-dessus) du fichier .jar
                try {
                    Path jar = Paths.get(MainGraphique.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                    Path cherche = Files.isDirectory(jar) ? jar : jar.getParent();
                    while (cherche != null && !Files.isDirectory(cherche.resolve("data"))) {
                        cherche = cherche.getParent();
                    }
                    if (cherche != null) {
                        dossier = cherche.resolve("data");
                    }
                } catch (java.net.URISyntaxException | RuntimeException e) {
                    // on garde le dossier par défaut : un message d'erreur clair sera affiché plus bas
                }
            }
        }
        final Path donnees = dossier;
        SwingUtilities.invokeLater(() -> {
            AppGraphique app = new AppGraphique(new ControleurDomaine());
            List<String> erreurs = app.chargerDossier(donnees);
            if (app.ctrl.nomsDomaines().isEmpty()) {
                JOptionPane.showMessageDialog(null, "Aucun domaine valide trouvé dans « " + donnees.toAbsolutePath() + " ».\n"
                        + String.join("\n", erreurs), "SnowRide", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
            new FenetrePrincipale(app, donnees).setVisible(true);
        });
    }
}
