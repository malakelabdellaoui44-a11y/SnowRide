package snowride.gui.moteur;

/**
 * Bruit de valeur déterministe (même graine = même relief), utilisé pour le relief,
 * le tracé sinueux des pistes et le placement naturel des sapins.
 */
public final class Bruit {
    private final long graine;

    /** @param graine graine du générateur */
    public Bruit(long graine) {
        this.graine = graine;
    }

    private double hash(int x, int y) {
        long h = graine * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL + y * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h & 0xFFFFFFL) / (double) 0x1000000L;
    }

    /**
     * @param x abscisse
     * @param y ordonnée
     * @return valeur lissée dans [0, 1]
     */
    public double valeur(double x, double y) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        double fx = x - xi;
        double fy = y - yi;
        double sx = fx * fx * (3 - 2 * fx);
        double sy = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi);
        double b = hash(xi + 1, yi);
        double c = hash(xi, yi + 1);
        double d = hash(xi + 1, yi + 1);
        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy;
    }

    /**
     * Bruit fractal (somme d'octaves).
     *
     * @param x        abscisse
     * @param y        ordonnée
     * @param octaves  nombre d'octaves
     * @return valeur dans [0, 1]
     */
    public double fbm(double x, double y, int octaves) {
        double somme = 0;
        double amp = 0.5;
        double total = 0;
        double f = 1;
        for (int i = 0; i < octaves; i++) {
            somme += amp * valeur(x * f, y * f);
            total += amp;
            amp *= 0.5;
            f *= 2.03;
        }
        return somme / total;
    }

    /**
     * Graine stable calculée à partir d'un texte.
     *
     * @param s texte
     * @return graine
     */
    public static long graineDe(String s) {
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) {
            h = 31 * h + s.charAt(i);
        }
        return h;
    }
}
