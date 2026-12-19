package snowride.gui.rendu;

import java.awt.Color;

import snowride.model.Niveau;

/** Couleurs de l'application (charte unique pour la station, le graphe et l'interface). */
public final class Palette {
    /** Bleu nuit des panneaux. */
    public static final Color FOND_PANNEAU = new Color(12, 24, 41);
    /** Bleu nuit plus clair. */
    public static final Color PANNEAU_CLAIR = new Color(22, 40, 66);
    /** Bleu glacier (accent principal). */
    public static final Color GLACE = new Color(91, 192, 235);
    /** Orange coucher de soleil (accent secondaire). */
    public static final Color ORANGE = new Color(244, 162, 89);
    /** Texte principal. */
    public static final Color TEXTE = new Color(236, 244, 250);
    /** Texte atténué. */
    public static final Color TEXTE_DOUX = new Color(150, 176, 200);
    /** Vert d'état OK. */
    public static final Color OK = new Color(88, 214, 141);
    /** Rouge d'alerte. */
    public static final Color ALERTE = new Color(235, 87, 87);
    /** Or du chemin optimal. */
    public static final Color OR = new Color(255, 205, 86);

    private Palette() {
    }

    /**
     * @param n niveau de piste
     * @return couleur officielle : verte, bleue, rouge, noire
     */
    public static Color niveau(Niveau n) {
        switch (n) {
            case VERTE:
                return new Color(52, 190, 98);
            case BLEUE:
                return new Color(40, 130, 240);
            case ROUGE:
                return new Color(231, 65, 72);
            default:
                return new Color(30, 32, 40);
        }
    }

    /**
     * Mélange deux couleurs.
     *
     * @param a couleur A
     * @param b couleur B
     * @param t 0 = A, 1 = B
     * @return mélange
     */
    public static Color melange(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    /** @return couleur avec transparence donnée (0..255) */
    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    /** @return couleur plus sombre (facteur < 1) ou plus claire (> 1) */
    public static Color luminosite(Color c, double f) {
        return new Color(Math.max(0, Math.min(255, (int) (c.getRed() * f))),
                Math.max(0, Math.min(255, (int) (c.getGreen() * f))),
                Math.max(0, Math.min(255, (int) (c.getBlue() * f))), c.getAlpha());
    }
}
