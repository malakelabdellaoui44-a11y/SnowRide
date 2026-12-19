package snowride.gui.moteur;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

/**
 * Caméra 2D : zoom et déplacement lissés (interpolation exponentielle). Les consignes
 * ({@code cibleX}, {@code cibleY}, {@code cibleZoom}) sont modifiées par la souris ou les
 * boutons ; la caméra réelle les rejoint progressivement à chaque {@link #avancer(double)}.
 */
public final class Camera {
    private double cx;
    private double cy;
    private double zoom = 1;
    private double cibleX;
    private double cibleY;
    private double cibleZoom = 1;
    private double largeur = 1280;
    private double hauteur = 720;
    private double zoomMin = 0.2;
    private double zoomMax = 5;
    private double rapidite = 7;

    /** Définit la taille de la vue (à appeler au redimensionnement). */
    public void tailleVue(double w, double h) {
        this.largeur = Math.max(1, w);
        this.hauteur = Math.max(1, h);
    }

    /** Définit les limites de zoom. */
    public void limitesZoom(double min, double max) {
        this.zoomMin = min;
        this.zoomMax = max;
        this.cibleZoom = Math.max(min, Math.min(max, cibleZoom));
    }

    /** Place immédiatement la caméra (sans animation). */
    public void placer(double x, double y, double z) {
        cx = cibleX = x;
        cy = cibleY = y;
        zoom = cibleZoom = Math.max(zoomMin, Math.min(zoomMax, z));
    }

    /** Consigne : centrer sur (x, y) avec un zoom donné (animé). */
    public void centrerSur(double x, double y, double z) {
        cibleX = x;
        cibleY = y;
        cibleZoom = Math.max(zoomMin, Math.min(zoomMax, z));
    }

    /** Consigne : centrer sans changer le zoom. */
    public void centrerSur(double x, double y) {
        cibleX = x;
        cibleY = y;
    }

    /** Zoom multiplicatif ancré sur un point de l'écran (la molette « zoome sous le curseur »). */
    public void zoomer(double facteur, double ecranX, double ecranY) {
        Point2D.Double avant = versBase(ecranX, ecranY, true);
        cibleZoom = Math.max(zoomMin, Math.min(zoomMax, cibleZoom * facteur));
        // après le zoom, le point sous le curseur doit rester le même
        cibleX = avant.x - (ecranX - largeur / 2) / cibleZoom;
        cibleY = avant.y - (ecranY - hauteur / 2) / cibleZoom;
    }

    /** Déplacement en pixels d'écran (glisser-déposer). */
    public void deplacerEcran(double dx, double dy) {
        cibleX -= dx / cibleZoom;
        cibleY -= dy / cibleZoom;
        cx = cibleX;
        cy = cibleY;
    }

    /** Fait avancer l'animation de la caméra. */
    public void avancer(double dt) {
        double k = 1 - Math.exp(-rapidite * dt);
        cx += (cibleX - cx) * k;
        cy += (cibleY - cy) * k;
        zoom += (cibleZoom - zoom) * k;
    }

    /** @return transformation base -> écran */
    public AffineTransform transformation() {
        AffineTransform t = new AffineTransform();
        t.translate(largeur / 2, hauteur / 2);
        t.scale(zoom, zoom);
        t.translate(-cx, -cy);
        return t;
    }

    /**
     * Convertit un point d'écran en coordonnées de base.
     *
     * @param ex     abscisse écran
     * @param ey     ordonnée écran
     * @param cible  true pour utiliser la consigne plutôt que l'état animé
     * @return point de base
     */
    public Point2D.Double versBase(double ex, double ey, boolean cible) {
        double z = cible ? cibleZoom : zoom;
        double x = cible ? cibleX : cx;
        double y = cible ? cibleY : cy;
        return new Point2D.Double(x + (ex - largeur / 2) / z, y + (ey - hauteur / 2) / z);
    }

    /** Convertit un point de base en point d'écran. */
    public Point2D.Double versEcran(double bx, double by) {
        return new Point2D.Double((bx - cx) * zoom + largeur / 2, (by - cy) * zoom + hauteur / 2);
    }

    /** @return zoom courant */
    public double getZoom() {
        return zoom;
    }

    /** @return consigne de zoom */
    public double getCibleZoom() {
        return cibleZoom;
    }

    /** @return centre x courant */
    public double getCx() {
        return cx;
    }

    /** @return centre y courant */
    public double getCy() {
        return cy;
    }

    /** @return true si la caméra a presque atteint sa consigne */
    public boolean stable() {
        return Math.abs(cx - cibleX) < 0.3 && Math.abs(cy - cibleY) < 0.3 && Math.abs(zoom - cibleZoom) < 0.002;
    }
}
