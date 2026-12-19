package snowride.gui.vue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import snowride.gui.moteur.Environnement;
import snowride.gui.rendu.Palette;

/** Barre supérieure : retour au menu, domaine, bascule station / graphe, heure, météo, options. */
public final class BarreHaute extends JPanel {
    private static final long serialVersionUID = 1L;
    private final AppGraphique app;
    private final ScenePanel scene;
    private final Bouton btnStation;
    private final Bouton btnGraphe;
    private final Selecteur<String> domaines;
    private final JLabel titre = Ui.label("", 15f, true, Palette.TEXTE);
    private final JLabel heure = Ui.label("11:00", 12.5f, true, Palette.TEXTE);
    private final Curseur curseurHeure;
    private Runnable surPlein = () -> { };
    private Runnable surConsole = () -> { };

    /**
     * @param app   état
     * @param scene scène
     */
    public BarreHaute(AppGraphique app, ScenePanel scene) {
        this.app = app;
        this.scene = scene;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 14, 6, 14));
        Bouton menu = new Bouton("‹  Menu", Bouton.Style.SECONDAIRE, scene::afficherMenu);
        add(menu);
        add(Box.createRigidArea(new Dimension(14, 0)));
        add(titre);
        add(Box.createRigidArea(new Dimension(18, 0)));
        domaines = new Selecteur<>(app.ctrl.nomsDomaines(), s -> s, nom -> {
            app.selectionner(nom);
            scene.domaineChange();
        });
        domaines.setPreferredSize(new Dimension(210, 34));
        domaines.setMaximumSize(new Dimension(210, 34));
        add(domaines);
        add(Box.createRigidArea(new Dimension(14, 0)));
        btnStation = new Bouton("Station", Bouton.Style.SECONDAIRE, () -> scene.basculerVue(false));
        btnGraphe = new Bouton("Graphe", Bouton.Style.SECONDAIRE, () -> scene.basculerVue(true));
        add(btnStation);
        add(Box.createRigidArea(new Dimension(4, 0)));
        add(btnGraphe);
        add(Box.createHorizontalGlue());
        add(heure);
        add(Box.createRigidArea(new Dimension(8, 0)));
        curseurHeure = new Curseur(0, 24, 11, v -> {
            app.env.setHeure(v);
            majHeure();
        });
        curseurHeure.setPreferredSize(new Dimension(130, 26));
        curseurHeure.setMaximumSize(new Dimension(130, 26));
        add(curseurHeure);
        add(Box.createRigidArea(new Dimension(12, 0)));
        Selecteur<Environnement.Meteo> meteo = new Selecteur<>(List.of(Environnement.Meteo.values()),
                Environnement.Meteo::getLibelle, app.env::setMeteo);
        meteo.set(app.env.getMeteo());
        meteo.setPreferredSize(new Dimension(170, 34));
        meteo.setMaximumSize(new Dimension(170, 34));
        add(meteo);
        add(Box.createRigidArea(new Dimension(10, 0)));
        add(new Bouton("Recentrer", Bouton.Style.DISCRET, scene::recentrer));
        add(Box.createRigidArea(new Dimension(4, 0)));
        Bouton son = new Bouton(app.sons.isActif() ? "Son : oui" : "Son : non", Bouton.Style.DISCRET, null);
        son.setAction(() -> {
            app.sons.setActif(!app.sons.isActif());
            son.setTexte(app.sons.isActif() ? "Son : oui" : "Son : non");
        });
        add(son);
        add(Box.createRigidArea(new Dimension(4, 0)));
        add(new Bouton("Plein écran", Bouton.Style.DISCRET, () -> surPlein.run()));
        add(Box.createRigidArea(new Dimension(4, 0)));
        add(new Bouton("Console", Bouton.Style.DISCRET, () -> surConsole.run()));
        majVue();
    }

    /** Action du bouton plein écran. */
    public void setSurPlein(Runnable r) {
        this.surPlein = r;
    }

    /** Action du bouton console. */
    public void setSurConsole(Runnable r) {
        this.surConsole = r;
    }

    /** Met à jour l'affichage du titre du mode et des boutons de vue. */
    public void majVue() {
        btnStation.setSelectionne(!scene.isVueGraphe());
        btnGraphe.setSelectionne(scene.isVueGraphe());
        List<String> noms = app.ctrl.nomsDomaines();
        domaines.setValeurs(noms);
        if (app.domaine() != null) {
            domaines.set(app.domaine().getNom());
        }
        curseurHeure.setValeur(app.env.getHeure());
        majHeure();
    }

    /** Titre du mode courant. */
    public void setTitre(String t) {
        titre.setText(t);
    }

    private void majHeure() {
        heure.setText(app.env.libelleHeure());
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setPaint(new GradientPaint(0, 0, new Color(6, 14, 28, 235), 0, getHeight(), new Color(6, 14, 28, 0)));
        g.fillRect(0, 0, getWidth(), getHeight() + 14);
        g.dispose();
        super.paintComponent(g0);
    }
}
