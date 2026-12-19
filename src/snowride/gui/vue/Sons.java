package snowride.gui.vue;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Effets sonores courts, <b>synthétisés par le programme</b> (aucun fichier audio externe,
 * donc aucun droit à vérifier). Désactivables ; si aucune sortie audio n'existe, tout est ignoré.
 */
public final class Sons {
    /** Types d'effets. */
    public enum Effet { CLIC, SURVOL, CALCUL, ALERTE, ARRIVEE, FERMETURE, OUVERTURE }

    private static final float FE = 22050f;
    private final Map<Effet, Clip> clips = new EnumMap<>(Effet.class);
    private boolean actif = true;
    private boolean indisponible;

    /** @return true si les sons sont activés */
    public boolean isActif() {
        return actif;
    }

    /** Active ou coupe les sons. */
    public void setActif(boolean a) {
        this.actif = a;
    }

    /** Joue un effet (sans bloquer). */
    public void jouer(Effet e) {
        if (!actif || indisponible) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                Clip c;
                synchronized (clips) {
                    c = clips.get(e);
                    if (c == null) {
                        c = creer(e);
                        clips.put(e, c);
                    }
                }
                synchronized (c) {
                    c.stop();
                    c.setFramePosition(0);
                    c.start();
                }
            } catch (LineUnavailableException | IllegalArgumentException | SecurityException | IllegalStateException ex) {
                indisponible = true;
            }
        }, "son");
        t.setDaemon(true);
        t.start();
    }

    private Clip creer(Effet e) throws LineUnavailableException {
        double[][] notes;
        switch (e) {
            case CLIC:
                notes = new double[][] {{880, 0.05, 0.25}};
                break;
            case SURVOL:
                notes = new double[][] {{1320, 0.03, 0.08}};
                break;
            case CALCUL:
                notes = new double[][] {{523, 0.07, 0.25}, {659, 0.07, 0.25}, {784, 0.12, 0.25}};
                break;
            case ALERTE:
                notes = new double[][] {{440, 0.14, 0.35}, {330, 0.2, 0.35}};
                break;
            case ARRIVEE:
                notes = new double[][] {{659, 0.1, 0.3}, {784, 0.1, 0.3}, {1047, 0.25, 0.3}};
                break;
            case FERMETURE:
                notes = new double[][] {{392, 0.1, 0.3}, {294, 0.18, 0.3}};
                break;
            default:
                notes = new double[][] {{392, 0.08, 0.28}, {523, 0.14, 0.28}};
        }
        int total = 0;
        for (double[] n : notes) {
            total += (int) (n[1] * FE);
        }
        byte[] data = new byte[total * 2];
        int pos = 0;
        for (double[] n : notes) {
            int len = (int) (n[1] * FE);
            for (int i = 0; i < len; i++) {
                double env = Math.min(1, i / (FE * 0.006)) * Math.pow(1 - i / (double) len, 1.4);
                double v = Math.sin(2 * Math.PI * n[0] * i / FE) * n[2] * env;
                short s = (short) (v * 32000);
                data[pos++] = (byte) (s & 0xFF);
                data[pos++] = (byte) ((s >> 8) & 0xFF);
            }
        }
        Clip clip = AudioSystem.getClip();
        clip.open(new AudioFormat(FE, 16, 1, true, false), data, 0, data.length);
        return clip;
    }
}
