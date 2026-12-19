package snowride.view;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Paths;
import java.util.List;
import java.util.Scanner;

import snowride.algo.AnalyseFermeture;
import snowride.algo.Criteres;
import snowride.algo.Itineraire;
import snowride.algo.ParcoursGlisse;
import snowride.controller.AccesRefuseException;
import snowride.controller.ControleurDomaine;
import snowride.controller.ObservateurDomaine;
import snowride.model.Domaine;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Niveau;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Role;
import snowride.model.Temps;
import snowride.model.TypeRemontee;
import snowride.model.Utilisateur;
import snowride.model.Voie;

/**
 * Vue console (MVC) : menus, saisies et affichages. Elle n'accède au métier que par le
 * {@link ControleurDomaine} et s'abonne aux changements d'état en tant qu'observateur.
 */
public class VueConsole implements ObservateurDomaine {
    private final ControleurDomaine ctrl;
    private final Scanner in;
    private final PrintStream out;
    private Utilisateur utilisateur = new Utilisateur("Borne 1", Role.USAGER);

    /**
     * @param ctrl contrôleur
     * @param in   flux de saisie
     * @param out  flux d'affichage
     */
    public VueConsole(ControleurDomaine ctrl, Scanner in, PrintStream out) {
        this.ctrl = ctrl;
        this.in = in;
        this.out = out;
        ctrl.ajouterObservateur(this);
    }

    @Override
    public void etatModifie(Domaine d, Voie v, Etat ancien, String auteur) {
        out.println("  >> [Information en temps réel] " + auteur + " : " + v.getNom() + " passe de "
                + ancien + " à " + v.getEtat());
    }

    /** Boucle principale du menu. */
    public void lancer() {
        boolean continuer = true;
        while (continuer) {
            out.println();
            out.println("=== SnowRide : " + ctrl.getDomaine().getNom() + " | " + utilisateur + " ===");
            out.println(" 1. Changer de domaine        2. Changer d'utilisateur (usager / gestionnaire)");
            out.println(" 3. Pistes et remontées ouvertes");
            out.println(" 4. Itinéraire entre deux points");
            out.println(" 5. Parcours de glisse");
            out.println(" 6. [Gestionnaire] Voir le domaine");
            out.println(" 7. [Gestionnaire] Ouvrir / fermer une voie");
            out.println(" 8. [Gestionnaire] Impact d'une fermeture");
            out.println(" 9. [Gestionnaire] Rapport de connexité");
            out.println("10. [Gestionnaire] Enregistrer le domaine      0. Quitter");
            String choix = demander("Choix");
            try {
                switch (choix) {
                    case "1": changerDomaine(); break;
                    case "2": changerUtilisateur(); break;
                    case "3": afficherVoiesOuvertes(); break;
                    case "4": itineraire(); break;
                    case "5": parcours(); break;
                    case "6": afficherDomaine(); break;
                    case "7": changerEtat(); break;
                    case "8": impact(); break;
                    case "9": rapport(); break;
                    case "10":
                        ctrl.sauvegarder(utilisateur);
                        out.println("Domaine enregistré.");
                        break;
                    case "0": continuer = false; break;
                    default: out.println("Choix invalide.");
                }
            } catch (AccesRefuseException | DonneesInvalidesException e) {
                out.println("Erreur : " + e.getMessage());
            } catch (IOException e) {
                out.println("Erreur d'entrée/sortie : " + e.getMessage());
            } catch (NumberFormatException e) {
                out.println("Erreur : nombre attendu.");
            }
        }
    }

    private String demander(String question) {
        out.print(question + " > ");
        out.flush();
        return in.hasNextLine() ? in.nextLine().trim() : "0";
    }

    private void changerDomaine() throws DonneesInvalidesException {
        List<String> noms = ctrl.nomsDomaines();
        for (int i = 0; i < noms.size(); i++) {
            out.println("  " + (i + 1) + ". " + noms.get(i));
        }
        int n = Integer.parseInt(demander("Numéro du domaine"));
        if (n < 1 || n > noms.size()) {
            throw new DonneesInvalidesException("Numéro de domaine invalide");
        }
        ctrl.selectionnerDomaine(noms.get(n - 1));
    }

    private void changerUtilisateur() {
        String r = demander("Rôle (U = usager, G = gestionnaire)").toUpperCase();
        String nom = demander("Nom");
        utilisateur = new Utilisateur(nom.isEmpty() ? "Anonyme" : nom, r.startsWith("G") ? Role.GESTIONNAIRE : Role.USAGER);
    }

    private void afficherVoiesOuvertes() {
        out.println("Voies actuellement ouvertes :");
        afficherVoies(ctrl.voiesOuvertes());
    }

    private void afficherDomaine() throws AccesRefuseException {
        if (!utilisateur.estGestionnaire()) {
            throw new AccesRefuseException("Action réservée aux gestionnaires : " + utilisateur);
        }
        Domaine d = ctrl.getDomaine();
        out.println(d.getNom() + " : " + d.ordre() + " points, " + d.taille() + " voies");
        for (Point p : d.getPoints()) {
            out.println("  " + p.getId() + " - " + p.getNom() + " (" + p.getAltitude() + " m) " + p.getServices());
        }
        afficherVoies(new java.util.ArrayList<>(d.getVoies()));
    }

    /**
     * Affiche une liste de voies.
     *
     * @param voies voies à afficher
     */
    public void afficherVoies(List<Voie> voies) {
        for (Voie v : voies) {
            String detail;
            if (v instanceof Piste) {
                Piste p = (Piste) v;
                detail = "piste " + p.getNiveau().name().toLowerCase() + ", " + p.getLongueurM() + " m";
            } else {
                Remontee r = (Remontee) v;
                detail = r.getType().name().toLowerCase() + ", attente " + Temps.format(r.getAttenteSecondes());
            }
            out.println(String.format("  %-5s %-28s %-24s -> %-24s %-26s [%s] %s", v.getId(), v.getNom(),
                    v.getDepart(), v.getArrivee(), detail, Temps.format(v.getDureeSecondes()), v.getEtat()));
        }
    }

    private void changerEtat() throws AccesRefuseException, DonneesInvalidesException {
        String id = demander("Identifiant de la voie");
        String e = demander("Nouvel état (O = ouvert, F = fermé)").toUpperCase();
        ctrl.changerEtat(utilisateur, id, e.startsWith("O") ? Etat.OUVERT : Etat.FERME);
    }

    private Criteres saisirCriteres() {
        Criteres c = Criteres.parDefaut();
        String n = demander("Niveau maximal (VERTE/BLEUE/ROUGE/NOIRE, vide = NOIRE)");
        if (!n.isEmpty()) {
            try {
                c.niveauMax(Niveau.depuisTexte(n));
            } catch (DonneesInvalidesException e) {
                out.println("  (ignoré : " + e.getMessage() + ")");
            }
        }
        String ex = demander("Remontées à exclure, séparées par des virgules (ex. TELESKI,TAPIS ; vide = aucune)");
        for (String t : ex.split(",")) {
            if (!t.trim().isEmpty()) {
                try {
                    c.exclure(TypeRemontee.depuisTexte(t));
                } catch (DonneesInvalidesException e) {
                    out.println("  (ignoré : " + e.getMessage() + ")");
                }
            }
        }
        String mode = demander("Optimiser : 1 = durée, 2 = distance skiée, 3 = peu de remontées");
        if (mode.equals("2")) {
            c.poids(0.0, 1.0, 0.0);
        } else if (mode.equals("3")) {
            c.poids(1.0, 0.0, 1000.0);
        }
        return c;
    }

    private void itineraire() throws DonneesInvalidesException {
        String a = demander("Point de départ (identifiant)");
        String b = demander("Point d'arrivée (identifiant)");
        Itineraire it = ctrl.rechercherItineraire(a, b, saisirCriteres());
        out.println(it == null ? "Aucun itinéraire possible avec l'état actuel du domaine et ces préférences." : it.toString());
    }

    private void parcours() throws DonneesInvalidesException {
        String a = demander("Point de départ (identifiant)");
        int n = Integer.parseInt(demander("Nombre minimal de descentes"));
        boolean retour = demander("Retour au point de départ ? (O/N)").toUpperCase().startsWith("O");
        ParcoursGlisse.Resultat r = ctrl.rechercherParcours(a, n, retour, saisirCriteres());
        if (r.itineraire == null) {
            out.println("Aucun parcours trouvé" + (r.exhaustif ? "." : " (recherche interrompue : limite atteinte)."));
        } else {
            out.println(r.itineraire);
            if (!r.exhaustif) {
                out.println("(recherche interrompue : le parcours n'est pas forcément optimal)");
            }
        }
    }

    private void impact() throws AccesRefuseException, DonneesInvalidesException {
        String v = demander("Voie à fermer virtuellement");
        String b = demander("Point de référence (ex. village)");
        afficherImpact(ctrl.analyserFermeture(utilisateur, v, b));
    }

    /**
     * Affiche l'impact d'une fermeture.
     *
     * @param i impact calculé par le contrôleur
     */
    public void afficherImpact(AnalyseFermeture.Impact i) {
        out.println("Fermeture de " + i.voie.getNom() + " (référence : " + i.base + ")");
        if (i.sansConsequence()) {
            out.println("  Aucune conséquence sur l'accessibilité.");
            return;
        }
        out.println("  Points devenus inaccessibles (" + i.inaccessibles.size() + ") : " + i.inaccessibles);
        out.println("  Points sans retour possible (" + i.sansRetour.size() + ") : " + i.sansRetour);
        out.println("  Composantes fortement connexes : " + i.cfcAvant + " -> " + i.cfcApres);
    }

    private void rapport() throws AccesRefuseException {
        ControleurDomaine.RapportConnexite r = ctrl.rapportConnexite(utilisateur);
        afficherRapport(r);
    }

    /**
     * Affiche un rapport de connexité.
     *
     * @param r rapport
     */
    public void afficherRapport(ControleurDomaine.RapportConnexite r) {
        out.println("Faiblement connexe : " + (r.faiblementConnexe ? "oui" : "non")
                + " (" + r.composantes.size() + " composante(s))");
        for (List<Point> c : r.composantes) {
            out.println("   - " + c);
        }
        out.println("Fortement connexe : " + (r.fortementConnexe ? "oui" : "non")
                + " (" + r.cfc.size() + " composante(s) fortement connexe(s))");
        for (List<Point> c : r.cfc) {
            out.println("   - " + c);
        }
    }

    /**
     * Point d'entrée utilitaire : charge un fichier et lance la vue.
     *
     * @param ctrl    contrôleur
     * @param fichiers chemins de fichiers à charger
     * @param in      saisie
     * @param out     affichage
     * @throws IOException               fichier illisible
     * @throws DonneesInvalidesException données invalides
     */
    public static void demarrer(ControleurDomaine ctrl, String[] fichiers, Scanner in, PrintStream out)
            throws IOException, DonneesInvalidesException {
        for (String f : fichiers) {
            ctrl.chargerDomaine(Paths.get(f));
        }
        new VueConsole(ctrl, in, out).lancer();
    }
}
