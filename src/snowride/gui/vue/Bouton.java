package snowride.gui.vue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JComponent;
import javax.swing.Timer;

import snowride.gui.rendu.Palette;

/**
 * Bouton moderne : coins arrondis, dégradé, animation de survol (la couleur et un léger
 * soulèvement évoluent progressivement, pas de façon brusque).
 */
public class Bouton extends JComponent {
    private static final long serialVersionUID = 1L;

    /** Styles visuels. */
    public enum Style { PRIMAIRE, SECONDAIRE, DISCRET, DANGER, MENU }

    private String texte;
    private final Style style;
    private Runnable action;
    private double survol;
    private double appui;
    private boolean dedans;
    private boolean actif = true;
    private boolean selectionne;
    private final Timer anim;

    /**
     * @param texte  libellé
     * @param style  style
     * @param action action au clic
     */
    public Bouton(String texte, Style style, Runnable action) {
        this.texte = texte;
        this.style = style;
        this.action = action;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(Ui.police(style == Style.MENU ? 17f : 13f, true));
        setOpaque(false);
        anim = new Timer(15, e -> pas());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                dedans = true;
                anim.start();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                dedans = false;
                anim.start();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                appui = 1;
                anim.start();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                appui = 0;
                anim.start();
                if (actif && dedans && Bouton.this.action != null && e.getButton() == MouseEvent.BUTTON1) {
                    Bouton.this.action.run();
                }
            }
        });
    }

    private void pas() {
        double cible = dedans && actif ? 1 : 0;
        survol += (cible - survol) * 0.28;
        appui *= 0.7;
        if (Math.abs(cible - survol) < 0.01 && appui < 0.02) {
            survol = cible;
            appui = 0;
            anim.stop();
        }
        repaint();
    }

    /** Change le libellé. */
    public void setTexte(String t) {
        this.texte = t;
        revalidate();
        repaint();
    }

    /** Change l'action. */
    public void setAction(Runnable r) {
        this.action = r;
    }

    /** Active / désactive. */
    public void setActif(boolean a) {
        this.actif = a;
        setCursor(Cursor.getPredefinedCursor(a ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    /** Marque le bouton comme sélectionné (état « enfoncé » permanent). */
    public void setSelectionne(boolean s) {
        this.selectionne = s;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int h = style == Style.MENU ? 52 : 34;
        return new Dimension(fm.stringWidth(texte) + (style == Style.MENU ? 70 : 28), h);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Ui.lisser(g);
        int w = getWidth();
        int h = getHeight();
        double lev = survol * 2;
        Color haut;
        Color bas;
        Color txt = Palette.TEXTE;
        switch (style) {
            case PRIMAIRE:
                haut = Palette.melange(new Color(70, 175, 230), new Color(120, 210, 255), survol);
                bas = Palette.melange(new Color(40, 130, 200), new Color(70, 170, 235), survol);
                txt = new Color(6, 24, 44);
                break;
            case DANGER:
                haut = Palette.melange(new Color(210, 70, 80), new Color(240, 100, 105), survol);
                bas = Palette.melange(new Color(160, 40, 56), new Color(200, 66, 76), survol);
                break;
            case MENU:
                haut = Palette.melange(new Color(255, 255, 255, 34), new Color(255, 255, 255, 80), survol);
                bas = Palette.melange(new Color(120, 190, 255, 20), new Color(120, 200, 255, 70), survol);
                break;
            case DISCRET:
                haut = Palette.melange(new Color(255, 255, 255, 8), new Color(255, 255, 255, 40), survol);
                bas = haut;
                break;
            default:
                haut = Palette.melange(new Color(40, 66, 100), new Color(60, 96, 140), survol);
                bas = Palette.melange(new Color(28, 50, 80), new Color(44, 76, 116), survol);
        }
        if (selectionne) {
            haut = Palette.melange(haut, new Color(91, 192, 235), 0.55);
            bas = Palette.melange(bas, new Color(60, 150, 210), 0.55);
        }
        if (!actif) {
            haut = Palette.alpha(haut, 90);
            bas = Palette.alpha(bas, 90);
            txt = Palette.alpha(txt, 110);
        }
        double y0 = -lev * 0.5 + appui * 1.2;
        RoundRectangle2D.Double f = new RoundRectangle2D.Double(0.5, 1 + y0, w - 1, h - 3, style == Style.MENU ? 26 : 14, style == Style.MENU ? 26 : 14);
        if (style != Style.DISCRET && actif) {
            g.setColor(new Color(0, 0, 0, 55));
            g.fill(new RoundRectangle2D.Double(1, 3 + y0 + lev * 0.5, w - 2, h - 3, 16, 16));
        }
        g.setPaint(new GradientPaint(0, 0, haut, 0, h, bas));
        g.fill(f);
        if (style == Style.MENU || style == Style.SECONDAIRE || style == Style.DISCRET) {
            g.setColor(new Color(160, 210, 255, (int) (50 + 90 * survol)));
            g.draw(f);
        }
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(txt);
        g.drawString(texte, (w - fm.stringWidth(texte)) / 2f, (float) ((h + fm.getAscent() - fm.getDescent()) / 2.0 + y0));
        g.dispose();
    }
}
