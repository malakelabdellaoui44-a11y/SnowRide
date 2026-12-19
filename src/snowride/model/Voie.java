package snowride.model;

/**
 * Voie de circulation du domaine (arc orienté du graphe) : piste ou remontée.
 * Plusieurs voies peuvent relier les deux mêmes points (multigraphe).
 */
public abstract class Voie {
    private final String id;
    private final String nom;
    private final Point depart;
    private final Point arrivee;
    private final int dureeSecondes;
    private Etat etat;

    /**
     * @param id            identifiant unique
     * @param nom           nom affiché
     * @param depart        point de départ
     * @param arrivee       point d'arrivée
     * @param dureeSecondes durée de parcours en secondes
     * @param etat          état initial
     */
    protected Voie(String id, String nom, Point depart, Point arrivee, int dureeSecondes, Etat etat) {
        this.id = id;
        this.nom = nom;
        this.depart = depart;
        this.arrivee = arrivee;
        this.dureeSecondes = dureeSecondes;
        this.etat = etat;
    }

    /** @return true s'il s'agit d'une piste, false pour une remontée */
    public abstract boolean estPiste();

    /** @return durée totale en secondes (attente comprise pour une remontée) */
    public abstract int getDureeTotale();

    /** @return longueur skiée en mètres (0 pour une remontée) */
    public abstract int getLongueurSkiee();

    /** @return l'identifiant */
    public String getId() {
        return id;
    }

    /** @return le nom */
    public String getNom() {
        return nom;
    }

    /** @return le point de départ */
    public Point getDepart() {
        return depart;
    }

    /** @return le point d'arrivée */
    public Point getArrivee() {
        return arrivee;
    }

    /** @return la durée de parcours (hors attente) en secondes */
    public int getDureeSecondes() {
        return dureeSecondes;
    }

    /** @return l'état courant */
    public Etat getEtat() {
        return etat;
    }

    /** @param etat nouvel état */
    public void setEtat(Etat etat) {
        this.etat = etat;
    }

    /** @return true si la voie est ouverte */
    public boolean estOuverte() {
        return etat == Etat.OUVERT;
    }

    @Override
    public String toString() {
        return nom + " [" + id + "]";
    }
}
