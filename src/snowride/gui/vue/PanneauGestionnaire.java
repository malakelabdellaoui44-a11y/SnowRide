package snowride.gui.vue;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import snowride.algo.AnalyseFermeture;
import snowride.algo.Criteres;
import snowride.algo.Itineraire;
import snowride.controller.AccesRefuseException;
import snowride.controller.ControleurDomaine;
import snowride.gui.rendu.EtatVue;
import snowride.gui.rendu.Palette;
import snowride.model.DonneesInvalidesException;
import snowride.model.Etat;
import snowride.model.Piste;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Temps;
import snowride.model.Voie;

/**
 * Mode gestionnaire : tableau de bord de l'état du domaine, ouverture/fermeture des voies directement
 * sur la carte, <b>simulation d'une fermeture avant confirmation</b> (zones inaccessibles, points sans
 * retour, itinéraires types recalculés) et rapport de connexité. Toutes les valeurs affichées sont
 * calculées par les algorithmes du moteur sur l'état réel du domaine.
 */
public final class PanneauGestionnaire extends Verre implements Mode {
    private static final long serialVersionUID = 1L;
    private static final int LARGEUR = 396;
    /** Nombre maximal de sommets utilisés pour les trajets types (O(n²) calculs de plus court chemin). */
    private static final int MAX_POINTS_TRAJETS = 16;

    private final ScenePanel scene;
    private final AppGraphique app;
    private Voie selection;
    private Point base;
    private AnalyseFermeture.Impact impact;

    private final JLabel tableau = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel carteVoie = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel resultatSim = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel rapport = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel fermees = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final Selecteur<Voie> choixVoie = new Selecteur<>(new ArrayList<Voie>(), v -> v == null ? "—" : v.getId() + "  " + v.getNom(),
            v -> choisir(v));
    private final Selecteur<Point> choixBase = new Selecteur<>(new ArrayList<Point>(), p -> p == null ? "—" : "Référence : " + p.getNom(),
            p -> {
                base = p;
                annulerSimulation();
            });
    private final Bouton btnSimuler;
    private final Bouton btnConfirmer;
    private final Bouton btnAnnuler;
    private final Bouton btnBascule;

    /** @param scene scène à piloter */
    public PanneauGestionnaire(ScenePanel scene) {
        super(22, 18);
        this.scene = scene;
        this.app = scene.app();
        setLayout(new BorderLayout());
        JPanel col = Ui.colonne();
        Ui.ajouter(col, Ui.label("Mode gestionnaire", 20f, true, Palette.TEXTE), 0);
        Ui.ajouter(col, Ui.paragraphe("Cliquez sur une piste ou une remontée de la carte pour la sélectionner, "
                + "simulez sa fermeture, puis confirmez.", LARGEUR - 70, 12f, Palette.TEXTE_DOUX), 4);

        Ui.ajouter(col, Ui.section("État du domaine"), 14);
        Ui.ajouter(col, tableau, 0);
        Ui.ajouter(col, fermees, 6);

        Ui.ajouter(col, Ui.section("Voie sélectionnée"), 14);
        Ui.ajouter(col, choixVoie, 0);
        Ui.ajouter(col, carteVoie, 6);
        btnBascule = new Bouton("Fermer cette voie", Bouton.Style.DANGER, this::basculerEtat);
        btnSimuler = new Bouton("Simuler la fermeture", Bouton.Style.PRIMAIRE, this::simuler);
        Ui.ajouter(col, Ui.ligne(btnSimuler, btnBascule), 8);

        Ui.ajouter(col, Ui.section("Simulation d'impact"), 14);
        Ui.ajouter(col, choixBase, 0);
        Ui.ajouter(col, resultatSim, 6);
        btnConfirmer = new Bouton("Confirmer la fermeture", Bouton.Style.DANGER, this::confirmer);
        btnAnnuler = new Bouton("Annuler", Bouton.Style.SECONDAIRE, this::annulerSimulation);
        btnConfirmer.setVisible(false);
        btnAnnuler.setVisible(false);
        Ui.ajouter(col, Ui.ligne(btnConfirmer, btnAnnuler), 8);

        Ui.ajouter(col, Ui.section("Connexité"), 14);
        Ui.ajouter(col, new Bouton("Analyser la connexité", Bouton.Style.SECONDAIRE, this::analyserConnexite), 0);
        Ui.ajouter(col, rapport, 6);

        Ui.ajouter(col, Ui.section("Données"), 14);
        Ui.ajouter(col, Ui.ligne(
                new Bouton("Enregistrer", Bouton.Style.SECONDAIRE, this::sauvegarder),
                new Bouton("Tout rouvrir", Bouton.Style.DISCRET, this::toutRouvrir)), 0);
        add(Ui.defilant(col), BorderLayout.CENTER);

        app.ctrl.ajouterObservateur((d, v, ancien, auteur) -> javax.swing.SwingUtilities.invokeLater(this::actualiser));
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
        scene.barre().setTitre("Mode gestionnaire");
        scene.etat().afficherVoies = true;
        remplirChoix();
        actualiser();
    }

    @Override
    public void desactiver() {
        scene.etat().afficherVoies = false;
        annulerSimulation();
    }

    @Override
    public void domaineChange() {
        selection = null;
        impact = null;
        scene.etat().afficherVoies = true;
        remplirChoix();
        actualiser();
    }

    @Override
    public void espace() {
        // rien : pas d'animation propre à ce mode
    }

    @Override
    public void clic(Point p, Voie v) {
        if (v != null) {
            choisir(v);
            choixVoie.set(v);
        }
    }

    @Override
    public void mettreAJour(double dt) {
        scene.etat().voieSelectionnee = selection;
    }

    @Override
    public void peindre(Graphics2D g, int largeur, int hauteur) {
        // le rendu des zones et de la voie simulée est fait par RenduStation / RenduGraphe
    }

    // ------------------------------------------------------------------ logique

    private Criteres crit() {
        return Criteres.parDefaut();
    }

    private void remplirChoix() {
        if (app.domaine() == null) {
            return;
        }
        List<Voie> voies = new ArrayList<>(app.domaine().getVoies());
        voies.sort(Comparator.comparing(Voie::getId));
        choixVoie.setValeurs(voies);
        List<Point> pts = new ArrayList<>(app.domaine().getPoints());
        pts.sort(Comparator.comparingInt(Point::getAltitude).thenComparing(Point::getId));
        choixBase.setValeurs(pts);
        base = pts.isEmpty() ? null : pts.get(0);
        if (!voies.isEmpty()) {
            selection = voies.get(0);
        }
        choisir(selection);
    }

    /** @return le point le plus bas du domaine (la « vallée » : référence par défaut des retours) */
    private Point pointLePlusBas() {
        if (app.domaine() == null) {
            return null;
        }
        return app.domaine().getPoints().stream()
                .min(Comparator.comparingInt(Point::getAltitude).thenComparing(Point::getId)).orElse(null);
    }

    private void choisir(Voie v) {
        selection = v;
        scene.etat().voieSelectionnee = v;
        annulerSimulation();
        majCarte();
    }

    private void majCarte() {
        if (selection == null) {
            carteVoie.setText("<html><span style='color:#96b0c8'>Aucune voie sélectionnée.</span></html>");
            return;
        }
        Voie v = selection;
        String type = v instanceof Piste ? "Piste " + ((Piste) v).getNiveau().name().toLowerCase()
                : "Remontée (" + ((Remontee) v).getType().name().toLowerCase() + ")";
        String etat = v.estOuverte() ? "<b style='color:#58d68d'>ouverte</b>" : "<b style='color:#eb5757'>fermée</b>";
        carteVoie.setText("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'><b>" + v.getNom() + "</b> (" + v.getId() + ")<br>"
                + type + " · " + etat + "<br><span style='color:#96b0c8'>" + v.getDepart().getNom() + " → " + v.getArrivee().getNom()
                + " · " + Temps.format(v.getDureeTotale()) + "</span></div></html>");
        btnBascule.setTexte(v.estOuverte() ? "Fermer cette voie" : "Rouvrir cette voie");
        btnSimuler.setVisible(v.estOuverte());
        revalidate();
    }

    /** Recalcule le tableau de bord et la liste des voies fermées. */
    private void actualiser() {
        if (app.domaine() == null) {
            return;
        }
        int po = 0, pf = 0, ro = 0, rf = 0;
        List<Voie> closes = new ArrayList<>();
        for (Voie v : app.domaine().getVoies()) {
            if (v instanceof Piste) {
                if (v.estOuverte()) {
                    po++;
                } else {
                    pf++;
                }
            } else if (v.estOuverte()) {
                ro++;
            } else {
                rf++;
            }
            if (!v.estOuverte()) {
                closes.add(v);
            }
        }
        tableau.setText("<html><table cellspacing='0' cellpadding='2'>"
                + "<tr><td style='color:#96b0c8'>Pistes</td><td><b style='color:#58d68d'>" + po + " ouvertes</b></td><td><b style='color:"
                + (pf > 0 ? "#eb5757" : "#96b0c8") + "'>" + pf + " fermées</b></td></tr>"
                + "<tr><td style='color:#96b0c8'>Remontées</td><td><b style='color:#58d68d'>" + ro + " ouvertes</b></td><td><b style='color:"
                + (rf > 0 ? "#eb5757" : "#96b0c8") + "'>" + rf + " fermées</b></td></tr></table></html>");
        if (closes.isEmpty()) {
            fermees.setText("<html><span style='color:#96b0c8'>Toutes les voies sont ouvertes.</span></html>");
        } else {
            StringBuilder sb = new StringBuilder("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'><span style='color:#96b0c8'>FERMÉES</span><br>");
            for (Voie v : closes) {
                sb.append("● ").append(v.getId()).append(" ").append(v.getNom()).append("<br>");
            }
            fermees.setText(sb.append("</div></html>").toString());
        }
        majCarte();
        revalidate();
    }

    private void annulerSimulation() {
        impact = null;
        EtatVue e = scene.etat();
        e.fermetureSimulee = null;
        e.inaccessibles = java.util.Collections.emptySet();
        e.sansRetour = java.util.Collections.emptySet();
        resultatSim.setText("<html><span style='color:#96b0c8'>Choisissez une voie ouverte puis « Simuler la fermeture ».</span></html>");
        btnConfirmer.setVisible(false);
        btnAnnuler.setVisible(false);
        revalidate();
    }

    private void basculerEtat() {
        if (selection == null) {
            return;
        }
        if (selection.estOuverte()) {
            simuler();
        } else {
            changer(selection, Etat.OUVERT);
        }
    }

    /** Étudie la fermeture de la voie sélectionnée sans la fermer réellement. */
    private void simuler() {
        if (base == null) {
            base = pointLePlusBas();
        }
        if (selection == null || base == null) {
            return;
        }
        if (!selection.estOuverte()) {
            scene.notifier("Voie déjà fermée", selection.getNom() + " est déjà fermée.", Palette.ORANGE, 4);
            return;
        }
        try {
            impact = app.ctrl.analyserFermeture(app.gestionnaire, selection.getId(), base.getId());
        } catch (AccesRefuseException | DonneesInvalidesException ex) {
            scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
            return;
        }
        EtatVue e = scene.etat();
        e.fermetureSimulee = selection;
        e.inaccessibles = impact.inaccessibles;
        e.sansRetour = impact.sansRetour;
        String stats = statistiquesTrajets(selection);
        StringBuilder sb = new StringBuilder("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>");
        if (impact.sansConsequence()) {
            sb.append("<b style='color:#58d68d'>Aucune conséquence</b> sur l'accessibilité : tous les points restent atteignables "
                    + "et le nombre de composantes fortement connexes ne change pas (").append(impact.cfcAvant).append(").");
        } else {
            sb.append("<b style='color:#f2994a'>Fermer ").append(selection.getNom()).append(" aurait des conséquences :</b><br>");
            sb.append("● <b>").append(impact.inaccessibles.size()).append("</b> point(s) inaccessible(s) depuis ")
                    .append(base.getNom()).append(liste(impact.inaccessibles)).append("<br>");
            sb.append("● <b>").append(impact.sansRetour.size()).append("</b> point(s) sans retour possible vers ")
                    .append(base.getNom()).append(liste(impact.sansRetour)).append("<br>");
            sb.append("● Composantes fortement connexes : <b>").append(impact.cfcAvant).append(" → ").append(impact.cfcApres).append("</b>");
        }
        sb.append("<br><br>").append(stats).append("</div></html>");
        resultatSim.setText(sb.toString());
        btnConfirmer.setVisible(true);
        btnAnnuler.setVisible(true);
        app.sons.jouer(Sons.Effet.CALCUL);
        revalidate();
    }

    private static String liste(Set<Point> pts) {
        if (pts.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(" <span style='color:#96b0c8'>(");
        int i = 0;
        for (Point p : pts) {
            if (i++ == 4) {
                sb.append(", …");
                break;
            }
            sb.append(i > 1 ? ", " : "").append(p.getNom());
        }
        return sb.append(")</span>").toString();
    }

    /**
     * Recalcule réellement les plus courts chemins entre tous les couples de points (bornés) avec et sans la voie
     * fermée. L'état de la voie est restauré dans tous les cas.
     */
    private String statistiquesTrajets(Voie v) {
        List<Point> pts = new ArrayList<>(app.domaine().getPoints());
        pts.sort(Comparator.comparing(Point::getId));
        if (pts.size() > MAX_POINTS_TRAJETS) {
            pts = pts.subList(0, MAX_POINTS_TRAJETS);
        }
        int total = 0;
        List<Point[]> utilisent = new ArrayList<>();
        List<Integer> avant = new ArrayList<>();
        Criteres c = crit();
        for (Point s : pts) {
            for (Point t : pts) {
                if (s.equals(t)) {
                    continue;
                }
                try {
                    Itineraire it = app.ctrl.rechercherItineraire(s.getId(), t.getId(), c);
                    if (it == null) {
                        continue;
                    }
                    total++;
                    if (it.getVoies().contains(v)) {
                        utilisent.add(new Point[] {s, t});
                        avant.add((int) it.getDureeTotale());
                    }
                } catch (DonneesInvalidesException ex) {
                    // couple ignoré
                }
            }
        }
        int impossibles = 0;
        long surcout = 0;
        int rallonges = 0;
        Etat ancien = v.getEtat();
        v.setEtat(Etat.FERME);
        try {
            for (int i = 0; i < utilisent.size(); i++) {
                Point[] st = utilisent.get(i);
                try {
                    Itineraire it = app.ctrl.rechercherItineraire(st[0].getId(), st[1].getId(), c);
                    if (it == null) {
                        impossibles++;
                    } else {
                        rallonges++;
                        surcout += it.getDureeTotale() - avant.get(i);
                    }
                } catch (DonneesInvalidesException ex) {
                    impossibles++;
                }
            }
        } finally {
            v.setEtat(ancien);
        }
        if (utilisent.isEmpty()) {
            return "<span style='color:#96b0c8'>Itinéraires types : aucun des " + total
                    + " trajets optimaux entre points n'emprunte cette voie.</span>";
        }
        return "<span style='color:#96b0c8'>ITINÉRAIRES RECALCULÉS</span><br>● <b>" + utilisent.size() + "</b> trajet(s) sur " + total
                + " utilisent cette voie<br>● <b>" + rallonges + "</b> ont une alternative"
                + (rallonges > 0 ? " (en moyenne +" + Temps.format((double) surcout / rallonges) + ")" : "")
                + "<br>● <b style='color:" + (impossibles > 0 ? "#eb5757" : "#58d68d") + "'>" + impossibles
                + "</b> deviendraient impossibles";
    }

    private void confirmer() {
        if (impact == null || selection == null) {
            return;
        }
        Voie v = selection;
        AnalyseFermeture.Impact imp = impact;
        changer(v, Etat.FERME);
        scene.etat().fermetureSimulee = null;
        scene.etat().inaccessibles = imp.inaccessibles;
        scene.etat().sansRetour = imp.sansRetour;
        btnConfirmer.setVisible(false);
        btnAnnuler.setVisible(false);
        resultatSim.setText("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'><b style='color:#eb5757'>" + v.getNom()
                + " est fermée.</b><br><span style='color:#96b0c8'>Les zones touchées restent surlignées sur la carte.</span></div></html>");
        impact = null;
        majCarte();
    }

    private void changer(Voie v, Etat etat) {
        try {
            app.ctrl.changerEtat(app.gestionnaire, v.getId(), etat);
            app.sons.jouer(etat == Etat.FERME ? Sons.Effet.FERMETURE : Sons.Effet.OUVERTURE);
            scene.notifier(etat == Etat.FERME ? "Voie fermée" : "Voie rouverte", v.getNom() + " (" + v.getId() + ") est maintenant "
                    + (etat == Etat.FERME ? "fermée." : "ouverte."), etat == Etat.FERME ? Palette.ALERTE : Palette.OK, 5);
            if (etat == Etat.OUVERT) {
                scene.etat().inaccessibles = java.util.Collections.emptySet();
                scene.etat().sansRetour = java.util.Collections.emptySet();
            }
        } catch (AccesRefuseException | DonneesInvalidesException ex) {
            scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
        }
        actualiser();
    }

    private void toutRouvrir() {
        int n = 0;
        for (Voie v : new ArrayList<>(app.domaine().getVoies())) {
            if (!v.estOuverte()) {
                try {
                    app.ctrl.changerEtat(app.gestionnaire, v.getId(), Etat.OUVERT);
                    n++;
                } catch (AccesRefuseException | DonneesInvalidesException ex) {
                    scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
                }
            }
        }
        annulerSimulation();
        scene.notifier("Domaine rouvert", n + " voie(s) rouverte(s).", Palette.OK, 4);
        if (n > 0) {
            app.sons.jouer(Sons.Effet.OUVERTURE);
        }
        actualiser();
    }

    private void analyserConnexite() {
        try {
            ControleurDomaine.RapportConnexite r = app.ctrl.rapportConnexite(app.gestionnaire);
            StringBuilder sb = new StringBuilder("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>");
            sb.append("Faiblement connexe : <b style='color:").append(r.faiblementConnexe ? "#58d68d'>oui" : "#eb5757'>non")
                    .append("</b> (").append(r.composantes.size()).append(" composante").append(r.composantes.size() > 1 ? "s" : "")
                    .append(")<br>");
            sb.append("Fortement connexe : <b style='color:").append(r.fortementConnexe ? "#58d68d'>oui" : "#eb5757'>non")
                    .append("</b> (").append(r.cfc.size()).append(" CFC)<br>");
            if (!r.fortementConnexe) {
                sb.append("<span style='color:#96b0c8'>COMPOSANTES FORTEMENT CONNEXES</span><br>");
                int i = 1;
                for (List<Point> comp : r.cfc) {
                    sb.append(i++).append(". <b>").append(comp.size()).append("</b> point(s) : ");
                    int k = 0;
                    for (Point p : comp) {
                        if (k++ == 5) {
                            sb.append("…");
                            break;
                        }
                        sb.append(k > 1 ? ", " : "").append(p.getNom());
                    }
                    sb.append("<br>");
                }
            } else {
                sb.append("<span style='color:#96b0c8'>Depuis n'importe quel point on peut rejoindre tous les autres.</span>");
            }
            rapport.setText(sb.append("</div></html>").toString());
            revalidate();
            if (!r.fortementConnexe) {
                scene.etat().inaccessibles = java.util.Collections.emptySet();
            }
        } catch (AccesRefuseException ex) {
            scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
        }
    }

    private void sauvegarder() {
        try {
            app.ctrl.sauvegarder(app.gestionnaire);
            scene.notifier("Domaine enregistré", "L'état des voies a été écrit dans le fichier du domaine.", Palette.OK, 5);
        } catch (AccesRefuseException | java.io.IOException ex) {
            scene.notifier("Échec de l'enregistrement", String.valueOf(ex.getMessage()), Palette.ALERTE, 7);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LARGEUR, 600);
    }

    /** Sélection programmatique d'une voie (démo automatique). */
    public void selectionner(Voie v) {
        choixVoie.set(v);
        choisir(v);
    }

    /** Lance la simulation (démo automatique). */
    public void simulerMaintenant() {
        simuler();
    }

    /** Confirme la fermeture simulée (démo automatique). */
    public void confirmerMaintenant() {
        confirmer();
    }

    /** Annule la simulation (démo automatique). */
    public void annulerMaintenant() {
        annulerSimulation();
    }
}
