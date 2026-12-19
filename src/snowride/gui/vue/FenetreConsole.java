package snowride.gui.vue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import snowride.controller.ControleurDomaine;
import snowride.view.VueConsole;

/**
 * Fenêtre qui héberge le <b>mode console d'origine</b> ({@link VueConsole}) au sein de l'application graphique.
 * La console tourne sur le même {@link ControleurDomaine} : une voie fermée ici est immédiatement visible dans
 * la vue graphique, et réciproquement. L'entrée et la sortie standard de la console sont redirigées vers cette
 * fenêtre avec des flux « tuyau », sans modifier une seule ligne de la vue console.
 */
public final class FenetreConsole extends JFrame {
    private static final long serialVersionUID = 1L;

    private final JTextArea sortie = new JTextArea();
    private final JTextField saisie = new JTextField();
    private final PipedOutputStream versConsole = new PipedOutputStream();
    private final Runnable apresFermeture;

    /**
     * @param ctrl           contrôleur partagé avec la vue graphique
     * @param apresFermeture appelé (thread d'affichage) quand la console est terminée ou fermée
     */
    public FenetreConsole(ControleurDomaine ctrl, Runnable apresFermeture) {
        super("SnowRide — mode console");
        this.apresFermeture = apresFermeture;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        sortie.setEditable(false);
        sortie.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        sortie.setBackground(new Color(12, 20, 32));
        sortie.setForeground(new Color(214, 228, 244));
        sortie.setCaretColor(Color.WHITE);
        saisie.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        saisie.setBackground(new Color(22, 36, 56));
        saisie.setForeground(Color.WHITE);
        saisie.setCaretColor(Color.WHITE);
        add(new JScrollPane(sortie), BorderLayout.CENTER);
        add(saisie, BorderLayout.SOUTH);
        setSize(820, 600);
        setLocationRelativeTo(null);

        PipedInputStream entree;
        try {
            entree = new PipedInputStream(versConsole);
        } catch (IOException e) {
            throw new IllegalStateException("Console indisponible", e);
        }
        saisie.addActionListener(e -> {
            String ligne = saisie.getText();
            saisie.setText("");
            sortie.append(ligne + "\n");
            try {
                versConsole.write((ligne + "\n").getBytes(StandardCharsets.UTF_8));
                versConsole.flush();
            } catch (IOException ex) {
                sortie.append("[console terminée]\n");
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                try {
                    versConsole.close();
                } catch (IOException ex) {
                    // déjà fermé
                }
                SwingUtilities.invokeLater(FenetreConsole.this.apresFermeture);
            }
        });
        OutputStream versTexte = new OutputStream() {
            private final java.io.ByteArrayOutputStream tampon = new java.io.ByteArrayOutputStream();

            @Override
            public void write(int b) {
                tampon.write(b);
                if (b == '\n') {
                    vider();
                }
            }

            @Override
            public void flush() {
                vider();
            }

            private synchronized void vider() {
                String s = new String(tampon.toByteArray(), StandardCharsets.UTF_8);
                tampon.reset();
                if (!s.isEmpty()) {
                    SwingUtilities.invokeLater(() -> {
                        sortie.append(s);
                        sortie.setCaretPosition(sortie.getDocument().getLength());
                    });
                }
            }
        };
        PrintStream ps = new PrintStream(versTexte, true, StandardCharsets.UTF_8);
        Thread t = new Thread(() -> {
            try {
                new VueConsole(ctrl, new Scanner(entree, "UTF-8"), ps).lancer();
            } catch (RuntimeException e) {
                ps.println("[console interrompue : " + e + "]");
            }
            ps.println("\n[Console terminée — fermez cette fenêtre pour revenir à la vue graphique.]");
            ps.flush();
        }, "console-snowride");
        t.setDaemon(true);
        t.start();
        saisie.requestFocusInWindow();
    }
}
