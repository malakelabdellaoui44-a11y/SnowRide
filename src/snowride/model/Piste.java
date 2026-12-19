package snowride.model;

/** Piste de ski : arc descendant (l'altitude d'arrivée est inférieure à celle du départ). */
public class Piste extends Voie {
    private final Niveau niveau;
    private final int longueurM;

    /**
     * @param id        identifiant
     * @param nom       nom
     * @param depart    point de départ
     * @param arrivee   point d'arrivée
     * @param niveau    niveau de difficulté
     * @param longueurM longueur en mètres
     * @param duree     durée de descente en secondes
     * @param etat      état initial
     */
    public Piste(String id, String nom, Point depart, Point arrivee, Niveau niveau,
                 int longueurM, int duree, Etat etat) {
        super(id, nom, depart, arrivee, duree, etat);
        this.niveau = niveau;
        this.longueurM = longueurM;
    }

    /** @return le niveau de difficulté */
    public Niveau getNiveau() {
        return niveau;
    }

    /** @return la longueur en mètres */
    public int getLongueurM() {
        return longueurM;
    }

    @Override
    public boolean estPiste() {
        return true;
    }

    @Override
    public int getDureeTotale() {
        return getDureeSecondes();
    }

    @Override
    public int getLongueurSkiee() {
        return longueurM;
    }
}
