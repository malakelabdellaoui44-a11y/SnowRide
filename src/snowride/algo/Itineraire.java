package snowride.algo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Temps;
import snowride.model.Voie;

/** Suite ordonnée de voies reliant un point de départ à un point d'arrivée. */
public class Itineraire {
    private final Point depart;
    private final List<Voie> voies;
    private final double cout;

    /**
     * @param depart point de départ
     * @param voies  voies parcourues dans l'ordre
     * @param cout   coût selon les critères utilisés
     */
    public Itineraire(Point depart, List<Voie> voies, double cout) {
        this.depart = depart;
        this.voies = new ArrayList<>(voies);
        this.cout = cout;
    }

    /** @return le point de départ */
    public Point getDepart() {
        return depart;
    }

    /** @return le point d'arrivée */
    public Point getArrivee() {
        return voies.isEmpty() ? depart : voies.get(voies.size() - 1).getArrivee();
    }

    /** @return les voies parcourues */
    public List<Voie> getVoies() {
        return Collections.unmodifiableList(voies);
    }

    /** @return le coût selon les critères */
    public double getCout() {
        return cout;
    }

    /** @return la durée totale en secondes (attentes comprises) */
    public int getDureeTotale() {
        int s = 0;
        for (Voie v : voies) {
            s += v.getDureeTotale();
        }
        return s;
    }

    /** @return la distance skiée en mètres */
    public int getDistanceSkiee() {
        int s = 0;
        for (Voie v : voies) {
            s += v.getLongueurSkiee();
        }
        return s;
    }

    /** @return le nombre de pistes descendues */
    public int getNbDescentes() {
        int n = 0;
        for (Voie v : voies) {
            if (v.estPiste()) {
                n++;
            }
        }
        return n;
    }

    /** @return le nombre de remontées empruntées */
    public int getNbRemontees() {
        return voies.size() - getNbDescentes();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Départ : ").append(depart).append('\n');
        int i = 1;
        for (Voie v : voies) {
            sb.append(String.format("  %2d. ", i++));
            if (v instanceof Piste) {
                Piste p = (Piste) v;
                sb.append("piste ").append(p.getNom()).append(" (").append(p.getNiveau().name().toLowerCase())
                        .append(", ").append(p.getLongueurM()).append(" m)");
            } else {
                Remontee r = (Remontee) v;
                sb.append("remontée ").append(r.getNom()).append(" (").append(r.getType().name().toLowerCase())
                        .append(", attente ").append(Temps.format(r.getAttenteSecondes())).append(")");
            }
            sb.append(" -> ").append(v.getArrivee()).append("  [").append(Temps.format(v.getDureeTotale())).append("]\n");
        }
        sb.append("Arrivée : ").append(getArrivee()).append('\n');
        sb.append("Durée totale : ").append(Temps.format(getDureeTotale()))
                .append(" | distance skiée : ").append(getDistanceSkiee()).append(" m")
                .append(" | ").append(getNbDescentes()).append(" descente(s), ")
                .append(getNbRemontees()).append(" remontée(s)");
        return sb.toString();
    }
}
