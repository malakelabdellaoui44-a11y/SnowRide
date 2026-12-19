package snowride.gui.vue;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import snowride.controller.ControleurDomaine;
import snowride.gui.moteur.Environnement;
import snowride.model.Domaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Role;
import snowride.model.Utilisateur;

/**
 * État global de l'application graphique : contrôleur métier (le même que le mode console),
 * utilisateurs, environnement, sons, et cache des contextes de rendu par domaine.
 */
public final class AppGraphique {
    /** Contrôleur métier partagé avec le mode console. */
    public final ControleurDomaine ctrl;
    /** Utilisateur « skieur » (droits d'usager). */
    public final Utilisateur usager = new Utilisateur("Skieur", Role.USAGER);
    /** Utilisateur « gestionnaire » (peut ouvrir / fermer). */
    public final Utilisateur gestionnaire = new Utilisateur("Poste de contrôle", Role.GESTIONNAIRE);
    /** Environnement (heure, météo). */
    public final Environnement env = new Environnement();
    /** Effets sonores. */
    public final Sons sons = new Sons();
    /** Afficher les noms des points. */
    public boolean afficherNoms = true;
    private final Map<String, ContexteDomaine> contextes = new HashMap<>();

    /** @param ctrl contrôleur partagé */
    public AppGraphique(ControleurDomaine ctrl) {
        this.ctrl = ctrl;
    }

    /**
     * Charge tous les domaines valides d'un dossier (les sous-dossiers, comme les fichiers
     * invalides de test, sont ignorés).
     *
     * @param dossier dossier de données
     * @return messages d'erreur éventuels (fichiers refusés)
     */
    public List<String> chargerDossier(Path dossier) {
        List<String> erreurs = new ArrayList<>();
        if (!Files.isDirectory(dossier)) {
            return erreurs;
        }
        List<Path> fichiers = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dossier, "*.txt")) {
            for (Path p : ds) {
                fichiers.add(p);
            }
        } catch (IOException e) {
            erreurs.add("Dossier illisible : " + e.getMessage());
        }
        fichiers.sort(null);
        // le domaine alpin en premier : c'est le plus riche
        fichiers.sort((a, b) -> Boolean.compare(!a.getFileName().toString().contains("alpin"),
                !b.getFileName().toString().contains("alpin")));
        for (Path p : fichiers) {
            try {
                ctrl.chargerDomaine(p);
            } catch (IOException | DonneesInvalidesException e) {
                erreurs.add(p.getFileName() + " : " + e.getMessage());
            }
        }
        if (!ctrl.nomsDomaines().isEmpty()) {
            try {
                ctrl.selectionnerDomaine(ctrl.nomsDomaines().get(0));
            } catch (DonneesInvalidesException e) {
                erreurs.add(e.getMessage());
            }
        }
        return erreurs;
    }

    /**
     * Charge un nouveau fichier de domaine (n'importe quel domaine valide a automatiquement
     * sa station : positions, relief et décor sont calculés).
     *
     * @param fichier fichier à charger
     * @return le domaine chargé
     * @throws IOException               fichier illisible
     * @throws DonneesInvalidesException données invalides (message avec numéro de ligne)
     */
    public Domaine chargerFichier(Path fichier) throws IOException, DonneesInvalidesException {
        Domaine d = ctrl.chargerDomaine(fichier);
        contextes.remove(d.getNom());
        return d;
    }

    /** @return domaine courant */
    public Domaine domaine() {
        return ctrl.getDomaine();
    }

    /** @return contexte du domaine courant s'il est déjà prêt, sinon null */
    public ContexteDomaine contexteSiPret() {
        Domaine d = ctrl.getDomaine();
        return d == null ? null : contextes.get(d.getNom());
    }

    /**
     * Prépare (en arrière-plan) le contexte de rendu du domaine courant.
     *
     * @param pret appelé dans le thread d'affichage quand le contexte est prêt
     */
    public void preparer(Consumer<ContexteDomaine> pret) {
        Domaine d = ctrl.getDomaine();
        if (d == null) {
            return;
        }
        ContexteDomaine existant = contextes.get(d.getNom());
        if (existant != null) {
            SwingUtilities.invokeLater(() -> pret.accept(existant));
            return;
        }
        new SwingWorker<ContexteDomaine, Void>() {
            @Override
            protected ContexteDomaine doInBackground() {
                return new ContexteDomaine(d);
            }

            @Override
            protected void done() {
                try {
                    ContexteDomaine c = get();
                    contextes.put(d.getNom(), c);
                    pret.accept(c);
                } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
                    throw new IllegalStateException("Préparation du domaine impossible", e);
                }
            }
        }.execute();
    }

    /** Sélectionne un domaine déjà chargé. */
    public void selectionner(String nom) {
        try {
            ctrl.selectionnerDomaine(nom);
        } catch (DonneesInvalidesException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
}
