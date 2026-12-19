package snowride.gui.moteur;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import snowride.algo.Itineraire;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Voie;

/**
 * Déplacement d'un skieur le long d'un itinéraire, avec gestion des incidents en direct.
 * Cette classe est de la <b>logique pure</b> (pas de Swing) : elle sait où est le skieur
 * (segment courant + progression) et quoi faire quand une voie se ferme.
 *
 * <p>Règles de cohérence lors d'un incident (voir {@link #incident}) :
 * <ul>
 *   <li>une <b>piste fermée sous le skieur</b> : il termine la descente (il est déjà engagé),
 *       puis un nouvel itinéraire est calculé depuis l'arrivée de cette piste ;</li>
 *   <li>une <b>remontée en panne</b> alors que le skieur est dessus ou dans la file : il est
 *       évacué vers la gare de départ, et le nouvel itinéraire part de là ;</li>
 *   <li>une voie fermée <b>plus loin</b> sur le trajet : le skieur finit son segment actuel, puis
 *       le trajet est recalculé depuis le prochain point ;</li>
 *   <li>si aucun itinéraire n'existe : le skieur s'arrête au point atteint (état BLOQUÉ).</li>
 * </ul>
 */
public final class Voyage {
    /** État du voyage. */
    public enum Etat { EN_COURS, PAUSE, TERMINE, BLOQUE }

    /** Rapport d'un incident. */
    public static final class RapportIncident {
        /** Texte à afficher. */
        public final String message;
        /** true si le trajet a été modifié. */
        public final boolean modifie;
        /** true si plus aucun trajet n'est possible. */
        public final boolean impossible;
        /** true si le skieur a été évacué (téléporté vers la gare de départ). */
        public final boolean evacue;

        RapportIncident(String message, boolean modifie, boolean impossible, boolean evacue) {
            this.message = message;
            this.modifie = modifie;
            this.impossible = impossible;
            this.evacue = evacue;
        }
    }

    private final Point destination;
    private final List<Voie> segments = new ArrayList<>();
    private int index;
    private double temps; // secondes simulées écoulées dans le segment courant
    private Etat etat = Etat.EN_COURS;
    private Point pointLogique;
    private double vitesse = 60;
    private boolean enPause;
    private int nbReroutages;
    private double tempsTotal;

    /**
     * @param it          itinéraire initial
     * @param destination destination visée
     */
    public Voyage(Itineraire it, Point destination) {
        this.destination = destination;
        this.pointLogique = it.getDepart();
        segments.addAll(it.getVoies());
        if (segments.isEmpty()) {
            etat = Etat.TERMINE;
        }
    }

    /** @return durée de la phase d'attente (file) du segment courant, en secondes simulées */
    public double attente() {
        Voie v = segmentCourant();
        return v instanceof Remontee ? ((Remontee) v).getAttenteSecondes() : 0;
    }

    /** @return durée de la phase de déplacement du segment courant */
    public double duree() {
        Voie v = segmentCourant();
        return v == null ? 0 : v.getDureeSecondes();
    }

    /** @return segment en cours (null si terminé) */
    public Voie segmentCourant() {
        return index < segments.size() ? segments.get(index) : null;
    }

    /** @return fraction (0..1) du déplacement effectué sur le segment courant (0 pendant la file) */
    public double fraction() {
        double d = duree();
        if (d <= 0) {
            return 1;
        }
        return Math.max(0, Math.min(1, (temps - attente()) / d));
    }

    /** @return true si le skieur attend dans la file d'une remontée */
    public boolean enFile() {
        return segmentCourant() instanceof Remontee && temps < attente();
    }

    /** @return true si le skieur est sur une remontée (hors file) */
    public boolean surRemontee() {
        return segmentCourant() instanceof Remontee && !enFile();
    }

    /** @return true si le skieur descend une piste */
    public boolean surPiste() {
        return segmentCourant() instanceof Piste;
    }

    /** @return nombre d'incidents ayant modifié le trajet */
    public int getNbReroutages() {
        return nbReroutages;
    }

    /** @return segments restants (segment courant inclus) */
    public List<Voie> restants() {
        return new ArrayList<>(segments.subList(Math.min(index, segments.size()), segments.size()));
    }

    /** @return tous les segments du trajet actuel (y compris ceux déjà parcourus) */
    public List<Voie> getSegments() {
        return segments;
    }

    /** @return indice du segment courant */
    public int getIndex() {
        return index;
    }

    /** @return dernier point franchi */
    public Point getPointLogique() {
        return pointLogique;
    }

    /** @return destination */
    public Point getDestination() {
        return destination;
    }

    /** @return état courant */
    public Etat getEtat() {
        return enPause && etat == Etat.EN_COURS ? Etat.PAUSE : etat;
    }

    /** Met en pause ou reprend. */
    public void setPause(boolean p) {
        this.enPause = p;
    }

    /** @return true si en pause */
    public boolean isPause() {
        return enPause;
    }

    /** @return secondes simulées par seconde réelle */
    public double getVitesse() {
        return vitesse;
    }

    /** Règle la vitesse de simulation. */
    public void setVitesse(double v) {
        this.vitesse = Math.max(5, Math.min(900, v));
    }

    /** @return temps de trajet simulé écoulé */
    public double getTempsTotal() {
        return tempsTotal;
    }

    /** Recommence depuis le point de départ du trajet actuel. */
    public void recommencer(Itineraire it) {
        segments.clear();
        segments.addAll(it.getVoies());
        index = 0;
        temps = 0;
        tempsTotal = 0;
        nbReroutages = 0;
        pointLogique = it.getDepart();
        etat = segments.isEmpty() ? Etat.TERMINE : Etat.EN_COURS;
        enPause = false;
    }

    /** Fait avancer le skieur de dt secondes réelles. */
    public void avancer(double dt) {
        if (enPause || etat != Etat.EN_COURS) {
            return;
        }
        double restant = dt * vitesse;
        while (restant > 0 && etat == Etat.EN_COURS) {
            Voie v = segmentCourant();
            if (v == null) {
                etat = Etat.TERMINE;
                break;
            }
            double total = attente() + duree();
            double reste = total - temps;
            if (restant < reste) {
                temps += restant;
                tempsTotal += restant;
                restant = 0;
            } else {
                temps = 0;
                tempsTotal += reste;
                restant -= reste;
                pointLogique = v.getArrivee();
                index++;
                if (index >= segments.size()) {
                    etat = destinationPerdue ? Etat.BLOQUE : Etat.TERMINE;
                }
            }
        }
    }

    /**
     * Réagit à la fermeture d'une voie (incident en temps réel).
     *
     * @param fermee    voie qui vient de se fermer (déjà marquée FERME dans le domaine)
     * @param replanifier calcule un nouvel itinéraire depuis un point vers la destination (null si impossible)
     * @return rapport décrivant ce qui s'est passé
     */
    public RapportIncident incident(Voie fermee, Function<Point, Itineraire> replanifier) {
        if (etat == Etat.TERMINE) {
            return new RapportIncident("Le skieur est déjà arrivé : aucun impact.", false, false, false);
        }
        List<Voie> restants = restants();
        if (!restants.contains(fermee)) {
            return new RapportIncident("La voie " + fermee.getNom() + " n'est pas sur le trajet : le trajet est conservé.",
                    false, false, false);
        }
        Voie courant = segmentCourant();
        boolean evacue = false;
        List<Voie> garde = new ArrayList<>();
        Point reprise;
        if (courant != null && courant.equals(fermee) && courant instanceof Remontee) {
            // remontée en panne : évacuation vers la gare de départ
            reprise = courant.getDepart();
            evacue = true;
            temps = 0;
            pointLogique = reprise;
        } else if (courant != null && courant.equals(fermee)) {
            // piste fermée sous le skieur : il termine la descente
            garde.add(courant);
            reprise = courant.getArrivee();
        } else if (courant != null) {
            // le segment courant n'est pas touché : on le termine, puis on recalcule
            garde.add(courant);
            reprise = courant.getArrivee();
        } else {
            reprise = pointLogique;
        }
        Itineraire nouveau = replanifier.apply(reprise);
        if (nouveau == null && !reprise.equals(destination)) {
            // aucun chemin : on garde seulement ce qui est déjà engagé
            List<Voie> nouveauxSegments = new ArrayList<>(segments.subList(0, Math.min(index, segments.size())));
            nouveauxSegments.addAll(garde);
            segments.clear();
            segments.addAll(nouveauxSegments);
            if (garde.isEmpty()) {
                etat = Etat.BLOQUE;
            } else {
                destinationPerdue = true;
            }
            nbReroutages++;
            return new RapportIncident("Aucun itinéraire de remplacement depuis " + reprise.getNom()
                    + " : " + destination.getNom() + " n'est plus atteignable.", true, true, evacue);
        }
        int debut = Math.min(index, segments.size());
        List<Voie> base = new ArrayList<>(segments.subList(0, debut));
        base.addAll(garde);
        if (nouveau != null) {
            base.addAll(nouveau.getVoies());
        }
        segments.clear();
        segments.addAll(base);
        if (etat == Etat.TERMINE && index < segments.size()) {
            etat = Etat.EN_COURS;
        }
        nbReroutages++;
        String msg = (evacue ? "Panne de remontée : le skieur est évacué vers " + reprise.getNom() + ". " : "")
                + "Nouvel itinéraire depuis " + reprise.getNom() + " (" + (nouveau == null ? 0 : nouveau.getVoies().size())
                + " voie(s)).";
        return new RapportIncident(msg, true, false, evacue);
    }

    private boolean destinationPerdue;

    /** @return true si la destination n'est plus joignable après un incident */
    public boolean isDestinationPerdue() {
        return destinationPerdue || etat == Etat.BLOQUE;
    }
}
