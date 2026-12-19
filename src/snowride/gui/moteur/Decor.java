package snowride.gui.moteur;

/**
 * Éléments de décor posés sur le relief (arbres, rochers, chalets). Simples structures de
 * données : le dessin est fait par {@code snowride.gui.rendu.Sprites}.
 */
public final class Decor {
    private Decor() {
    }

    /** Élément posé sur le terrain en (u, v, z). */
    public static class Objet {
        /** Abscisse monde. */
        public final double u;
        /** Ordonnée monde. */
        public final double v;
        /** Hauteur du sol. */
        public final double z;
        /** Facteur de taille. */
        public final double taille;
        /** Variante (forme / couleur). */
        public final int variante;

        Objet(double u, double v, double z, double taille, int variante) {
            this.u = u;
            this.v = v;
            this.z = z;
            this.taille = taille;
            this.variante = variante;
        }

        /** @return profondeur pour le tri d'affichage */
        public double profondeur() {
            return Projection.profondeur(u, v);
        }
    }

    /** Sapin. */
    public static final class Arbre extends Objet {
        Arbre(double u, double v, double z, double taille, int variante) {
            super(u, v, z, taille, variante);
        }
    }

    /** Rocher. */
    public static final class Rocher extends Objet {
        Rocher(double u, double v, double z, double taille, int variante) {
            super(u, v, z, taille, variante);
        }
    }

    /** Chalet. */
    public static final class Chalet extends Objet {
        /** Orientation : 0 ou 1 (faîtage dans un sens ou l'autre). */
        public final int orientation;

        Chalet(double u, double v, double z, double taille, int variante, int orientation) {
            super(u, v, z, taille, variante);
            this.orientation = orientation;
        }
    }
}
