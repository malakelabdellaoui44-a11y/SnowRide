package snowride.gui.rendu;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import snowride.gui.moteur.Bruit;
import snowride.gui.moteur.CourbeVoie;
import snowride.gui.moteur.Decor;
import snowride.gui.moteur.Monde;
import snowride.gui.moteur.Projection;
import snowride.gui.moteur.Terrain;

/**
 * Fabrique, <b>une seule fois par domaine</b>, une image du relief complet : montagne éclairée
 * avec ombres portées des reliefs, neige damée le long des pistes, roches sur les pentes
 * raides, forêts, rochers et chalets. Cette image est ensuite simplement déplacée / zoomée
 * par la caméra à chaque image, ce qui garantit une animation fluide.
 * Une seconde image « nuit » est préparée pour le fondu jour / nuit.
 */
public final class RenduTerrain {
    /** Résolution de rendu par rapport aux coordonnées de base. */
    public static final double ECHELLE_IMAGE = 1.6;
    private static final int M = 320;
    private static final double MARGE = 14;
    private static final double EPAISSEUR = 38;

    private final BufferedImage jour;
    private final BufferedImage nuit;
    /** Pyramide d'images (échelles 1,6 / 0,8 / 0,4) : on dessine toujours la plus proche du zoom, donc vite. */
    private final BufferedImage[] pyramideJour = new BufferedImage[3];
    private final BufferedImage[] pyramideNuit = new BufferedImage[3];
    private static final double[] ECHELLES = {ECHELLE_IMAGE, ECHELLE_IMAGE / 2, ECHELLE_IMAGE / 4};
    private final double minX;
    private final double minY;
    private final double largeur;
    private final double hauteur;

    /** Construit les images pour un monde. */
    public RenduTerrain(Monde monde) {
        Terrain t = monde.getTerrain();
        double zMax = t.hauteurMax() + 70;
        this.minX = Projection.sx(0, 1) - MARGE;
        this.minY = -zMax - MARGE;
        double maxX = Projection.sx(1, 0) + MARGE;
        double maxY = Projection.sy(1, 1, -EPAISSEUR) + MARGE;
        this.largeur = maxX - minX;
        this.hauteur = maxY - minY;
        int w = (int) Math.ceil(largeur * ECHELLE_IMAGE);
        int h = (int) Math.ceil(hauteur * ECHELLE_IMAGE);
        jour = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = jour.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(ECHELLE_IMAGE, ECHELLE_IMAGE);
        g.translate(-minX, -minY);
        dessiner(g, monde);
        g.dispose();
        nuit = assombrir(jour);
        pyramideJour[0] = jour;
        pyramideNuit[0] = nuit;
        for (int k = 1; k < 3; k++) {
            pyramideJour[k] = reduire(pyramideJour[k - 1]);
            pyramideNuit[k] = reduire(pyramideNuit[k - 1]);
        }
    }

    private static BufferedImage reduire(BufferedImage src) {
        BufferedImage dst = new BufferedImage(Math.max(1, src.getWidth() / 2), Math.max(1, src.getHeight() / 2),
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, dst.getWidth(), dst.getHeight(), null);
        g.dispose();
        return dst;
    }

    /**
     * Choisit le niveau de la pyramide adapté au zoom courant.
     *
     * @param zoom zoom de la caméra
     * @return indice 0 (plus détaillé) à 2
     */
    public int niveauPour(double zoom) {
        int k = 0;
        while (k < 2 && ECHELLES[k + 1] >= zoom * 0.95) {
            k++;
        }
        return k;
    }

    /** @return image de jour au niveau demandé */
    public BufferedImage jour(int niveau) {
        return pyramideJour[niveau];
    }

    /** @return image de nuit au niveau demandé */
    public BufferedImage nuit(int niveau) {
        return pyramideNuit[niveau];
    }

    /** @return échelle (pixels image par unité de base) du niveau */
    public double echelle(int niveau) {
        return ECHELLES[niveau];
    }

    private static BufferedImage assombrir(BufferedImage src) {
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        RescaleOp op = new RescaleOp(new float[] {0.30f, 0.38f, 0.62f, 1f}, new float[] {4f, 8f, 22f, 0f}, null);
        op.filter(src, dst);
        return dst;
    }

    /** @return image de jour */
    public BufferedImage getJour() {
        return jour;
    }

    /** @return image de nuit */
    public BufferedImage getNuit() {
        return nuit;
    }

    /** @return abscisse de base du coin supérieur gauche de l'image */
    public double getMinX() {
        return minX;
    }

    /** @return ordonnée de base du coin supérieur gauche de l'image */
    public double getMinY() {
        return minY;
    }

    /** @return largeur couverte en coordonnées de base */
    public double getLargeur() {
        return largeur;
    }

    /** @return hauteur couverte en coordonnées de base */
    public double getHauteur() {
        return hauteur;
    }

    private static double lisse(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private void dessiner(Graphics2D g, Monde monde) {
        Terrain t = monde.getTerrain();
        Bruit bruit = new Bruit(Bruit.graineDe(monde.getDomaine().getNom()) + 5);
        // hauteurs échantillonnées finement (bilinéaire)
        double[][] z = new double[M + 1][M + 1];
        for (int i = 0; i <= M; i++) {
            for (int j = 0; j <= M; j++) {
                z[i][j] = t.hauteur(i / (double) M, j / (double) M);
            }
        }
        // léger lissage du relief pour supprimer les facettes de la grille de base
        z = flou(z, 2);
        double[][] zl = flou(z, 3); // version très lisse, utilisée pour calculer les normales (éclairage)
        // couloirs damés autour des pistes
        double[][] damage = new double[M + 1][M + 1];
        for (CourbeVoie c : monde.getCourbes().values()) {
            double rayon = c.estRemontee() ? 0.012 : 0.019;
            for (int k = 0; k < CourbeVoie.ECHANTILLONS; k++) {
                int ci = (int) Math.round(c.u(k) * M);
                int cj = (int) Math.round(c.v(k) * M);
                int r = (int) Math.ceil(rayon * M) + 1;
                for (int i = Math.max(0, ci - r); i <= Math.min(M, ci + r); i++) {
                    for (int j = Math.max(0, cj - r); j <= Math.min(M, cj + r); j++) {
                        double d = Math.hypot(i - ci, j - cj) / (rayon * M);
                        double w = 1 - lisse(0.4, 1.0, d);
                        if (w > damage[i][j]) {
                            damage[i][j] = w;
                        }
                    }
                }
            }
        }
        // ombres portées du relief (lancer de rayon vers le soleil)
        double[] sol = {-0.62, -0.42}; // direction vers le soleil dans le plan (u, v)
        double nrm = Math.hypot(sol[0], sol[1]);
        sol[0] /= nrm;
        sol[1] /= nrm;
        double penteSoleil = 0.95; // montée du rayon par unité monde
        double[][] ombre = new double[M + 1][M + 1];
        for (int i = 0; i <= M; i++) {
            for (int j = 0; j <= M; j++) {
                double u = i / (double) M;
                double v = j / (double) M;
                double zz = z[i][j];
                double minMarge = 40;
                for (int k = 1; k <= 28; k++) {
                    double d = k * 0.011;
                    double uu = u + sol[0] * d;
                    double vv = v + sol[1] * d;
                    if (uu < 0 || vv < 0 || uu > 1 || vv > 1) {
                        break;
                    }
                    double hr = zz + d * Projection.TAILLE * penteSoleil * 0.5 - 1.5;
                    double ht = z[(int) Math.round(uu * M)][(int) Math.round(vv * M)];
                    minMarge = Math.min(minMarge, hr - ht);
                }
                ombre[i][j] = 1 - lisse(-14, 6, minMarge);
            }
        }
        ombre = flou(ombre, 2);
        // sapins / rochers / chalets rangés par diagonale de cellule
        int nd = 2 * M + 2;
        List<List<Decor.Objet>> parDiag = new ArrayList<>();
        for (int d = 0; d < nd; d++) {
            parDiag.add(new ArrayList<>());
        }
        List<Decor.Objet> tous = new ArrayList<>();
        tous.addAll(monde.getArbres());
        tous.addAll(monde.getRochers());
        tous.addAll(monde.getChalets());
        for (Decor.Objet o : tous) {
            int d = Math.min(nd - 1, (int) (o.u * M) + (int) (o.v * M));
            parDiag.get(d).add(o);
        }
        for (List<Decor.Objet> l : parDiag) {
            l.sort(Comparator.comparingDouble(Decor.Objet::profondeur));
        }
        double[] dirOmbre = {-0.8, 0.45};
        // 1. flancs (épaisseur de l'île) côté avant
        flancs(g, z, bruit);
        // 2. cellules, de l'arrière vers l'avant
        double cell = 1.0 / M;
        for (int d = 0; d < nd; d++) {
            for (int i = Math.max(0, d - M + 1); i <= Math.min(M - 1, d); i++) {
                int j = d - i;
                if (j < 0 || j >= M) {
                    continue;
                }
                double u0 = i * cell;
                double v0 = j * cell;
                Color c = couleur(t, bruit, z, zl, damage, ombre, i, j);
                Path2D.Double p = new Path2D.Double();
                p.moveTo(Projection.sx(u0, v0), Projection.sy(u0, v0, z[i][j]));
                p.lineTo(Projection.sx(u0 + cell, v0), Projection.sy(u0 + cell, v0, z[i + 1][j]));
                p.lineTo(Projection.sx(u0 + cell, v0 + cell), Projection.sy(u0 + cell, v0 + cell, z[i + 1][j + 1]));
                p.lineTo(Projection.sx(u0, v0 + cell), Projection.sy(u0, v0 + cell, z[i][j + 1]));
                p.closePath();
                g.setColor(c);
                g.fill(p);
                g.setStroke(new java.awt.BasicStroke(0.55f));
                g.draw(p);
            }
            for (Decor.Objet o : parDiag.get(d)) {
                dessinerObjet(g, o, dirOmbre);
            }
        }
    }

    /** Lissage par moyenne glissante 3×3 répétée. */
    private static double[][] flou(double[][] a, int passes) {
        int n = a.length;
        double[][] cur = a;
        for (int p = 0; p < passes; p++) {
            double[][] nx = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    double s = 0;
                    int c = 0;
                    for (int di = -1; di <= 1; di++) {
                        for (int dj = -1; dj <= 1; dj++) {
                            int ii = i + di;
                            int jj = j + dj;
                            if (ii >= 0 && jj >= 0 && ii < n && jj < n) {
                                s += cur[ii][jj];
                                c++;
                            }
                        }
                    }
                    nx[i][j] = s / c;
                }
            }
            cur = nx;
        }
        return cur;
    }

    private void flancs(Graphics2D g, double[][] z, Bruit bruit) {
        // face avant gauche (v = 1) et avant droite (u = 1) : strates rocheuses
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < M; k++) {
                double u0;
                double v0;
                double u1;
                double v1;
                double z0;
                double z1;
                if (pass == 0) { // v = 1
                    u0 = k / (double) M;
                    u1 = (k + 1) / (double) M;
                    v0 = 1;
                    v1 = 1;
                    z0 = z[k][M];
                    z1 = z[k + 1][M];
                } else { // u = 1
                    v0 = k / (double) M;
                    v1 = (k + 1) / (double) M;
                    u0 = 1;
                    u1 = 1;
                    z0 = z[M][k];
                    z1 = z[M][k + 1];
                }
                double bas = -EPAISSEUR;
                double sx0 = Projection.sx(u0, v0);
                double sx1 = Projection.sx(u1, v1);
                double n = bruit.fbm(k * 0.07, pass * 9.3, 3);
                int nb = 6;
                for (int s = 0; s < nb; s++) {
                    double a0 = z0 + (bas - z0) * s / nb;
                    double a1 = z1 + (bas - z1) * s / nb;
                    double b0 = z0 + (bas - z0) * (s + 1) / nb;
                    double b1 = z1 + (bas - z1) * (s + 1) / nb;
                    double tone = 0.5 + 0.5 * bruit.fbm(k * 0.11 + s * 3.1, s * 1.7 + pass * 4, 2);
                    Color haut = s == 0 ? new Color(232, 240, 248) : null;
                    Color rock = Palette.melange(new Color(118, 104, 98), new Color(78, 74, 82), s / (double) nb);
                    rock = Palette.luminosite(rock, (pass == 0 ? 1.0 : 0.72) * (0.85 + 0.3 * tone * n));
                    Path2D.Double p = new Path2D.Double();
                    p.moveTo(sx0, Projection.sy(u0, v0, a0));
                    p.lineTo(sx1, Projection.sy(u1, v1, a1));
                    p.lineTo(sx1, Projection.sy(u1, v1, b1));
                    p.lineTo(sx0, Projection.sy(u0, v0, b0));
                    p.closePath();
                    g.setColor(haut != null ? Palette.melange(haut, rock, (pass == 0 ? 0.0 : 0.25)) : rock);
                    g.fill(p);
                    g.setStroke(new java.awt.BasicStroke(0.5f));
                    g.draw(p);
                }
            }
        }
    }

    private Color couleur(Terrain t, Bruit bruit, double[][] z, double[][] zl, double[][] damage, double[][] ombre,
                          int i, int j) {
        double cell = 1.0 / M;
        double zc = (z[i][j] + z[i + 1][j] + z[i][j + 1] + z[i + 1][j + 1]) / 4;
        double dzdx = ((zl[i + 1][j] + zl[i + 1][j + 1]) - (zl[i][j] + zl[i][j + 1])) / 2 / (cell * Projection.TAILLE);
        double dzdy = ((zl[i][j + 1] + zl[i + 1][j + 1]) - (zl[i][j] + zl[i + 1][j])) / 2 / (cell * Projection.TAILLE);
        double nx = -dzdx;
        double ny = -dzdy;
        double nz = 1;
        double nn = Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= nn;
        ny /= nn;
        nz /= nn;
        double lx = -0.5;
        double ly = -0.38;
        double lz = 0.78;
        double ln = Math.sqrt(lx * lx + ly * ly + lz * lz);
        double diffu = Math.max(0, (nx * lx + ny * ly + nz * lz) / ln);
        double pente = Math.min(1, Math.hypot(dzdx, dzdy) * 0.9);
        double rel = Math.max(0, Math.min(1, (zc - Terrain.ZBASE) / Terrain.ZPLAGE));
        double u = (i + 0.5) / M;
        double v = (j + 0.5) / M;
        double grain = bruit.fbm(u * 60, v * 60, 2) - 0.5;
        Color neige = new Color(240, 246, 252);
        Color foret = new Color(168, 192, 184);
        Color roche = new Color(132, 140, 156);
        Color base = neige;
        double fz = lisse(0.58, 0.18, rel); // bas = sol de forêt
        base = Palette.melange(base, foret, fz * 0.55 * (0.4 + bruit.fbm(u * 9, v * 9, 3)));
        double ro = lisse(0.6, 1.0, pente);
        base = Palette.melange(base, roche, ro * 0.8);
        double dam = (damage[i][j] + damage[i + 1][j + 1]) / 2;
        base = Palette.melange(base, new Color(250, 252, 255), dam * 0.75);
        double om = (ombre[i][j] + ombre[i + 1][j + 1]) / 2;
        double lum = 0.52 + 0.48 * diffu * (1 - 0.78 * om) + grain * 0.07;
        lum = Math.max(0.3, Math.min(1.08, lum));
        double bleu = (1 - lum) * 0.55 + om * 0.15;
        int r = (int) Math.max(0, Math.min(255, base.getRed() * lum * (1 - bleu * 0.5)));
        int gr = (int) Math.max(0, Math.min(255, base.getGreen() * lum * (1 - bleu * 0.25)));
        int b = (int) Math.max(0, Math.min(255, base.getBlue() * lum * (1 + bleu * 0.12)));
        return new Color(r, gr, b);
    }

    private void dessinerObjet(Graphics2D g, Decor.Objet o, double[] dirOmbre) {
        double x = Projection.sx(o.u, o.v);
        double y = Projection.sy(o.u, o.v, o.z);
        if (o instanceof Decor.Arbre) {
            Sprites.ombre(g, x, y, 28 * o.taille, 4.2 * o.taille, dirOmbre, 0.9, 52);
            Sprites.sapin(g, x, y, o.taille, o.variante, o.z > Terrain.ZBASE + 60 || o.variante == 2);
        } else if (o instanceof Decor.Rocher) {
            Sprites.ombre(g, x, y, 9 * o.taille, 7 * o.taille, dirOmbre, 0.9, 50);
            Sprites.rocher(g, x, y, o.taille, o.variante);
        } else if (o instanceof Decor.Chalet) {
            Decor.Chalet c = (Decor.Chalet) o;
            Sprites.ombre(g, x, y, 14 * o.taille, 10 * o.taille, dirOmbre, 0.9, 58);
            Sprites.chalet(g, x, y, o.taille * 1.25, o.variante, c.orientation, false);
        }
    }
}
