package snowride.model;

/** Remontée mécanique : arc montant (l'altitude d'arrivée est supérieure à celle du départ). */
public class Remontee extends Voie {
    private final TypeRemontee type;
    private final int attenteSecondes;

    /**
     * @param id        identifiant
     * @param nom       nom
     * @param depart    point de départ
     * @param arrivee   point d'arrivée
     * @param type      type de remontée
     * @param duree     durée de montée en secondes
     * @param attente   temps d'attente moyen à l'embarquement en secondes
     * @param etat      état initial
     */
    public Remontee(String id, String nom, Point depart, Point arrivee, TypeRemontee type,
                    int duree, int attente, Etat etat) {
        super(id, nom, depart, arrivee, duree, etat);
        this.type = type;
        this.attenteSecondes = attente;
    }

    /** @return le type de remontée */
    public TypeRemontee getType() {
        return type;
    }

    /** @return l'attente moyenne en secondes */
    public int getAttenteSecondes() {
        return attenteSecondes;
    }

    @Override
    public boolean estPiste() {
        return false;
    }

    @Override
    public int getDureeTotale() {
        return getDureeSecondes() + attenteSecondes;
    }

    @Override
    public int getLongueurSkiee() {
        return 0;
    }
}
