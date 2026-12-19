package snowride.gui.vue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.Timer;

import snowride.algo.AnalyseFermeture;
import snowride.algo.Criteres;
import snowride.algo.Itineraire;
import snowride.gui.moteur.Voyage;
import snowride.gui.rendu.Palette;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Démonstration automatique pour la soutenance : enchaîne le mode skieur (itinéraire + incident en direct), le mode
 * pédagogique (Dijkstra, forte connexité, impact d'une fermeture) et le mode gestionnaire (simulation d'une fermeture),
 * avec des légendes explicatives. <b>Rien n'est codé en dur</b> : le trajet est choisi dans le domaine affiché en
 * calculant réellement les plus courts chemins, et toutes les valeurs affichées viennent du moteur.
 * La touche Échap interrompt la démonstration.
 */
public final class ScenarioAuto {
    private static final class Etape {
        final Runnable action;
        final double duree;
        final BooleanSupplier finAnticipee;

        Etape(Runnable action, double duree, BooleanSupplier finAnticipee) {
            this.action = action;
            this.duree = duree;
            this.finAnticipee = finAnticipee;
        }
    }

    private final AppGraphique app;
    private final ScenePanel scene;
    private final PanneauSkieur skieur;
    private final PanneauGestionnaire gestionnaire;
    private final PanneauPedago pedago;
    private final List<Etape> etapes = new ArrayList<>();
    private Timer timer;
    private int courante;
    private double ecoule;
    private boolean actif;
    private Point depart;
    private Point arrivee;
    private Voie voieDuTrajet;
    private Voie voieImpact;
    private double dureeTrajet;

    /** Construit le scénario sur les trois modes. */
    public ScenarioAuto(ScenePanel scene, PanneauSkieur skieur, PanneauGestionnaire gestionnaire, PanneauPedago pedago) {
        this.scene = scene;
        this.app = scene.app();
        this.skieur = skieur;
        this.gestionnaire = gestionnaire;
        this.pedago = pedago;
    }

    /** @return true si la démonstration est en cours */
    public boolean isActif() {
        return actif;
    }

    /** Choisit, par calcul réel, un trajet instructif : le plus long avec au moins une remontée et une descente. */
    private void choisirTrajet() {
        depart = null;
        arrivee = null;
        voieDuTrajet = null;
        List<Point> pts = new ArrayList<>(app.domaine().getPoints());
        pts.sort(Comparator.comparing(Point::getId));
        if (pts.size() > 16) {
            pts = pts.subList(0, 16);
        }
        Itineraire meilleur = null;
        double scoreMax = -1;
        for (Point s : pts) {
            for (Point t : pts) {
                if (s.equals(t)) {
                    continue;
                }
                try {
                    Itineraire it = app.ctrl.rechercherItineraire(s.getId(), t.getId(), Criteres.parDefaut());
                    if (it == null || it.getNbRemontees() < 1 || it.getNbDescentes() < 1) {
                        continue;
                    }
                    // On préfère un trajet où la fermeture d'une voie située APRÈS 40 % du trajet laisse une alternative :
                    // le skieur n'a pas encore passé cette voie quand l'incident survient, et le reroutage est visible.
                    Voie panne = null;
                    double cumul = 0;
                    for (Voie v : it.getVoies()) {
                        double debut = cumul;
                        cumul += v.getDureeTotale();
                        if (debut < 0.4 * it.getDureeTotale()) {
                            continue;
                        }
                        Etat ancien = v.getEtat();
                        v.setEtat(Etat.FERME);
                        try {
                            if (app.ctrl.rechercherItineraire(s.getId(), t.getId(), Criteres.parDefaut()) != null) {
                                panne = v;
                            }
                        } finally {
                            v.setEtat(ancien);
                        }
                    }
                    double score = (panne != null ? 1e6 : 0) + it.getDureeTotale();
                    if (score > scoreMax) {
                        scoreMax = score;
                        meilleur = it;
                        depart = s;
                        arrivee = t;
                        voieDuTrajet = panne;
                    }
                } catch (DonneesInvalidesException e) {
                    // couple ignoré
                }
            }
        }
        if (meilleur != null && voieDuTrajet == null) { // aucune alternative : on montre alors le blocage
            for (Voie v : meilleur.getVoies()) {
                if (!v.estPiste()) {
                    voieDuTrajet = v;
                    break;
                }
            }
        }
        dureeTrajet = meilleur == null ? 0 : meilleur.getDureeTotale();
        choisirVoieImpact();
    }

    /** Choisit, par calcul réel de l'impact, la voie dont la fermeture a le plus de conséquences sur le domaine. */
    private void choisirVoieImpact() {
        voieImpact = null;
        Point vallee = app.domaine().getPoints().stream()
                .min(Comparator.comparingInt(Point::getAltitude).thenComparing(Point::getId)).orElse(null);
        if (vallee == null) {
            return;
        }
        int max = -1;
        for (Voie v : new ArrayList<>(app.domaine().getVoies())) {
            if (!v.estOuverte()) {
                continue;
            }
            AnalyseFermeture.Impact imp = AnalyseFermeture.analyser(app.domaine(), v, vallee, Criteres.parDefaut());
            int score = imp.inaccessibles.size() + imp.sansRetour.size() + Math.abs(imp.cfcApres - imp.cfcAvant);
            if (score > max) {
                max = score;
                voieImpact = v;
            }
        }
    }

    /** Lance la démonstration. */
    public void demarrer() {
        arreter();
        if (app.domaine() == null || scene.ctx() == null) {
            scene.notifier("Démo impossible", "Aucun domaine prêt.", Palette.ORANGE, 4);
            return;
        }
        gestionnaire.annulerMaintenant();
        skieur.toutRouvrir();
        choisirTrajet();
        etapes.clear();
        courante = -1;
        actif = true;
        final boolean trajet = depart != null && voieDuTrajet != null && voieImpact != null;

        if (trajet) {
            ajouter(() -> {
                scene.activerMode(skieur);
                scene.legende("1 · Mode skieur", "On choisit un départ et une arrivée sur la carte : " + depart.getNom() + " → "
                        + arrivee.getNom() + ".");
                skieur.choisir(depart, arrivee);
            }, 3.5);
            ajouter(() -> {
                scene.legende("2 · Itinéraire optimal", "Dijkstra pondéré (durée, distance, remontées) : le chemin s'allume, "
                        + "puis le skieur le suit.");
                skieur.calculerMaintenant();
                Voyage vo = scene.etat().voyage;
                if (vo != null) {
                    // le trajet complet dure ~30 s à l'écran quelle que soit sa durée simulée
                    vo.setVitesse(Math.max(60, dureeTrajet / 30.0));
                }
            }, 12);
            ajouter(() -> {
                scene.legende("3 · Incident en direct", "Une voie du trajet (" + voieDuTrajet.getNom() + ") ferme en pleine "
                        + "descente : le skieur est replacé de façon cohérente et un nouvel itinéraire est calculé.");
                skieur.panneSur(voieDuTrajet);
            }, 14);
            ajouter(() -> scene.legende("3 · Incident en direct", "Le nouvel itinéraire est animé ; s'il n'existe aucune "
                    + "alternative, le skieur est déclaré bloqué."), 14, this::voyageFini);
            ajouter(() -> {
                skieur.toutRouvrir();
                scene.legende("4 · Mode pédagogique", "Dijkstra pas à pas sur le graphe orienté pondéré : sommet courant, "
                        + "file de priorité, relaxations, prédécesseurs.");
                scene.activerMode(pedago);
                pedago.lancerAlgo(0, depart, arrivee, null);
            }, 22, () -> pedago.getTrace() != null && pedago.getIndex() >= pedago.getTrace().getEtapes().size() - 1);
            ajouter(() -> scene.legende("4 · Mode pédagogique", "Chemin final reconstruit à partir des prédécesseurs, "
                    + "avec la complexité O((n + m) log n)."), 3.5);
            ajouter(() -> {
                scene.legende("5 · Forte connexité", "Calcul des composantes fortement connexes : chaque couleur est une zone "
                        + "où l'on peut toujours revenir à son point de départ.");
                pedago.lancerAlgo(3, depart, arrivee, null);
            }, 18, () -> pedago.getTrace() != null && pedago.getIndex() >= pedago.getTrace().getEtapes().size() - 1);
            ajouter(() -> {
                scene.legende("6 · Mode gestionnaire", "Simulation de la fermeture de " + voieImpact.getNom()
                        + " (la voie dont la fermeture touche le plus le domaine) avant de la confirmer.");
                scene.activerMode(gestionnaire);
                gestionnaire.selectionner(voieImpact);
            }, 3);
            ajouter(() -> {
                scene.legende("6 · Mode gestionnaire", "Zones inaccessibles, points sans retour et itinéraires recalculés : "
                        + "tout est calculé par les algorithmes sur l'état réel du domaine.");
                gestionnaire.simulerMaintenant();
            }, 9);
            ajouter(() -> {
                gestionnaire.annulerMaintenant();
                scene.legende("Fin de la démonstration", "Fermeture annulée : le domaine n'a pas été modifié.");
            }, 4);
        } else {
            ajouter(() -> {
                scene.legende("Domaine sans trajet", "Aucun itinéraire avec remontée et descente dans ce domaine : "
                        + "on illustre la forte connexité.");
                scene.activerMode(pedago);
                pedago.lancerAlgo(3, app.domaine().getPoints().iterator().next(), null, null);
            }, 16);
        }
        ajouter(() -> {
            scene.legende(null, null);
            scene.afficherMenu();
            actif = false;
        }, 1);
        timer = new Timer(100, e -> tic());
        timer.start();
        passerSuivante();
    }

    private boolean voyageFini() {
        Voyage vo = scene.etat().voyage;
        return vo == null || vo.getEtat() == Voyage.Etat.TERMINE || vo.getEtat() == Voyage.Etat.BLOQUE;
    }

    private void ajouter(Runnable a, double duree) {
        etapes.add(new Etape(a, duree, null));
    }

    private void ajouter(Runnable a, double duree, BooleanSupplier fin) {
        etapes.add(new Etape(a, duree, fin));
    }

    private void tic() {
        if (!actif) {
            return;
        }
        ecoule += 0.1;
        Etape e = etapes.get(courante);
        boolean fini = ecoule >= e.duree
                || (e.finAnticipee != null && ecoule > 3.5 && e.finAnticipee.getAsBoolean());
        if (fini) {
            passerSuivante();
        }
    }

    private void passerSuivante() {
        courante++;
        ecoule = 0;
        if (courante >= etapes.size()) {
            arreter();
            return;
        }
        etapes.get(courante).action.run();
    }

    /** Interrompt la démonstration et remet le domaine dans son état d'origine. */
    public void arreter() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
        if (actif) {
            actif = false;
            gestionnaire.annulerMaintenant();
            skieur.toutRouvrir();
            scene.legende(null, null);
        }
    }
}
