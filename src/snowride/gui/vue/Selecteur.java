package snowride.gui.vue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComponent;

import snowride.gui.rendu.Palette;

/**
 * Sélecteur à flèches « ‹ valeur › » : remplace la liste déroulante classique par un
 * composant plus compact et cohérent avec le reste de l'interface.
 *
 * @param <T> type des valeurs
 */
public class Selecteur<T> extends JComponent {
    private static final long serialVersionUID = 1L;
    private final List<T> valeurs = new ArrayList<>();
    private final java.util.function.Function<T, String> libelle;
    private int indice;
    private Consumer<T> ecouteur;
    private int survol; // -1 gauche, 1 droite

    /**
     * @param valeurs  valeurs possibles
     * @param libelle  texte affiché pour une valeur
     * @param ecouteur appelé à chaque changement
     */
    public Selecteur(List<T> valeurs, java.util.function.Function<T, String> libelle, Consumer<T> ecouteur) {
        this.valeurs.addAll(valeurs);
        this.libelle = libelle;
        this.ecouteur = ecouteur;
        setFont(Ui.police(13f, true));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (Selecteur.this.valeurs.isEmpty()) {
                    return;
                }
                int n = Selecteur.this.valeurs.size();
                if (e.getX() < getWidth() / 2) {
                    indice = (indice - 1 + n) % n;
                } else {
                    indice = (indice + 1) % n;
                }
                repaint();
                if (Selecteur.this.ecouteur != null) {
                    Selecteur.this.ecouteur.accept(valeurs.get(indice));
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                survol = 0;
                repaint();
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                survol = e.getX() < getWidth() / 2 ? -1 : 1;
                repaint();
            }
        });
    }

    /** Remplace la liste de valeurs (conserve la sélection si possible). */
    public void setValeurs(List<T> v) {
        T avant = get();
        valeurs.clear();
        valeurs.addAll(v);
        indice = Math.max(0, avant == null ? 0 : valeurs.indexOf(avant));
        repaint();
    }

    /** @return valeur sélectionnée (null si la liste est vide) */
    public T get() {
        return valeurs.isEmpty() ? null : valeurs.get(Math.min(indice, valeurs.size() - 1));
    }

    /** Sélectionne une valeur sans appeler l'écouteur. */
    public void set(T v) {
        int i = valeurs.indexOf(v);
        if (i >= 0) {
            indice = i;
            repaint();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 34);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 34);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        int w = getWidth();
        int h = getHeight();
        g.setColor(new Color(30, 52, 82));
        g.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 2, 14, 14));
        g.setColor(new Color(150, 200, 255, 50));
        g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 2, 14, 14));
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        String t = valeurs.isEmpty() ? "-" : libelle.apply(get());
        g.setColor(Palette.TEXTE);
        g.drawString(t, (w - fm.stringWidth(t)) / 2f, (h + fm.getAscent() - fm.getDescent()) / 2f - 1);
        g.setColor(survol < 0 ? Palette.GLACE : Palette.TEXTE_DOUX);
        g.drawString("‹", 11, (h + fm.getAscent() - fm.getDescent()) / 2f - 1);
        g.setColor(survol > 0 ? Palette.GLACE : Palette.TEXTE_DOUX);
        g.drawString("›", w - 18, (h + fm.getAscent() - fm.getDescent()) / 2f - 1);
        g.dispose();
    }
}
