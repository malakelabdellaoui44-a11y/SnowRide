package snowride.gui.vue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicScrollBarUI;

import snowride.gui.rendu.Palette;

/** Boîte à outils d'interface : polices, étiquettes et colonnes de composants au style SnowRide. */
public final class Ui {
    private static String famille;

    private Ui() {
    }

    /** @return la famille de police choisie (première disponible parmi une liste moderne) */
    public static synchronized String famille() {
        if (famille == null) {
            Set<String> dispo = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
            famille = "SansSerif";
            for (String f : new String[] {"Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Roboto", "Open Sans", "DejaVu Sans"}) {
                if (dispo.contains(f)) {
                    famille = f;
                    break;
                }
            }
        }
        return famille;
    }

    /**
     * @param taille taille en points
     * @param gras   true pour du gras
     * @return police
     */
    public static Font police(float taille, boolean gras) {
        return new Font(famille(), gras ? Font.BOLD : Font.PLAIN, 12).deriveFont(taille);
    }

    /** Active l'anticrénelage. */
    public static void lisser(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** Étiquette stylée. */
    public static JLabel label(String texte, float taille, boolean gras, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(police(taille, gras));
        l.setForeground(couleur);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** Titre de section. */
    public static JLabel section(String texte) {
        JLabel l = label(texte.toUpperCase(), 10.5f, true, Palette.TEXTE_DOUX);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        return l;
    }

    /**
     * Largeur CSS à demander au rendu HTML de Swing : celui-ci mesure les « px » avec la résolution de l'écran,
     * ce qui élargit les paragraphes ; une marge de 10 % évite tout débordement à droite, quel que soit l'écran.
     */
    public static int largeurTexte(int largeur) {
        return (int) Math.round(largeur * 0.9);
    }

    /** Texte multiligne (HTML) à largeur fixe. */
    public static JLabel paragraphe(String html, int largeur, float taille, Color c) {
        JLabel l = label("<html><div style='width:" + largeurTexte(largeur) + "px'>" + html + "</div>", taille, false, c);
        return l;
    }

    /** Colonne verticale transparente. */
    public static JPanel colonne() {
        JPanel p = new ColonneDefilable();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    /** Ajoute un composant avec un espacement au-dessus. */
    public static void ajouter(JPanel colonne, JComponent c, int espaceAvant) {
        if (espaceAvant > 0) {
            colonne.add(Box.createRigidArea(new Dimension(0, espaceAvant)));
        }
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        colonne.add(c);
    }

    /** Ligne horizontale transparente (composants côte à côte). */
    public static JPanel ligne(JComponent... composants) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int i = 0; i < composants.length; i++) {
            if (i > 0) {
                p.add(Box.createRigidArea(new Dimension(8, 0)));
            }
            p.add(composants[i]);
        }
        return p;
    }

    /** Zone défilante transparente avec barre fine. */
    public static JScrollPane defilant(JComponent contenu) {
        JScrollPane sp = new JScrollPane(contenu, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUI(new BarreFine());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 8));
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        return sp;
    }

    /** Barre de défilement fine et discrète. */
    private static final class BarreFine extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = new Color(120, 160, 200, 120);
            trackColor = new Color(0, 0, 0, 0);
        }

        @Override
        protected javax.swing.JButton createDecreaseButton(int orientation) {
            return zero();
        }

        @Override
        protected javax.swing.JButton createIncreaseButton(int orientation) {
            return zero();
        }

        private javax.swing.JButton zero() {
            javax.swing.JButton b = new javax.swing.JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintThumb(java.awt.Graphics g0, JComponent c, java.awt.Rectangle r) {
            Graphics2D g = (Graphics2D) g0.create();
            lisser(g);
            g.setColor(thumbColor);
            g.fillRoundRect(r.x + 1, r.y, r.width - 2, r.height, 6, 6);
            g.dispose();
        }

        @Override
        protected void paintTrack(java.awt.Graphics g, JComponent c, java.awt.Rectangle r) {
        }
    }

    /** Colonne qui épouse la largeur de la zone défilante (le contenu ne déborde jamais à droite). */
    private static final class ColonneDefilable extends JPanel implements javax.swing.Scrollable {
        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
            return Math.max(40, r.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
