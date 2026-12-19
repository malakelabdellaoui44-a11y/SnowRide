package snowride.gui.moteur;

/**
 * Environnement dynamique : heure de la journée (cycle jour/nuit) et météo. Pure logique,
 * sans Swing : le rendu lit ces valeurs pour teinter la scène, orienter les ombres et
 * régler les particules de neige.
 */
public final class Environnement {
    /** Conditions météo. */
    public enum Meteo {
        CLAIR("Ciel dégagé", 0, 0),
        NEIGE_LEGERE("Neige légère", 90, 0.15),
        FORTE_NEIGE("Chute de neige", 320, 0.45),
        BLIZZARD("Tempête", 650, 0.7);

        private final String libelle;
        private final int particules;
        private final double voile;

        Meteo(String libelle, int particules, double voile) {
            this.libelle = libelle;
            this.particules = particules;
            this.voile = voile;
        }

        /** @return libellé affiché */
        public String getLibelle() {
            return libelle;
        }

        /** @return nombre de flocons simultanés */
        public int getParticules() {
            return particules;
        }

        /** @return opacité du voile de brume (0..1) */
        public double getVoile() {
            return voile;
        }
    }

    private double heure = 10.5;
    private boolean cycleAuto = false;
    private double vitesseCycle = 0.6; // heures simulées par seconde réelle
    private Meteo meteo = Meteo.NEIGE_LEGERE;

    /** @return heure (0..24) */
    public double getHeure() {
        return heure;
    }

    /** Fixe l'heure. */
    public void setHeure(double h) {
        this.heure = ((h % 24) + 24) % 24;
    }

    /** @return true si le cycle jour/nuit tourne tout seul */
    public boolean isCycleAuto() {
        return cycleAuto;
    }

    /** Active ou non le cycle automatique. */
    public void setCycleAuto(boolean b) {
        this.cycleAuto = b;
    }

    /** Règle la vitesse du cycle (heures simulées par seconde réelle). */
    public void setVitesseCycle(double v) {
        this.vitesseCycle = v;
    }

    /** @return météo courante */
    public Meteo getMeteo() {
        return meteo;
    }

    /** Change la météo. */
    public void setMeteo(Meteo m) {
        this.meteo = m;
    }

    /** Fait passer le temps. */
    public void avancer(double dt) {
        if (cycleAuto) {
            setHeure(heure + dt * vitesseCycle);
        }
    }

    /**
     * Quantité de lumière du jour : 1 en plein jour, ~0,18 en pleine nuit, transitions douces
     * au lever (6 h-8 h) et au coucher (17 h-20 h).
     */
    public double luminosite() {
        double h = heure;
        double jour;
        if (h < 5.5) {
            jour = 0;
        } else if (h < 8) {
            jour = (h - 5.5) / 2.5;
        } else if (h < 17) {
            jour = 1;
        } else if (h < 20) {
            jour = 1 - (h - 17) / 3.0;
        } else {
            jour = 0;
        }
        jour = jour * jour * (3 - 2 * jour);
        return 0.18 + 0.82 * jour;
    }

    /** @return true quand il fait nuit (allumage des lumières) */
    public boolean nuit() {
        return luminosite() < 0.55;
    }

    /** @return 0 à 1 : intensité de la lumière dorée du lever / coucher */
    public double crepuscule() {
        double h = heure;
        double a = Math.max(0, 1 - Math.abs(h - 7) / 1.6);
        double b = Math.max(0, 1 - Math.abs(h - 18.3) / 1.8);
        return Math.max(a, b);
    }

    /**
     * Direction des ombres au sol, en coordonnées de base (vecteur unitaire). Le soleil se
     * déplace de l'est à l'ouest : les ombres tournent et s'allongent au lever/coucher.
     */
    public double[] directionOmbre() {
        double t = Math.max(0, Math.min(1, (heure - 6) / 13.0));
        double angle = Math.PI * (0.85 - 0.7 * t); // de gauche à droite
        return new double[] {Math.cos(angle) * -1, Math.abs(Math.sin(angle)) * 0.5 + 0.15};
    }

    /** @return longueur relative des ombres (courtes à midi, longues le soir) */
    public double longueurOmbre() {
        double t = Math.abs(heure - 12.5) / 6.5;
        return 0.45 + 0.9 * Math.min(1, t);
    }

    /** @return couleur ARGB du ciel au zénith */
    public int cielHaut() {
        return melange(0x0B1530, 0x2F7DC4, luminosite(), 0xE0733C, crepuscule());
    }

    /** @return couleur ARGB du ciel à l'horizon */
    public int cielBas() {
        return melange(0x1B2A4F, 0xBFE3F7, luminosite(), 0xFFB36B, crepuscule());
    }

    private static int melange(int nuit, int jour, double lum, int cre, double c) {
        double t = (lum - 0.18) / 0.82;
        int r = mix((nuit >> 16) & 255, (jour >> 16) & 255, t);
        int g = mix((nuit >> 8) & 255, (jour >> 8) & 255, t);
        int b = mix(nuit & 255, jour & 255, t);
        r = mix(r, (cre >> 16) & 255, c * 0.65);
        g = mix(g, (cre >> 8) & 255, c * 0.65);
        b = mix(b, cre & 255, c * 0.65);
        return (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * Math.max(0, Math.min(1, t)));
    }

    /** @return libellé de l'heure, ex. « 10:30 » */
    public String libelleHeure() {
        int h = (int) heure;
        int m = (int) ((heure - h) * 60);
        return String.format("%02d:%02d", h, m);
    }
}
