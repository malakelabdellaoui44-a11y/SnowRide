package snowride.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import snowride.model.Domaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Niveau;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.TypeRemontee;
import snowride.model.Voie;

/**
 * Lecture et écriture des domaines skiables au format texte « une ligne = un élément,
 * champs séparés par ';' ». Lignes vides et lignes commençant par '#' ignorées.
 * <pre>
 * DOMAINE;nom
 * POINT;id;nom;altitude;services (séparés par ',' ou '-' si aucun)
 * PISTE;id;nom;depart;arrivee;niveau;longueur_m;duree_s;etat
 * REMONTEE;id;nom;depart;arrivee;type;duree_s;attente_s;etat
 * </pre>
 * Les points doivent être déclarés avant les voies qui les utilisent.
 */
public final class FichierDomaine {
    private FichierDomaine() {
    }

    /**
     * Charge et valide un domaine.
     *
     * @param chemin fichier texte
     * @return le domaine chargé
     * @throws IOException               si le fichier est illisible
     * @throws DonneesInvalidesException si le contenu est mal formé ou incohérent (numéro de ligne indiqué)
     */
    public static Domaine charger(Path chemin) throws IOException, DonneesInvalidesException {
        List<String> lignes = Files.readAllLines(chemin, StandardCharsets.UTF_8);
        Domaine d = null;
        int numero = 0;
        for (String brute : lignes) {
            numero++;
            String ligne = brute.trim();
            if (ligne.isEmpty() || ligne.startsWith("#")) {
                continue;
            }
            String[] f = ligne.split(";", -1);
            for (int i = 0; i < f.length; i++) {
                f[i] = f[i].trim();
            }
            try {
                switch (f[0].toUpperCase()) {
                    case "DOMAINE":
                        attendre(f, 2);
                        if (d != null) {
                            throw new DonneesInvalidesException("DOMAINE déclaré plusieurs fois");
                        }
                        d = new Domaine(f[1]);
                        break;
                    case "POINT":
                        exiger(d);
                        attendre(f, 5);
                        d.ajouterPoint(new Point(f[1], f[2], entier(f[3], "altitude"), services(f[4])));
                        break;
                    case "PISTE":
                        exiger(d);
                        attendre(f, 9);
                        d.ajouterVoie(new Piste(f[1], f[2], point(d, f[3]), point(d, f[4]),
                                Niveau.depuisTexte(f[5]), entier(f[6], "longueur"), entier(f[7], "durée"),
                                Etat.depuisTexte(f[8])));
                        break;
                    case "REMONTEE":
                        exiger(d);
                        attendre(f, 9);
                        d.ajouterVoie(new Remontee(f[1], f[2], point(d, f[3]), point(d, f[4]),
                                TypeRemontee.depuisTexte(f[5]), entier(f[6], "durée"), entier(f[7], "attente"),
                                Etat.depuisTexte(f[8])));
                        break;
                    default:
                        throw new DonneesInvalidesException("Type de ligne inconnu : '" + f[0] + "'");
                }
            } catch (DonneesInvalidesException e) {
                throw new DonneesInvalidesException("Ligne " + numero + " : " + e.getMessage());
            }
        }
        if (d == null) {
            throw new DonneesInvalidesException("Fichier sans ligne DOMAINE");
        }
        if (d.ordre() == 0) {
            throw new DonneesInvalidesException("Domaine sans aucun point");
        }
        return d;
    }

    /**
     * Sauvegarde un domaine (y compris l'état courant des voies) dans le même format.
     *
     * @param d      domaine
     * @param chemin fichier de destination
     * @throws IOException en cas d'erreur d'écriture
     */
    public static void sauvegarder(Domaine d, Path chemin) throws IOException {
        List<String> out = new ArrayList<>();
        out.add("DOMAINE;" + d.getNom());
        for (Point p : d.getPoints()) {
            out.add("POINT;" + p.getId() + ";" + p.getNom() + ";" + p.getAltitude() + ";"
                    + (p.getServices().isEmpty() ? "-" : String.join(",", p.getServices())));
        }
        for (Voie v : d.getVoies()) {
            if (v instanceof Piste) {
                Piste p = (Piste) v;
                out.add("PISTE;" + p.getId() + ";" + p.getNom() + ";" + p.getDepart().getId() + ";"
                        + p.getArrivee().getId() + ";" + p.getNiveau() + ";" + p.getLongueurM() + ";"
                        + p.getDureeSecondes() + ";" + p.getEtat());
            } else {
                Remontee r = (Remontee) v;
                out.add("REMONTEE;" + r.getId() + ";" + r.getNom() + ";" + r.getDepart().getId() + ";"
                        + r.getArrivee().getId() + ";" + r.getType() + ";" + r.getDureeSecondes() + ";"
                        + r.getAttenteSecondes() + ";" + r.getEtat());
            }
        }
        Files.write(chemin, out, StandardCharsets.UTF_8);
    }

    private static void exiger(Domaine d) throws DonneesInvalidesException {
        if (d == null) {
            throw new DonneesInvalidesException("La ligne DOMAINE doit précéder les autres lignes");
        }
    }

    private static void attendre(String[] f, int n) throws DonneesInvalidesException {
        if (f.length != n) {
            throw new DonneesInvalidesException(f[0] + " : " + n + " champs attendus, " + f.length + " trouvés");
        }
    }

    private static int entier(String s, String champ) throws DonneesInvalidesException {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new DonneesInvalidesException("Valeur entière attendue pour " + champ + " : '" + s + "'");
        }
    }

    private static Point point(Domaine d, String id) throws DonneesInvalidesException {
        Point p = d.getPoint(id);
        if (p == null) {
            throw new DonneesInvalidesException("Point inconnu (ou déclaré après la voie) : '" + id + "'");
        }
        return p;
    }

    private static Set<String> services(String s) {
        Set<String> r = new LinkedHashSet<>();
        if (!s.isEmpty() && !s.equals("-")) {
            for (String x : s.split(",")) {
                r.add(x.trim());
            }
        }
        return r;
    }
}
