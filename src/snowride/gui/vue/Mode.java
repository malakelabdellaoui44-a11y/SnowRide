package snowride.gui.vue;

import java.awt.Graphics2D;

import javax.swing.JComponent;

import snowride.model.Point;
import snowride.model.Voie;

/** Un mode de l'application (skieur, gestionnaire, visualisation des algorithmes). */
public interface Mode {
    /** @return le panneau latéral du mode */
    JComponent panneau();

    /** Appelé quand le mode devient actif. */
    void activer();

    /** Appelé quand on quitte le mode. */
    void desactiver();

    /** Appelé quand le domaine affiché a changé (nouveau contexte prêt). */
    void domaineChange();

    /**
     * Clic sur la carte.
     *
     * @param p point cliqué (peut être null)
     * @param v voie cliquée (peut être null)
     */
    void clic(Point p, Voie v);

    /** Mise à jour de la logique (dt en secondes). */
    void mettreAJour(double dt);

    /** Dessin supplémentaire sur la scène (en espace écran). */
    void peindre(Graphics2D g, int largeur, int hauteur);

    /** Touche espace : pause / reprise. */
    void espace();

    /** @return largeur réservée à droite par le panneau (pour centrer la carte) */
    int largeurPanneau();
}
