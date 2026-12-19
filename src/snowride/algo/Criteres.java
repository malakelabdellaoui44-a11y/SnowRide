package snowride.algo;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

import snowride.model.Niveau;
import snowride.model.Piste;
import snowride.model.Remontee;
import snowride.model.TypeRemontee;
import snowride.model.Voie;

/**
 * Préférences d'un usager pour une recherche d'itinéraire ou de parcours.
 * <ul>
 *   <li>Des <b>contraintes</b> filtrent les voies utilisables (voie ouverte, niveau
 *       maximal des pistes, types de remontées exclus).</li>
 *   <li>Des <b>poids</b> définissent le coût d'une voie (combinaison linéaire de la durée,
 *       de la distance skiée et d'une pénalité par remontée). Les poids étant positifs
 *       ou nuls, les coûts restent positifs et Dijkstra reste applicable.</li>
 * </ul>
 */
public class Criteres implements Predicate<Voie> {
    private Niveau niveauMax = Niveau.NOIRE;
    private final Set<TypeRemontee> remonteesExclues = EnumSet.noneOf(TypeRemontee.class);
    private double poidsDuree = 1.0;
    private double poidsDistance = 0.0;
    private double penaliteRemontee = 0.0;

    /** @return des critères par défaut : tout est permis, coût = durée en secondes */
    public static Criteres parDefaut() {
        return new Criteres();
    }

    /**
     * @param n niveau maximal accepté pour les pistes
     * @return this
     */
    public Criteres niveauMax(Niveau n) {
        this.niveauMax = n;
        return this;
    }

    /**
     * @param t type de remontée à exclure
     * @return this
     */
    public Criteres exclure(TypeRemontee t) {
        remonteesExclues.add(t);
        return this;
    }

    /**
     * Fixe les poids du coût.
     *
     * @param duree      poids de la durée (par seconde)
     * @param distance   poids de la distance skiée (par 100 m)
     * @param penalite   pénalité fixe par remontée empruntée
     * @return this
     * @throws IllegalArgumentException si un poids est négatif
     */
    public Criteres poids(double duree, double distance, double penalite) {
        if (duree < 0 || distance < 0 || penalite < 0) {
            throw new IllegalArgumentException("Les poids doivent être positifs ou nuls");
        }
        this.poidsDuree = duree;
        this.poidsDistance = distance;
        this.penaliteRemontee = penalite;
        return this;
    }

    /** @return le niveau maximal accepté */
    public Niveau getNiveauMax() {
        return niveauMax;
    }

    /**
     * Indique si une voie est utilisable avec ces critères.
     *
     * @param v voie testée
     * @return true si la voie est ouverte et respecte les contraintes
     */
    @Override
    public boolean test(Voie v) {
        if (!v.estOuverte()) {
            return false;
        }
        if (v instanceof Piste) {
            return ((Piste) v).getNiveau().getRang() <= niveauMax.getRang();
        }
        return !remonteesExclues.contains(((Remontee) v).getType());
    }

    /**
     * Coût d'une voie selon les poids choisis.
     *
     * @param v voie
     * @return coût positif ou nul
     */
    public double cout(Voie v) {
        double c = poidsDuree * v.getDureeTotale() + poidsDistance * v.getLongueurSkiee() / 100.0;
        if (!v.estPiste()) {
            c += penaliteRemontee;
        }
        return c;
    }

    @Override
    public String toString() {
        return "niveau max " + niveauMax + ", remontées exclues " + remonteesExclues
                + ", poids (durée=" + poidsDuree + ", distance/100m=" + poidsDistance
                + ", pénalité remontée=" + penaliteRemontee + ")";
    }
}
