package snowride.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Domaine skiable : multigraphe orienté dont les sommets sont des {@link Point}
 * et les arcs des {@link Voie} (pistes et remontées).
 * <p>
 * Représentation mémoire : listes d'adjacence (voies sortantes de chaque point),
 * en O(n + m). Une matrice d'adjacence aurait coûté O(n²) et ne permet pas de
 * représenter plusieurs voies parallèles portant des attributs différents.
 */
public class Domaine {
    private final String nom;
    private final Map<String, Point> points = new LinkedHashMap<>();
    private final Map<String, Voie> voies = new LinkedHashMap<>();
    private final Map<Point, List<Voie>> sortantes = new HashMap<>();

    /** @param nom nom du domaine skiable */
    public Domaine(String nom) {
        this.nom = nom;
    }

    /** @return le nom du domaine */
    public String getNom() {
        return nom;
    }

    /**
     * Ajoute un point au domaine.
     *
     * @param p point à ajouter
     * @throws DonneesInvalidesException si l'identifiant existe déjà
     */
    public void ajouterPoint(Point p) throws DonneesInvalidesException {
        if (points.containsKey(p.getId())) {
            throw new DonneesInvalidesException("Identifiant de point en double : " + p.getId());
        }
        points.put(p.getId(), p);
        sortantes.put(p, new ArrayList<>());
    }

    /**
     * Ajoute une voie au domaine après vérification de sa cohérence.
     *
     * @param v voie à ajouter
     * @throws DonneesInvalidesException identifiant en double, point inconnu, boucle,
     *                                   durée non positive, piste non descendante ou
     *                                   remontée non montante
     */
    public void ajouterVoie(Voie v) throws DonneesInvalidesException {
        if (voies.containsKey(v.getId())) {
            throw new DonneesInvalidesException("Identifiant de voie en double : " + v.getId());
        }
        if (points.get(v.getDepart().getId()) != v.getDepart()
                || points.get(v.getArrivee().getId()) != v.getArrivee()) {
            throw new DonneesInvalidesException("Voie " + v.getId() + " : point inconnu dans ce domaine");
        }
        if (v.getDepart().equals(v.getArrivee())) {
            throw new DonneesInvalidesException("Voie " + v.getId() + " : départ et arrivée identiques");
        }
        if (v.getDureeSecondes() <= 0) {
            throw new DonneesInvalidesException("Voie " + v.getId() + " : durée non strictement positive");
        }
        int ecart = v.getArrivee().getAltitude() - v.getDepart().getAltitude();
        if (v.estPiste() && ecart >= 0) {
            throw new DonneesInvalidesException("Piste " + v.getId() + " : l'arrivée doit être plus basse que le départ");
        }
        if (!v.estPiste() && ecart <= 0) {
            throw new DonneesInvalidesException("Remontée " + v.getId() + " : l'arrivée doit être plus haute que le départ");
        }
        if (v instanceof Piste && ((Piste) v).getLongueurM() <= 0) {
            throw new DonneesInvalidesException("Piste " + v.getId() + " : longueur non strictement positive");
        }
        if (v instanceof Remontee && ((Remontee) v).getAttenteSecondes() < 0) {
            throw new DonneesInvalidesException("Remontée " + v.getId() + " : attente négative");
        }
        voies.put(v.getId(), v);
        sortantes.get(v.getDepart()).add(v);
    }

    /**
     * @param id identifiant du point
     * @return le point, ou null s'il n'existe pas
     */
    public Point getPoint(String id) {
        return points.get(id);
    }

    /**
     * @param id identifiant de la voie
     * @return la voie, ou null si elle n'existe pas
     */
    public Voie getVoie(String id) {
        return voies.get(id);
    }

    /** @return tous les points, dans l'ordre de déclaration */
    public Collection<Point> getPoints() {
        return Collections.unmodifiableCollection(points.values());
    }

    /** @return toutes les voies, dans l'ordre de déclaration */
    public Collection<Voie> getVoies() {
        return Collections.unmodifiableCollection(voies.values());
    }

    /**
     * @param p un point du domaine
     * @return les voies qui partent de p (ouvertes ou non)
     */
    public List<Voie> getSortantes(Point p) {
        return Collections.unmodifiableList(sortantes.get(p));
    }

    /** @return l'ordre du graphe (nombre de points) */
    public int ordre() {
        return points.size();
    }

    /** @return la taille du graphe (nombre de voies) */
    public int taille() {
        return voies.size();
    }
}
