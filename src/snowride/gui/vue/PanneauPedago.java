package snowride.gui.vue;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import snowride.algo.Criteres;
import snowride.algo.trace.EtapeAlgo;
import snowride.algo.trace.Trace;
import snowride.controller.AccesRefuseException;
import snowride.gui.rendu.EtatVue;
import snowride.gui.rendu.Palette;
import snowride.model.DonneesInvalidesException;
import snowride.model.Point;
import snowride.model.Voie;

/**
 * Mode pédagogique : exécute pas à pas les <b>vrais algorithmes</b> du moteur (Dijkstra, parcours en largeur,
 * forte connexité, impact d'une fermeture, parcours de glisse) à partir de leur {@link Trace} d'exécution, et les
 * anime sur la carte ou sur le graphe mathématique orienté pondéré. Aucune animation n'est simulée : chaque étape
 * affichée est un instantané de l'état interne de l'algorithme (sommet courant, ensembles, étiquettes, file...).
 */
public final class PanneauPedago extends Verre implements Mode {
    private static final long serialVersionUID = 1L;
    private static final int LARGEUR = 420;
    private static final List<String> ALGOS = List.of("Dijkstra (plus court chemin)", "Parcours en largeur — descendants",
            "Parcours en largeur — ascendants", "Forte connexité (CFC)", "Impact d'une fermeture", "Parcours de glisse");

    private final ScenePanel scene;
    private final AppGraphique app;
    private int algo;
    private Point source;
    private Point cible;
    private Voie voieFermee;
    private int nbDescentes = 2;
    private boolean retour = true;

    private Trace trace;
    private int index;
    private boolean lecture;
    private double accum;
    private double vitesse = 1.0;

    private final JLabel consigne = Ui.label("", 12f, false, Palette.TEXTE_DOUX);
    private final JLabel parametres = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel titreEtape = Ui.label("", 15f, true, Palette.TEXTE);
    private final JLabel explication = Ui.label("", 12.5f, false, Palette.TEXTE);
    private final JLabel pseudo = Ui.label("", 12f, false, Palette.TEXTE);
    private final JLabel structures = Ui.label("", 12f, false, Palette.TEXTE);
    private final JLabel tableau = Ui.label("", 11.5f, false, Palette.TEXTE);
    private final JLabel complexite = Ui.label("", 12f, false, Palette.TEXTE);
    private final JLabel compteur = Ui.label("", 12f, true, Palette.GLACE);
    private Bouton btnLecture;
    private Curseur curseur;
    private final JPanel optionsParcours = Ui.colonne();
    private boolean majCurseur;
    private Selecteur<String> selAlgo;

    /** @param scene scène à piloter */
    public PanneauPedago(ScenePanel scene) {
        super(22, 18);
        this.scene = scene;
        this.app = scene.app();
        setLayout(new BorderLayout());
        JPanel col = Ui.colonne();
        Ui.ajouter(col, Ui.label("Visualisation des algorithmes", 19f, true, Palette.TEXTE), 0);
        Ui.ajouter(col, Ui.paragraphe("Chaque étape affichée est un instantané réel de l'exécution de l'algorithme Java.",
                LARGEUR - 70, 12f, Palette.TEXTE_DOUX), 4);

        Ui.ajouter(col, Ui.section("Algorithme"), 12);
        selAlgo = new Selecteur<>(ALGOS, s -> s, s -> {
            algo = ALGOS.indexOf(s);
            optionsParcours.setVisible(algo == 5);
            reinitialiserTrace();
            majConsigne();
        });
        Ui.ajouter(col, selAlgo, 0);
        Ui.ajouter(col, consigne, 6);
        Ui.ajouter(col, parametres, 4);
        Selecteur<Integer> nb = new Selecteur<>(List.of(1, 2, 3, 4), i -> i + " descente" + (i > 1 ? "s" : "") + " minimum", i -> {
            nbDescentes = i;
            reinitialiserTrace();
        });
        nb.set(2);
        Ui.ajouter(optionsParcours, nb, 6);
        Ui.ajouter(optionsParcours, new Interrupteur("Revenir au point de départ", true, b -> retour = b), 6);
        optionsParcours.setVisible(false);
        Ui.ajouter(col, optionsParcours, 0);
        Ui.ajouter(col, new Bouton("Lancer l'algorithme", Bouton.Style.PRIMAIRE, this::lancer), 10);

        Ui.ajouter(col, Ui.section("Lecture"), 14);
        curseur = new Curseur(0, 1, 0, v -> {
            if (!majCurseur && trace != null) {
                lecture = false;
                btnLecture.setTexte("Lecture");
                aller((int) Math.round(v));
            }
        });
        Ui.ajouter(col, curseur, 0);
        Ui.ajouter(col, compteur, 4);
        btnLecture = new Bouton("Lecture", Bouton.Style.PRIMAIRE, this::espace);
        Ui.ajouter(col, Ui.ligne(
                new Bouton("Début", Bouton.Style.SECONDAIRE, () -> {
                    arreter();
                    aller(0);
                }),
                new Bouton("◂ Précédent", Bouton.Style.SECONDAIRE, () -> {
                    arreter();
                    aller(index - 1);
                }),
                btnLecture,
                new Bouton("Suivant ▸", Bouton.Style.SECONDAIRE, () -> {
                    arreter();
                    aller(index + 1);
                })), 8);
        Selecteur<Double> vit = new Selecteur<>(List.of(0.5, 1.0, 2.0, 4.0, 8.0, 16.0, 40.0),
                d -> "Vitesse : " + (d < 1 ? "×0,5" : "×" + d.intValue()) + " (" + Trace.fmt(d) + " étape/s)", d -> vitesse = d);
        vit.set(1.0);
        Ui.ajouter(col, vit, 8);

        Ui.ajouter(col, Ui.section("Étape en cours"), 14);
        Ui.ajouter(col, titreEtape, 0);
        Ui.ajouter(col, explication, 4);

        Ui.ajouter(col, Ui.section("Pseudo-code"), 14);
        Ui.ajouter(col, pseudo, 0);

        Ui.ajouter(col, Ui.section("Structures de l'algorithme"), 14);
        Ui.ajouter(col, structures, 0);
        Ui.ajouter(col, tableau, 6);

        Ui.ajouter(col, Ui.section("Complexité"), 14);
        Ui.ajouter(col, complexite, 0);
        add(Ui.defilant(col), BorderLayout.CENTER);
        majConsigne();
        vider();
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
        scene.barre().setTitre("Visualisation des algorithmes");
        defauts();
        scene.basculerVue(true);
        majConsigne();
    }

    @Override
    public void desactiver() {
        arreter();
    }

    @Override
    public void domaineChange() {
        trace = null;
        defauts();
        vider();
        majConsigne();
    }

    /** Valeurs par défaut cohérentes avec le domaine : source en bas, cible en haut. */
    private void defauts() {
        if (app.domaine() == null) {
            return;
        }
        List<Point> pts = new ArrayList<>(app.domaine().getPoints());
        pts.sort(Comparator.comparingInt(Point::getAltitude).thenComparing(Point::getId));
        if (pts.isEmpty()) {
            return;
        }
        if (source == null || app.domaine().getPoint(source.getId()) == null) {
            source = pts.get(0);
        }
        if (cible == null || app.domaine().getPoint(cible.getId()) == null) {
            cible = pts.get(pts.size() - 1);
        }
        if (voieFermee == null || app.domaine().getVoie(voieFermee.getId()) == null) {
            List<Voie> vs = new ArrayList<>(app.domaine().getVoies());
            vs.sort(Comparator.comparing(Voie::getId));
            voieFermee = vs.isEmpty() ? null : vs.get(0);
        }
    }

    @Override
    public void clic(Point p, Voie v) {
        EtatVue e = scene.etat();
        if (algo == 4 && v != null) {
            voieFermee = v;
            e.voieSelectionnee = v;
        } else if (p != null) {
            if (algo == 0 && source != null && cible != null && !flipCible) {
                source = p;
                flipCible = true;
            } else if (algo == 0) {
                cible = p;
                flipCible = false;
            } else {
                source = p;
            }
        } else {
            return;
        }
        reinitialiserTrace();
        majConsigne();
    }

    private boolean flipCible;

    @Override
    public void espace() {
        if (trace == null) {
            lancer();
            return;
        }
        if (index >= trace.getEtapes().size() - 1) {
            aller(0);
        }
        lecture = !lecture;
        btnLecture.setTexte(lecture ? "Pause" : "Lecture");
        app.sons.jouer(Sons.Effet.CLIC);
    }

    @Override
    public void mettreAJour(double dt) {
        EtatVue e = scene.etat();
        e.depart = source;
        e.arrivee = algo == 0 ? cible : null;
        if (algo == 4) {
            e.voieSelectionnee = voieFermee;
        }
        if (lecture && trace != null) {
            accum += dt * vitesse;
            while (accum >= 1 && lecture) {
                accum -= 1;
                if (index >= trace.getEtapes().size() - 1) {
                    arreter();
                    break;
                }
                aller(index + 1);
            }
        }
    }

    @Override
    public void peindre(Graphics2D g, int largeur, int hauteur) {
        // le rendu des étapes est fait par RenduStation / RenduGraphe via EtatVue.etapeAlgo
    }

    // ------------------------------------------------------------------ logique

    private void arreter() {
        lecture = false;
        btnLecture.setTexte("Lecture");
    }

    private void reinitialiserTrace() {
        arreter();
        trace = null;
        scene.etat().etapeAlgo = null;
        vider();
    }

    private void vider() {
        titreEtape.setText("Aucune exécution");
        explication.setText("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70)
                + "px;color:#96b0c8'>Réglez les paramètres puis lancez l'algorithme.</div></html>");
        pseudo.setText("");
        structures.setText("");
        tableau.setText("");
        complexite.setText("");
        compteur.setText("");
        majCurseur = true;
        curseur.setBornes(0, 1);
        curseur.setValeur(0);
        majCurseur = false;
    }

    private void majConsigne() {
        String c;
        String p;
        switch (algo) {
            case 0:
                c = "Cliquez un départ puis une arrivée sur la carte (ou le graphe).";
                p = nom(source) + " → " + nom(cible);
                break;
            case 1:
            case 2:
                c = "Cliquez le point source.";
                p = "Source : " + nom(source);
                break;
            case 3:
                c = "Aucun paramètre : on calcule toutes les composantes du domaine actuel.";
                p = "";
                break;
            case 4:
                c = "Cliquez la voie à fermer, puis choisissez la référence (le point le plus bas par défaut).";
                p = "Voie : " + (voieFermee == null ? "—" : voieFermee.getId() + " " + voieFermee.getNom()) + " · référence : "
                        + nom(source);
                break;
            default:
                c = "Cliquez le point de départ du parcours de glisse.";
                p = "Départ : " + nom(source);
        }
        consigne.setText("<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>" + c + "</div></html>");
        parametres.setText("<html><b>" + p + "</b></html>");
    }

    private static String nom(Point p) {
        return p == null ? "—" : p.getNom();
    }

    /** Exécute réellement l'algorithme choisi et prépare la lecture. */
    private void lancer() {
        if (app.domaine() == null || source == null) {
            return;
        }
        Criteres c = Criteres.parDefaut();
        try {
            switch (algo) {
                case 0:
                    trace = app.ctrl.tracerDijkstra(source.getId(), cible.getId(), c);
                    break;
                case 1:
                    trace = app.ctrl.tracerExploration(source.getId(), true, c);
                    break;
                case 2:
                    trace = app.ctrl.tracerExploration(source.getId(), false, c);
                    break;
                case 3:
                    trace = app.ctrl.tracerForteConnexite(c);
                    break;
                case 4:
                    if (voieFermee == null) {
                        return;
                    }
                    trace = app.ctrl.tracerFermeture(app.gestionnaire, voieFermee.getId(), source.getId(), c);
                    break;
                default:
                    trace = app.ctrl.tracerParcours(source.getId(), nbDescentes, retour, c);
            }
        } catch (DonneesInvalidesException | AccesRefuseException ex) {
            scene.notifier("Erreur", ex.getMessage(), Palette.ALERTE, 6);
            return;
        }
        if (trace.getEtapes().isEmpty()) {
            scene.notifier("Rien à animer", "L'algorithme n'a produit aucune étape.", Palette.ORANGE, 5);
            return;
        }
        if (trace.estTronquee()) {
            scene.notifier("Trace tronquée", "Seules les " + Trace.PLAFOND + " premières étapes sont conservées.", Palette.ORANGE, 6);
        }
        majCurseur = true;
        curseur.setBornes(0, Math.max(1, trace.getEtapes().size() - 1));
        majCurseur = false;
        app.sons.jouer(Sons.Effet.CALCUL);
        aller(0);
        lecture = true;
        accum = 0;
        btnLecture.setTexte("Pause");
    }

    private void aller(int i) {
        if (trace == null) {
            return;
        }
        int n = trace.getEtapes().size();
        index = Math.max(0, Math.min(n - 1, i));
        EtapeAlgo s = trace.getEtapes().get(index);
        scene.etat().etapeAlgo = s;
        majCurseur = true;
        curseur.setValeur(index);
        majCurseur = false;
        compteur.setText("Étape " + (index + 1) + " / " + n);
        titreEtape.setText(s.titre);
        String w = "<html><div style='width:" + Ui.largeurTexte(LARGEUR - 70) + "px'>";
        explication.setText(w + s.explication + "</div></html>");
        // pseudo-code avec ligne active surlignée
        List<String> code = trace.getPseudoCode();
        StringBuilder sb = new StringBuilder("<html><table cellspacing='0' cellpadding='2' width='" + (LARGEUR - 70) + "'>");
        for (int k = 0; k < code.size(); k++) {
            String ligne = code.get(k).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace(" ", "&nbsp;");
            boolean act = k == s.ligne;
            sb.append("<tr><td bgcolor='").append(act ? "#2b6cb0" : "#1a2a3f").append("'><font face='Monospaced' color='")
                    .append(act ? "#ffffff" : "#9fb4cc").append("'>").append(ligne).append("</font></td></tr>");
        }
        pseudo.setText(sb.append("</table></html>").toString());
        // structures : file, groupes, compteurs
        StringBuilder st = new StringBuilder(w);
        st.append("<b>Sommet courant :</b> ").append(s.courant == null ? "—" : s.courant.getNom()).append("<br>");
        if (s.arcActif != null) {
            st.append("<b>Arc examiné :</b> ").append(s.arcActif.getId()).append(" (").append(s.arcActif.getDepart().getNom())
                    .append(" → ").append(s.arcActif.getArrivee().getNom()).append(")<br>");
        }
        st.append("<b>").append(s.nomFile.isEmpty() ? "File" : s.nomFile).append(" :</b> ");
        if (s.file.isEmpty()) {
            st.append("<span style='color:#96b0c8'>vide</span>");
        } else {
            int k = 0;
            for (String f : s.file) {
                if (k++ == 8) {
                    st.append(" … (+").append(s.file.size() - 8).append(")");
                    break;
                }
                st.append(k > 1 ? " · " : "").append(f);
            }
        }
        st.append("<br><b>Traités :</b> ").append(s.traites.size()).append(" · <b>découverts :</b> ").append(s.decouverts.size());
        for (int k = 0; k < s.groupes.size(); k++) {
            st.append("<br><b>").append(k < s.nomsGroupes.size() ? s.nomsGroupes.get(k) : "Groupe " + (k + 1)).append(" :</b> ")
                    .append(s.groupes.get(k).size()).append(" sommet(s)");
        }
        if (!s.chemin.isEmpty()) {
            st.append("<br><b>Chemin :</b> ");
            int k = 0;
            for (Voie v : s.chemin) {
                st.append(k++ > 0 ? " → " : "").append(v.getId());
            }
        }
        structures.setText(st.append("</div></html>").toString());
        // tableau par sommet
        List<Point> pts = new ArrayList<>(app.domaine().getPoints());
        pts.sort(Comparator.comparing(Point::getId));
        StringBuilder tb = new StringBuilder("<html><table cellspacing='0' cellpadding='2'><tr><td><b>Sommet</b></td><td><b>État</b></td>"
                + "<td><b>Étiquette</b></td><td><b>Prédécesseur</b></td></tr>");
        int lignes = 0;
        for (Point p : pts) {
            if (lignes++ >= 26) {
                tb.append("<tr><td colspan='4'>…</td></tr>");
                break;
            }
            String etat;
            String col;
            if (p.equals(s.courant)) {
                etat = "courant";
                col = "#ffffff";
            } else if (s.traites.contains(p)) {
                etat = "traité";
                col = "#58d68d";
            } else if (s.decouverts.contains(p)) {
                etat = "découvert";
                col = "#f2994a";
            } else {
                etat = "non vu";
                col = "#7890a8";
            }
            String et = s.etiquettes.get(p);
            Voie pr = s.predecesseurs.get(p);
            tb.append("<tr><td><font color='").append(col).append("'>").append(p.getNom()).append("</font></td><td><font color='")
                    .append(col).append("'>").append(etat).append("</font></td><td>").append(et == null ? "∞" : et)
                    .append("</td><td>").append(pr == null ? "—" : pr.getId()).append("</td></tr>");
        }
        tableau.setText(tb.append("</table></html>").toString());
        complexite.setText(w + trace.getComplexite() + "</div></html>");
        revalidate();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LARGEUR, 600);
    }

    // ------------------------------------------------------------------ accès (démo automatique)

    /** Choisit l'algorithme et ses paramètres puis le lance (démo automatique). */
    public void lancerAlgo(int numero, Point s, Point t, Voie v) {
        selAlgo.set(ALGOS.get(numero)); // synchronise le sélecteur (réinitialise la trace)
        this.algo = numero;
        this.source = s;
        this.cible = t;
        if (v != null) {
            this.voieFermee = v;
        }
        optionsParcours.setVisible(algo == 5);
        majConsigne();
        lancer();
    }

    /** @return la trace en cours (ou null) */
    public Trace getTrace() {
        return trace;
    }

    /** @return numéro de l'étape affichée */
    public int getIndex() {
        return index;
    }
}
