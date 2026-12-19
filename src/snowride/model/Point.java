package snowride.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Point remarquable du domaine skiable (sommet du graphe) : départ/arrivée de
 * pistes et de remontées, carrefour, restaurant, etc.
 */
public class Point {
    private final String id;
    private final String nom;
    private final int altitude;
    private final Set<String> services;

    /**
     * @param id       identifiant unique
     * @param nom      nom affiché
     * @param altitude altitude en mètres
     * @param services services présents (SANITAIRES, SALLE_HORS_SAC, RESTAURANT, SECOURS...)
     */
    public Point(String id, String nom, int altitude, Set<String> services) {
        this.id = id;
        this.nom = nom;
        this.altitude = altitude;
        this.services = new LinkedHashSet<>(services);
    }

    /** @return l'identifiant */
    public String getId() {
        return id;
    }

    /** @return le nom affiché */
    public String getNom() {
        return nom;
    }

    /** @return l'altitude en mètres */
    public int getAltitude() {
        return altitude;
    }

    /** @return les services disponibles (lecture seule) */
    public Set<String> getServices() {
        return Collections.unmodifiableSet(services);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Point && ((Point) o).id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return nom;
    }
}
