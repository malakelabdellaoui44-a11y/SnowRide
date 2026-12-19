package snowride.gui.moteur;

import java.awt.geom.Point2D;

/**
 * Projection isométrique 2,5D. Le monde est un carré [0,1]² (coordonnées u, v) surmonté d'une
 * hauteur z. L'écran « de base » (avant caméra) est obtenu par :
 * <pre>
 *   sx = (X − Y) · cos 30° · ÉCHELLE        sy = (X + Y) · sin 30° · ÉCHELLE − z
 * </pre>
 * avec X = u · TAILLE et Y = v · TAILLE. La caméra (zoom + déplacement) est ensuite appliquée
 * par une transformation affine : les formes sont donc calculées une seule fois.
 */
public final class Projection {
    /** Côté du monde en unités. */
    public static final double TAILLE = 1000;
    /** Échelle horizontale de base. */
    public static final double ECHELLE = 0.9;
    private static final double COS30 = Math.sqrt(3) / 2;

    private Projection() {
    }

    /** @return abscisse de base */
    public static double sx(double u, double v) {
        return (u - v) * TAILLE * COS30 * ECHELLE;
    }

    /** @return ordonnée de base */
    public static double sy(double u, double v, double z) {
        return (u + v) * TAILLE * 0.5 * ECHELLE - z;
    }

    /**
     * @param u abscisse monde
     * @param v ordonnée monde
     * @param z hauteur
     * @return point en coordonnées de base
     */
    public static Point2D.Double projeter(double u, double v, double z) {
        return new Point2D.Double(sx(u, v), sy(u, v, z));
    }

    /**
     * Inverse de la projection pour un plan horizontal de hauteur z connue.
     *
     * @param bx abscisse de base
     * @param by ordonnée de base
     * @param z  hauteur supposée
     * @return {u, v}
     */
    public static double[] inverse(double bx, double by, double z) {
        double a = bx / (TAILLE * COS30 * ECHELLE); // u - v
        double b = (by + z) / (TAILLE * 0.5 * ECHELLE); // u + v
        return new double[] {(a + b) / 2, (b - a) / 2};
    }

    /** @return profondeur (plus grand = plus proche de l'observateur) */
    public static double profondeur(double u, double v) {
        return u + v;
    }
}
