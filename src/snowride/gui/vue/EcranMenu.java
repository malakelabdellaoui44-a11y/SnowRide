package snowride.gui.vue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

import javax.swing.JPanel;
import javax.swing.Timer;

import snowride.gui.rendu.Palette;

/** Menu principal : logo animé, boutons d'accès aux modes, choix du domaine et réglages. */
public final class EcranMenu extends JPanel {
    private static final long serialVersionUID = 1L;
    private final AppGraphique app;
    private final ScenePanel scene;
    private final Bouton[] boutons = new Bouton[8];
    private final Selecteur<String> domaines;
    private final Verre reglages;
    private double intro;
    private double t;
    private Runnable surSkieur = () -> { };
    private Runnable surGestionnaire = () -> { };
    private Runnable surPedago = () -> { };
    private Runnable surDemo = () -> { };
    private Runnable surConsole = () -> { };
    private Runnable surPlein = () -> { };
    private Runnable surCharger = () -> { };
    private final Timer animation;

    /**
     * @param app   état
     * @param scene scène
     */
    public EcranMenu(AppGraphique app, ScenePanel scene) {
        this.app = app;
        this.scene = scene;
        setOpaque(false);
        setLayout(null);
        String[] noms = {"Mode skieur", "Mode gestionnaire", "Visualisation des algorithmes", "Démo automatique",
            "Mode console", "Charger un domaine…", "Paramètres", "Quitter"};
        for (int i = 0; i < boutons.length; i++) {
            final int k = i;
            Bouton.Style st = i < 4 ? Bouton.Style.MENU : Bouton.Style.DISCRET;
            boutons[i] = new Bouton(noms[i], st, () -> declencher(k));
            add(boutons[i]);
        }
        domaines = new Selecteur<>(app.ctrl.nomsDomaines(), s -> s, nom -> {
            app.selectionner(nom);
            scene.domaineChange();
        });
        add(domaines);
        reglages = new Verre(22, 18);
        reglages.setLayout(new java.awt.BorderLayout());
        javax.swing.JPanel col = Ui.colonne();
        Ui.ajouter(col, Ui.label("Paramètres", 16f, true, Palette.TEXTE), 0);
        Ui.ajouter(col, new Interrupteur("Effets sonores", true, app.sons::setActif), 12);
        Ui.ajouter(col, new Interrupteur("Afficher les noms des points", true, b -> app.afficherNoms = b), 6);
        Ui.ajouter(col, new Interrupteur("Plein écran", false, b -> surPlein.run()), 6);
        Ui.ajouter(col, Ui.paragraphe("Molette : zoom · glisser : déplacer · clic : sélectionner · "
                + "Espace : pause · Échap : retour / arrêt de la démo · F11 : plein écran", 270, 12f, Palette.TEXTE_DOUX), 12);
        reglages.add(col);
        reglages.setVisible(false);
        add(reglages);
        animation = new Timer(16, e -> {
            t += 0.016;
            intro = Math.min(1, intro + 0.035);
            doLayout();
            repaint();
        });
        animation.start();
    }

    private void declencher(int i) {
        app.sons.jouer(Sons.Effet.CLIC);
        switch (i) {
            case 0:
                surSkieur.run();
                break;
            case 1:
                surGestionnaire.run();
                break;
            case 2:
                surPedago.run();
                break;
            case 3:
                surDemo.run();
                break;
            case 4:
                surConsole.run();
                break;
            case 5:
                surCharger.run();
                break;
            case 6:
                reglages.setVisible(!reglages.isVisible());
                break;
            default:
                System.exit(0);
        }
    }

    /** Branche les actions du menu. */
    public void actions(Runnable skieur, Runnable gestionnaire, Runnable pedago, Runnable demo, Runnable console,
                        Runnable plein, Runnable charger) {
        this.surSkieur = skieur;
        this.surGestionnaire = gestionnaire;
        this.surPedago = pedago;
        this.surDemo = demo;
        this.surConsole = console;
        this.surPlein = plein;
        this.surCharger = charger;
    }

    /** Rafraîchit la liste des domaines. */
    public void majDomaines() {
        domaines.setValeurs(app.ctrl.nomsDomaines());
        if (app.domaine() != null) {
            domaines.set(app.domaine().getNom());
        }
    }

    @Override
    public void setVisible(boolean v) {
        super.setVisible(v);
        if (v) {
            intro = 0;
            majDomaines();
        }
    }

    @Override
    public void doLayout() {
        int x0 = 56;
        int y = 250;
        for (int i = 0; i < 4; i++) {
            double d = Math.max(0, Math.min(1, intro * 1.6 - i * 0.18));
            double e = 1 - Math.pow(1 - d, 3);
            boutons[i].setBounds((int) (x0 - 80 * (1 - e)), y, 360, 52);
            boutons[i].setVisible(d > 0.02);
            y += 62;
        }
        y += 12;
        domaines.setBounds(x0, y, 360, 34);
        y += 46;
        boutons[4].setBounds(x0, y, 175, 34);
        boutons[5].setBounds(x0 + 185, y, 175, 34);
        y += 42;
        boutons[6].setBounds(x0, y, 175, 34);
        boutons[7].setBounds(x0 + 185, y, 175, 34);
        reglages.setBounds(x0, y + 46, 330, 235);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(480, 700);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        double fade = Math.min(1, intro * 2);
        // flocon animé
        double cx = 106;
        double cy = 120 + Math.sin(t * 1.2) * 4;
        AffineTransform sv = g.getTransform();
        g.translate(cx, cy);
        g.rotate(t * 0.25);
        g.setPaint(new java.awt.RadialGradientPaint(0, 0, 64, new float[] {0f, 1f},
                new Color[] {new Color(120, 210, 255, (int) (110 * fade)), new Color(120, 210, 255, 0)}));
        g.fillOval(-64, -64, 128, 128);
        g.setStroke(new java.awt.BasicStroke(4.2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        g.setColor(new Color(235, 248, 255, (int) (255 * fade)));
        for (int i = 0; i < 6; i++) {
            g.rotate(Math.PI / 3);
            g.draw(new Line2D.Double(0, 0, 0, -42));
            Path2D.Double br = new Path2D.Double();
            br.moveTo(-11, -26);
            br.lineTo(0, -35);
            br.lineTo(11, -26);
            g.draw(br);
            Path2D.Double br2 = new Path2D.Double();
            br2.moveTo(-7, -14);
            br2.lineTo(0, -20);
            br2.lineTo(7, -14);
            g.draw(br2);
        }
        g.setTransform(sv);
        // titre
        g.setFont(Ui.police(58f, true));
        g.setPaint(new GradientPaint(0, 90, new Color(255, 255, 255, (int) (255 * fade)), 0, 150,
                new Color(150, 215, 250, (int) (255 * fade))));
        g.drawString("SnowRide", 168, 134);
        g.setFont(Ui.police(13.5f, false));
        g.setColor(Palette.alpha(Palette.TEXTE_DOUX, (int) (255 * fade)));
        g.drawString("Gestion intelligente d'un domaine skiable", 172, 160);
        g.setColor(Palette.alpha(Palette.GLACE, (int) (255 * fade)));
        g.setFont(Ui.police(11.5f, true));
        g.drawString("THÉORIE DES GRAPHES  ·  ING2", 172, 182);
        g.setPaint(new GradientPaint(56, 0, Palette.alpha(Palette.GLACE, (int) (200 * fade)), 416, 0,
                Palette.alpha(Palette.GLACE, 0)));
        g.fillRect(56, 206, 360, 2);
        if (app.ctrl.nomsDomaines().isEmpty()) {
            g.setColor(Palette.ALERTE);
            g.setFont(Ui.police(13f, true));
            g.drawString("Aucun domaine chargé (dossier data introuvable).", 56, 700);
        }
        g.dispose();
    }
}
