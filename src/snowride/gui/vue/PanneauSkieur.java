package snowride.gui.vue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import snowride.algo.Criteres;
import snowride.algo.Itineraire;
import snowride.algo.ParcoursGlisse;
import snowride.algo.AnalyseFermeture;
import snowride.gui.moteur.Voyage;
import snowride.gui.rendu.EtatVue;
import snowride.gui.rendu.Palette;
import snowride.model.Etat;
import snowride.model.Niveau;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Temps;
import snowride.model.TypeRemontee;
import snowride.model.Voie;

/**
 * Mode skieur : choisir un départ et une arrivée sur la carte, régler ses préférences,
 * calculer l'itinéraire optimal (Dijkstra pondéré) ou un parcours de glisse, puis regarder le
 * skieur le suivre — remontées comprises — et subir des incidents en temps réel.
 */
public final class PanneauSkieur extends Verre implements Mode {
    private static final long serialVersionUID = 1L;
    private static final int LARGEUR = 396;

    private final ScenePanel scene;
    private final AppGraphique app;
    private Point depart;
    private Point arrivee;
    private boolean parcoursGlisse;
    private int nbDescentes = 3;
    private boolean retour = true;
    private Niveau niveauMax = Niveau.NOIRE;
    private int objectif;
    private final boolean[] eviter = new boolean[4];
    private Itineraire itineraire;
    private boolean armeIncident;
    private double accumLive;
    private Voyage.Etat dernierEtat;
    private AnalyseFermeture.Impact impactEnAttente;
    private final List<Voie> fermeesParIncident = new ArrayList<>();

    private final JLabel lDepart = Ui.label("", 13f, true, Palette.TEXTE);
    private final JLabel lArrivee = Ui.label("", 13f, true, Palette.TEXTE);
    private final JLabel resultat = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel live = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel vitesse = Ui.label("", 12f, true, Palette.GLACE);
    private final JPanel optionsParcours = Ui.colonne();
    private final Bouton btnCalculer;
    private final Bouton btnPause;

    /** @param scene scène à piloter */
    public PanneauSkieur(ScenePanel scene) {
        super(22, 18);
        this.scene = scene;
        this.app = scene.app();
        setLayout(new BorderLayout());
        JPanel col = Ui.colonne();
        Ui.ajouter(col, Ui.label("Mode skieur", 20f, true, Palette.TEXTE), 0);
        Ui.ajouter(col, Ui.paragraphe("Cliquez deux points sur la carte (départ puis arrivée), choisissez vos préférences, "
                + "puis laissez SnowRide trouver le meilleur chemin.", LARGEUR - 70, 12f, Palette.TEXTE_DOUX), 4);

        Ui.ajouter(col, Ui.section("Trajet"), 14);
        JPanel ligneD = Ui.ligne(Ui.label("Départ", 12f, false, Palette.TEXTE_DOUX), lDepart);
        JPanel ligneA = Ui.ligne(Ui.label("Arrivée", 12f, false, Palette.TEXTE_DOUX), lArrivee);
        Ui.ajouter(col, ligneD, 0);
        Ui.ajouter(col, ligneA, 4);
        Ui.ajouter(col, new Bouton("Effacer la sélection", Bouton.Style.DISCRET, this::reinitialiser), 6);

        Ui.ajouter(col, Ui.section("Type de parcours"), 12);
        Selecteur<String> type = new Selecteur<>(List.of("Itinéraire optimal", "Parcours de glisse"), s -> s, s -> {
            parcoursGlisse = s.startsWith("Parcours");
            optionsParcours.setVisible(parcoursGlisse);
            majTrajet();
            revalidate();
        });
        Ui.ajouter(col, type, 0);
        Selecteur<Integer> nb = new Selecteur<>(List.of(1, 2, 3, 4, 5, 6), i -> i + " descente" + (i > 1 ? "s" : "") + " minimum",
                i -> nbDescentes = i);
        nb.set(3);
        Ui.ajouter(optionsParcours, nb, 6);
        Ui.ajouter(optionsParcours, new Interrupteur("Revenir au point de départ", true, b -> retour = b), 6);
        optionsParcours.setVisible(false);
        Ui.ajouter(col, optionsParcours, 0);

        Ui.ajouter(col, Ui.section("Préférences"), 12);
        Selecteur<Niveau> niv = new Selecteur<>(List.of(Niveau.NOIRE, Niveau.ROUGE, Niveau.BLEUE, Niveau.VERTE),
                n -> n == Niveau.NOIRE ? "Tous les niveaux" : "Jusqu'à la piste " + n.name().toLowerCase(), n -> niveauMax = n);
        Ui.ajouter(col, niv, 0);
        Selecteur<String> obj = new Selecteur<>(List.of("Le plus rapide", "Moins de distance skiée", "Peu de remontées", "Équilibré"),
                s -> "Optimiser : " + s.toLowerCase(), s -> objectif = List.of("Le plus rapide", "Moins de distance skiée",
                        "Peu de remontées", "Équilibré").indexOf(s));
        Ui.ajouter(col, obj, 6);
        String[] noms = {"Éviter les tapis", "Éviter les téléskis", "Éviter les télésièges", "Éviter les cabines et téléphériques"};
        for (int i = 0; i < noms.length; i++) {
            final int k = i;
            Ui.ajouter(col, new Interrupteur(noms[i], false, b -> eviter[k] = b), i == 0 ? 8 : 2);
        }
        btnCalculer = new Bouton("Calculer l'itinéraire", Bouton.Style.PRIMAIRE, this::calculer);
        Ui.ajouter(col, btnCalculer, 14);

        Ui.ajouter(col, Ui.section("Résultat"), 14);
        Ui.ajouter(col, resultat, 0);

        Ui.ajouter(col, Ui.section("Skieur en direct"), 14);
        Ui.ajouter(col, live, 0);
        btnPause = new Bouton("Pause", Bouton.Style.SECONDAIRE, this::espace);
        Ui.ajouter(col, Ui.ligne(btnPause,
                new Bouton("Ralentir", Bouton.Style.SECONDAIRE, () -> changerVitesse(0.5)),
                new Bouton("Accélérer", Bouton.Style.SECONDAIRE, () -> changerVitesse(2)),
                new Bouton("Recommencer", Bouton.Style.SECONDAIRE, this::recommencer)), 8);
        Ui.ajouter(col, vitesse, 6);

        Ui.ajouter(col, Ui.section("Incidents en temps réel"), 14);
        Ui.ajouter(col, Ui.paragraphe("Une voie se ferme pendant le trajet : le skieur est replacé de façon cohérente "
                + "et un nouvel itinéraire est calculé.", LARGEUR - 70, 12f, Palette.TEXTE_DOUX), 0);
        Ui.ajouter(col, Ui.ligne(
                new Bouton("Panne sur le trajet", Bouton.Style.DANGER, this::panneAutomatique),
                new Bouton("Choisir la voie", Bouton.Style.SECONDAIRE, this::armer),
                new Bouton("Tout rouvrir", Bouton.Style.DISCRET, this::toutRouvrir)), 8);
        add(Ui.defilant(col), BorderLayout.CENTER);
        majTrajet();
        majVitesse();
        app.ctrl.ajouterObservateur((d, v, ancien, auteur) -> javax.swing.SwingUtilities.invokeLater(() -> reagirFermeture(v)));
    }

    // ------------------------------------------------------------------ Mode

    @Override
    public JComponent panneau() {
        return this;
    }

    @Override
    public int largeurPanneau() {
        return LARGEUR;
    }

    @Override
    public void activer() {
        scene.barre().setTitre("Mode skieur");
        if (scene.etat().voyage == null) {
            reinitialiser();
        }
    }

    @Override
    public void desactiver() {
        armeIncident = false;
    }

    @Override
    public void domaineChange() {
        reinitialiser();
    }

    @Override
    public void espace() {
        Voyage v = scene.etat().voyage;
        if (v != null) {
            v.setPause(!v.isPause());
            btnPause.setTexte(v.isPause() ? "Reprendre" : "Pause");
        }
    }

    @Override
    public void clic(Point p, Voie v) {
        if (armeIncident && v != null) {
            armeIncident = false;
            incident(v);
            return;
        }
        if (p == null) {
            return;
        }
        if (parcoursGlisse) {
            depart = p;
            arrivee = null;
        } else if (depart == null || (depart != null && arrivee != null)) {
            depart = p;
            arrivee = null;
        } else if (!p.equals(depart)) {
            arrivee = p;
        }
        majSelection();
    }

    @Override
    public void mettreAJour(double dt) {
        accumLive += dt;
        Voyage vo = scene.etat().voyage;
        if (vo != null && vo.getEtat() != dernierEtat) {
            Voyage.Etat e = vo.getEtat();
            if (e == Voyage.Etat.TERMINE && dernierEtat == Voyage.Etat.EN_COURS) {
                app.sons.jouer(Sons.Effet.ARRIVEE);
                scene.notifier("Arrivé !", "Trajet terminé en <b>" + Temps.format(vo.getTempsTotal())
                        + "</b> (temps simulé), avec " + vo.getNbReroutages() + " reroutage(s).", Palette.OK, 8);
            }
            dernierEtat = e;
        }
        if (accumLive > 0.12) {
            accumLive = 0;
            majLive();
        }
    }

    @Override
    public void peindre(Graphics2D g, int largeur, int hauteur) {
        if (armeIncident) {
            g.setFont(Ui.police(14f, true));
            String t = "Cliquez sur la piste ou la remontée à fermer";
            int w = g.getFontMetrics().stringWidth(t) + 40;
            int x = (largeur - LARGEUR - w) / 2;
            g.setColor(new Color(160, 40, 56, 235));
            g.fillRoundRect(x, 74, w, 36, 18, 18);
            g.setColor(Color.WHITE);
            g.drawString(t, x + 20, 98);
        }
    }

    // ------------------------------------------------------------------ logique

    private void reinitialiser() {
        depart = null;
        arrivee = null;
        itineraire = null;
        scene.effacerSelection();
        resultat.setText("");
        live.setText("<html><span style='color:#96b0c8'>Aucun skieur en piste.</span></html>");
        dernierEtat = null;
        majSelection();
    }

    private void majSelection() {
        EtatVue e = scene.etat();
        e.depart = depart;
        e.arrivee = arrivee;
        majTrajet();
    }

    private void majTrajet() {
        lDepart.setText(depart == null ? "à choisir sur la carte" : depart.getNom());
        lDepart.setForeground(depart == null ? Palette.TEXTE_DOUX : Palette.OK);
        if (parcoursGlisse) {
            lArrivee.setText(retour ? "retour au départ" : "libre");
            lArrivee.setForeground(Palette.TEXTE_DOUX);
        } else {
            lArrivee.setText(arrivee == null ? "à choisir sur la carte" : arrivee.getNom());
            lArrivee.setForeground(arrivee == null ? Palette.TEXTE_DOUX : Palette.ORANGE);
        }
    }

    private Criteres criteres() {
        Criteres c = Criteres.parDefaut().niveauMax(niveauMax);
        if (eviter[0]) {
            c.exclure(TypeRemontee.TAPIS);
        }
        if (eviter[1]) {
            c.exclure(TypeRemontee.TELESKI);
        }
        if (eviter[2]) {
            c.exclure(TypeRemontee.TELESIEGE);
        }
        if (eviter[3]) {
            c.exclure(TypeRemontee.TELECABINE);
            c.exclure(TypeRemontee.TELEPHERIQUE);
        }
        switch (objectif) {
            case 1:
                c.poids(1, 8, 0);
                break;
            case 2:
                c.poids(1, 0, 400);
                break;
            case 3:
                c.poids(1, 2, 120);
                break;
            default:
                break;
        }
        return c;
    }

    private void calculer() {
        if (depart == null || (!parcoursGlisse && arrivee == null)) {
            scene.notifier("Sélection incomplète", "Cliquez d'abord " + (depart == null ? "le point de départ"
                    : "le point d'arrivée") + " sur la carte.", Palette.ORANGE, 5);
            app.sons.jouer(Sons.Effet.ALERTE);
            return;
        }
        try {
            Itineraire it;
            Point dest;
            if (parcoursGlisse) {
                ParcoursGlisse.Resultat r = app.ctrl.rechercherParcours(depart.getId(), nbDescentes, retour, criteres());
                it = r.itineraire;
                dest = it == null ? depart : it.getArrivee();
                if (it != null && !r.exhaustif) {
                    scene.notifier("Recherche limitée", "La limite de sécurité a été atteinte : le parcours affiché est "
                            + "le meilleur trouvé, pas forcément optimal.", Palette.ORANGE, 7);
                }
            } else {
                it = app.ctrl.rechercherItineraire(depart.getId(), arrivee.getId(), criteres());
                dest = arrivee;
            }
            if (it == null) {
                scene.effacerSelection();
                scene.etat().depart = depart;
                scene.etat().arrivee = arrivee;
                itineraire = null;
                resultat.setText("<html><span style='color:#eb5757'><b>Aucun itinéraire</b></span><br>"
                        + "<span style='color:#96b0c8'>Avec les voies ouvertes et vos préférences, "
                        + (parcoursGlisse ? "aucun parcours" : "l'arrivée") + " n'est pas atteignable.</span></html>");
                scene.notifier("Aucun itinéraire", "Essayez d'assouplir vos préférences, ou une voie fermée bloque le chemin.",
                        Palette.ALERTE, 7);
                app.sons.jouer(Sons.Effet.ALERTE);
                return;
            }
            itineraire = it;
            EtatVue e = scene.etat();
            e.itineraire = new ArrayList<>(it.getVoies());
            e.traine.clear();
            Voyage vo = new Voyage(it, dest);
            vo.setPause(true);
            e.voyage = vo;
            dernierEtat = Voyage.Etat.EN_COURS;
            majResultat(it);
            btnPause.setTexte("Pause");
            scene.basculerVue(false);
            scene.suivreSkieur(false);
            scene.lancerTrace(() -> {
                vo.setPause(false);
                scene.suivreSkieur(true);
            });
        } catch (snowride.model.DonneesInvalidesException ex) {
            scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
        }
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    private void majResultat(Itineraire it) {
        StringBuilder sb = new StringBuilder("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>");
        int max = 0;
        for (Voie v : it.getVoies()) {
            if (v instanceof Piste) {
                max = Math.max(max, ((Piste) v).getNiveau().getRang());
            }
        }
        String[] diff = {"verte", "bleue", "rouge", "noire"};
        sb.append("<table cellspacing='0' cellpadding='2'>")
                .append("<tr><td style='color:#96b0c8'>Durée totale</td><td><b>").append(Temps.format(it.getDureeTotale())).append("</b></td></tr>")
                .append("<tr><td style='color:#96b0c8'>Distance skiée</td><td><b>").append(it.getDistanceSkiee()).append(" m</b></td></tr>")
                .append("<tr><td style='color:#96b0c8'>Descentes / remontées</td><td><b>").append(it.getNbDescentes()).append(" / ")
                .append(it.getNbRemontees()).append("</b></td></tr>");
        if (it.getNbDescentes() > 0) {
            sb.append("<tr><td style='color:#96b0c8'>Difficulté maximale</td><td><b>").append(diff[Math.max(0, Math.min(3, max - 0))])
                    .append("</b></td></tr>");
        }
        sb.append("</table><br><span style='color:#96b0c8'>ÉTAPES</span><br>");
        int n = 1;
        for (Voie v : it.getVoies()) {
            String badge;
            if (v instanceof Piste) {
                badge = "<font color='" + hex(Palette.niveau(((Piste) v).getNiveau()).equals(new Color(30, 32, 40))
                        ? new Color(170, 176, 190) : Palette.niveau(((Piste) v).getNiveau())) + "'>●</font>";
            } else {
                badge = "<font color='#96b0c8'>▲</font>";
            }
            sb.append(n++).append(". ").append(badge).append(" ").append(v.getNom()).append(" <span style='color:#96b0c8'>(")
                    .append(v.getId()).append(", ").append(v instanceof Remontee ? ((Remontee) v).getType().name().toLowerCase()
                            : ((Piste) v).getNiveau().name().toLowerCase()).append(", ")
                    .append(Temps.format(v.getDureeTotale())).append(")</span><br>");
        }
        sb.append("</div></html>");
        resultat.setText(sb.toString());
        revalidate();
    }

    private void majLive() {
        Voyage vo = scene.etat().voyage;
        if (vo == null) {
            return;
        }
        String s;
        Voie v = vo.segmentCourant();
        switch (vo.getEtat()) {
            case TERMINE:
                s = "<b style='color:#58d68d'>Arrivé</b> à " + vo.getPointLogique().getNom();
                break;
            case BLOQUE:
                s = "<b style='color:#eb5757'>Bloqué</b> à " + vo.getPointLogique().getNom() + " : plus d'itinéraire possible.";
                break;
            default:
                if (v == null) {
                    s = "Arrêté à " + vo.getPointLogique().getNom();
                } else if (vo.enFile()) {
                    s = "En file d'attente : <b>" + v.getNom() + "</b>";
                } else if (v instanceof Remontee) {
                    s = "En remontée sur <b>" + v.getNom() + "</b> (" + Math.round(vo.fraction() * 100) + " %)";
                } else {
                    s = "Descend la piste <b>" + v.getNom() + "</b> (" + Math.round(vo.fraction() * 100) + " %)";
                }
        }
        live.setText("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>" + s + "<br><span style='color:#96b0c8'>Temps écoulé "
                + Temps.format(vo.getTempsTotal()) + " · reroutages : " + vo.getNbReroutages() + "</span></div></html>");
    }

    private void changerVitesse(double f) {
        Voyage vo = scene.etat().voyage;
        if (vo != null) {
            vo.setVitesse(vo.getVitesse() * f);
        }
        majVitesse();
    }

    private void majVitesse() {
        Voyage vo = scene.etat().voyage;
        vitesse.setText(vo == null ? "" : "Vitesse de simulation : ×" + Math.round(vo.getVitesse())
                + "  (1 s réelle = " + Math.round(vo.getVitesse()) + " s de skieur)");
    }

    private void recommencer() {
        if (itineraire == null) {
            return;
        }
        Voyage vo = scene.etat().voyage;
        if (vo == null) {
            return;
        }
        Itineraire refait = null;
        try {
            if (parcoursGlisse) {
                refait = itineraire;
            } else {
                refait = app.ctrl.rechercherItineraire(depart.getId(), arrivee.getId(), criteres());
            }
        } catch (snowride.model.DonneesInvalidesException e) {
            refait = null;
        }
        if (refait == null) {
            scene.notifier("Impossible de recommencer", "Plus aucun itinéraire n'existe avec l'état actuel du domaine.",
                    Palette.ALERTE, 6);
            return;
        }
        itineraire = refait;
        scene.etat().itineraire = new ArrayList<>(refait.getVoies());
        vo.recommencer(refait);
        scene.etat().traine.clear();
        majResultat(refait);
        dernierEtat = Voyage.Etat.EN_COURS;
        btnPause.setTexte("Pause");
        scene.lancerTrace(() -> {
            vo.setPause(false);
            scene.suivreSkieur(true);
        });
        vo.setPause(true);
    }

    // ------------------------------------------------------------------ incidents

    private void armer() {
        armeIncident = true;
        app.sons.jouer(Sons.Effet.CLIC);
    }

    private void panneAutomatique() {
        Voyage vo = scene.etat().voyage;
        if (vo == null || vo.getEtat() == Voyage.Etat.TERMINE || vo.restants().isEmpty()) {
            scene.notifier("Aucun trajet en cours", "Calculez d'abord un itinéraire : la panne frappera une voie du trajet.",
                    Palette.ORANGE, 5);
            return;
        }
        Voie cible = null;
        Voie courant = vo.segmentCourant();
        if (courant instanceof Remontee && vo.surRemontee()) {
            cible = courant;
        } else {
            for (Voie v : vo.restants()) {
                if (v instanceof Remontee) {
                    cible = v;
                    break;
                }
            }
            if (cible == null) {
                cible = vo.restants().get(vo.restants().size() - 1);
            }
        }
        incident(cible);
    }

    /** Ferme une voie pendant le trajet (incident) : analyse d'impact, fermeture, reroutage. */
    public void incident(Voie v) {
        if (!v.estOuverte()) {
            scene.notifier("Déjà fermée", v.getNom() + " est déjà fermée.", Palette.ORANGE, 4);
            return;
        }
        try {
            Voyage vo = scene.etat().voyage;
            Point base = vo != null ? vo.getPointLogique() : (depart != null ? depart : v.getDepart());
            impactEnAttente = app.ctrl.analyserFermeture(app.gestionnaire, v.getId(), base.getId());
            fermeesParIncident.add(v);
            app.ctrl.changerEtat(app.gestionnaire, v.getId(), Etat.FERME);
        } catch (snowride.controller.AccesRefuseException | snowride.model.DonneesInvalidesException e) {
            scene.notifier("Erreur", e.getMessage(), Palette.ALERTE, 6);
        }
    }

    /** Réaction à toute fermeture de voie (déclenchée par l'observateur du contrôleur). */
    private void reagirFermeture(Voie v) {
        if (v.estOuverte()) {
            return;
        }
        app.sons.jouer(Sons.Effet.FERMETURE);
        Voyage vo = scene.etat().voyage;
        AnalyseFermeture.Impact imp = impactEnAttente != null && impactEnAttente.voie == v ? impactEnAttente : null;
        impactEnAttente = null;
        String conseq = imp == null ? "" : "<br><span style='color:#96b0c8'>Conséquences sur le domaine : "
                + imp.inaccessibles.size() + " point(s) inaccessible(s), " + imp.sansRetour.size()
                + " sans retour, composantes fortement connexes " + imp.cfcAvant + " → " + imp.cfcApres + ".</span>";
        if (imp != null) {
            scene.etat().inaccessibles = imp.inaccessibles;
            scene.etat().sansRetour = imp.sansRetour;
        }
        if (vo == null || vo.getEtat() == Voyage.Etat.TERMINE) {
            scene.notifier("Incident : " + v.getNom(), "La voie " + v.getId() + " vient de fermer." + conseq, Palette.ALERTE, 9);
            return;
        }
        final Point dest = vo.getDestination();
        final Criteres c = criteres();
        Voyage.RapportIncident r = vo.incident(v, p -> {
            try {
                return app.ctrl.rechercherItineraire(p.getId(), dest.getId(), c);
            } catch (snowride.model.DonneesInvalidesException e) {
                return null;
            }
        });
        EtatVue e = scene.etat();
        e.itineraire = new ArrayList<>(vo.getSegments());
        Color accent = r.impossible ? Palette.ALERTE : Palette.ORANGE;
        scene.notifier(r.impossible ? "Incident : plus d'itinéraire" : "Incident : itinéraire recalculé",
                "<b>" + v.getNom() + "</b> (" + v.getId() + ") est fermée.<br>" + r.message + conseq, accent, 12);
        if (r.modifie && !r.impossible) {
            vo.setPause(true);
            scene.lancerTrace(() -> vo.setPause(false));
        }
        if (itineraire != null && !r.impossible) {
            majResultatDepuisVoyage(vo);
        }
        app.sons.jouer(Sons.Effet.ALERTE);
    }

    private void majResultatDepuisVoyage(Voyage vo) {
        int duree = 0;
        for (Voie v : vo.getSegments()) {
            duree += v.getDureeTotale();
        }
        Itineraire it = new Itineraire(vo.getSegments().isEmpty() ? depart : vo.getSegments().get(0).getDepart(),
                new ArrayList<>(vo.getSegments()), duree);
        majResultat(it);
    }

    /** Rouvre toutes les voies fermées pendant la simulation. */
    public void toutRouvrir() {
        int n = 0;
        for (Voie v : new ArrayList<>(fermeesParIncident)) {
            try {
                app.ctrl.changerEtat(app.gestionnaire, v.getId(), Etat.OUVERT);
                n++;
            } catch (snowride.controller.AccesRefuseException | snowride.model.DonneesInvalidesException e) {
                scene.notifier("Erreur", e.getMessage(), Palette.ALERTE, 5);
            }
        }
        fermeesParIncident.clear();
        scene.etat().inaccessibles = java.util.Collections.emptySet();
        scene.etat().sansRetour = java.util.Collections.emptySet();
        scene.notifier("Voies rouvertes", n + " voie(s) fermée(s) pendant la simulation ont été rouvertes.", Palette.OK, 5);
        app.sons.jouer(Sons.Effet.OUVERTURE);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LARGEUR, 600);
    }

    /** Sélectionne programmatiquement départ et arrivée (utilisé par la démo automatique). */
    public void choisir(Point d, Point a) {
        this.parcoursGlisse = false;
        this.depart = d;
        this.arrivee = a;
        majSelection();
    }

    /** Lance le calcul (utilisé par la démo automatique). */
    public void calculerMaintenant() {
        calculer();
    }

    /** Fait tomber en panne la voie donnée (utilisé par la démo automatique). */
    public void panneSur(Voie v) {
        if (v == null) {
            panneAutomatique();
        } else {
            incident(v);
        }
    }

    /** Déclenche la panne automatique (utilisé par la démo automatique). */
    public void panneMaintenant() {
        panneAutomatique();
    }

    /** @return itinéraire actuellement affiché, ou null */
    public Itineraire getItineraire() {
        return itineraire;
    }

    /** @return label d'usage interne pour les tests visuels */
    public JLabel getLabelResultat() {
        return resultat;
    }
}
