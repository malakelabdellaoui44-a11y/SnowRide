package snowride.gui.vue;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import snowride.gui.rendu.Palette;
import snowride.model.DonneesInvalidesException;

/**
 * Fenêtre principale de l'application graphique SnowRide : héberge la scène animée, instancie les trois modes,
 * relie les boutons du menu et gère le plein écran (F11), la pause (Espace) et la sortie (Échap).
 */
public final class FenetrePrincipale extends JFrame {
    private static final long serialVersionUID = 1L;

    private final AppGraphique app;
    private final ScenePanel scene;
    private final PanneauSkieur skieur;
    private final PanneauGestionnaire gestionnaire;
    private final PanneauPedago pedago;
    private final ScenarioAuto demo;
    private final Path dossierDonnees;
    private boolean plein;
    private java.awt.Rectangle fenetreAvant;
    private FenetreConsole console;

    /**
     * @param app            état de l'application (contrôleur déjà chargé avec les domaines)
     * @param dossierDonnees dossier proposé pour le chargement d'un nouveau domaine
     */
    public FenetrePrincipale(AppGraphique app, Path dossierDonnees) {
        super("SnowRide — gestion d'un domaine skiable");
        this.app = app;
        this.dossierDonnees = dossierDonnees;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        scene = new ScenePanel(app);
        skieur = new PanneauSkieur(scene);
        gestionnaire = new PanneauGestionnaire(scene);
        pedago = new PanneauPedago(scene);
        demo = new ScenarioAuto(scene, skieur, gestionnaire, pedago);
        setLayout(new BorderLayout());
        add(scene, BorderLayout.CENTER);
        setMinimumSize(new Dimension(1000, 640));
        setSize(1440, 860);
        setLocationRelativeTo(null);

        scene.menu().actions(
                () -> scene.activerMode(skieur),
                () -> scene.activerMode(gestionnaire),
                () -> scene.activerMode(pedago),
                demo::demarrer,
                this::ouvrirConsole,
                this::basculerPleinEcran,
                this::chargerDomaine);
        scene.barre().setSurPlein(this::basculerPleinEcran);
        scene.barre().setSurConsole(this::ouvrirConsole);
        scene.menu().majDomaines();

        JComponent racine = getRootPane();
        racine.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "plein");
        racine.getActionMap().put("plein", new javax.swing.AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                basculerPleinEcran();
            }
        });
        racine.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "echap");
        racine.getActionMap().put("echap", new javax.swing.AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                echap();
            }
        });
        racine.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "espace");
        racine.getActionMap().put("espace", new javax.swing.AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (scene.mode() != null) {
                    scene.mode().espace();
                }
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                scene.arreter();
            }
        });
        SwingUtilities.invokeLater(() -> scene.domaineChange());
    }

    private void echap() {
        if (demo.isActif()) {
            demo.arreter();
            scene.legende(null, null);
            scene.afficherMenu();
        } else if (plein) {
            basculerPleinEcran();
        } else if (!scene.isEnMenu()) {
            scene.afficherMenu();
        }
    }

    /** Active ou désactive le plein écran. */
    public void basculerPleinEcran() {
        GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        boolean activer = !plein;
        dispose();
        setUndecorated(activer);
        if (activer) {
            fenetreAvant = getBounds();
            if (gd.isFullScreenSupported()) {
                gd.setFullScreenWindow(this);
            } else {
                setExtendedState(MAXIMIZED_BOTH);
            }
        } else {
            if (gd.getFullScreenWindow() == this) {
                gd.setFullScreenWindow(null);
            }
            setExtendedState(NORMAL);
            if (fenetreAvant != null) {
                setBounds(fenetreAvant);
            }
        }
        plein = activer;
        setVisible(true);
        scene.requestFocusInWindow();
    }

    /** Ouvre la console d'origine, branchée sur le même contrôleur. */
    public void ouvrirConsole() {
        if (console != null && console.isDisplayable()) {
            console.toFront();
            return;
        }
        console = new FenetreConsole(app.ctrl, () -> {
            scene.menu().majDomaines();
            scene.domaineChange();
        });
        console.setVisible(true);
    }

    /** Charge un fichier de domaine choisi par l'utilisateur et l'affiche. */
    public void chargerDomaine() {
        JFileChooser fc = new JFileChooser(dossierDonnees.toFile());
        fc.setDialogTitle("Charger un domaine skiable");
        fc.setFileFilter(new FileNameExtensionFilter("Domaines SnowRide (*.txt)", "txt"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            var d = app.chargerFichier(fc.getSelectedFile().toPath());
            app.selectionner(d.getNom());
            scene.menu().majDomaines();
            scene.domaineChange();
            scene.notifier("Domaine chargé", "« " + d.getNom() + " » : " + d.ordre() + " points, " + d.taille() + " voies. "
                    + "La station est générée automatiquement.", Palette.OK, 6);
        } catch (IOException e) {
            scene.notifier("Fichier illisible", String.valueOf(e.getMessage()), Palette.ALERTE, 8);
        } catch (DonneesInvalidesException e) {
            scene.notifier("Domaine invalide", String.valueOf(e.getMessage()), Palette.ALERTE, 10);
        }
    }

    /** @return la scène (tests et captures d'écran) */
    public ScenePanel scene() {
        return scene;
    }

    /** @return mode skieur */
    public PanneauSkieur skieur() {
        return skieur;
    }

    /** @return mode gestionnaire */
    public PanneauGestionnaire gestionnaire() {
        return gestionnaire;
    }

    /** @return mode pédagogique */
    public PanneauPedago pedago() {
        return pedago;
    }

    /** @return scénario de démonstration */
    public ScenarioAuto demo() {
        return demo;
    }
}
