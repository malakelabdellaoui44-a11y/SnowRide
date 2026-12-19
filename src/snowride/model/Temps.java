package snowride.model;

/** Utilitaire de formatage des durées. */
public final class Temps {
    private Temps() {
    }

    /**
     * Formate une durée en secondes sous la forme "x min yy s".
     *
     * @param secondes durée en secondes
     * @return texte lisible
     */
    public static String format(double secondes) {
        long s = Math.round(secondes);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        if (h > 0) {
            return h + " h " + String.format("%02d", m) + " min " + String.format("%02d", r) + " s";
        }
        return m + " min " + String.format("%02d", r) + " s";
    }
}
