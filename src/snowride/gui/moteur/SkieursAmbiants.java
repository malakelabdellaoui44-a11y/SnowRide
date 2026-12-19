package snowride.gui.moteur;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import snowride.model.Domaine;
import snowride.model.Point;
import snowride.model.Remontee;
import snowride.model.Voie;

/**
 * Petits skieurs qui animent la station en permanence : chacun enchaîne descentes et
 * remontées en choisissant au hasard une voie <b>ouverte</b> au point où il se trouve. Si une
 * remontée se ferme, ses passagers restent figés ; si une piste se ferme, ceux qui sont déjà
 * dessus finissent leur descente. Logique pure (aucune dépendance Swing).
 */
public final class SkieursAmbiants {
    /** Un skieur d'ambiance. */
    public static final class Skieur {
        /** Voie actuellement suivie. */
        public Voie voie;
        /** Fraction parcourue (0..1). */
        public double f;
        /** Facteur de vitesse individuel. */
        public final double facteur;
        /** Indice de couleur de veste. */
        public final int couleur;
        /** Temps passé immobile (voie fermée). */
        double fige;

        Skieur(Voie voie, double facteur, int couleur) {
            this.voie = voie;
            this.facteur = facteur;
            this.couleur = couleur;
        }
    }

    private final Domaine domaine;
    private final Random rnd = new Random(11);
    private final List<Skieur> skieurs = new ArrayList<>();
    private final List<Point> points;

    /**
     * @param d  domaine
     * @param nb nombre de skieurs
     */
    public SkieursAmbiants(Domaine d, int nb) {
        this.domaine = d;
        this.points = new ArrayList<>(d.getPoints());
        for (int i = 0; i < nb; i++) {
            Skieur s = nouveau(i);
            if (s != null) {
                s.f = rnd.nextDouble();
                skieurs.add(s);
            }
        }
    }

    private Skieur nouveau(int couleur) {
        if (points.isEmpty()) {
            return null;
        }
        for (int essai = 0; essai < 20; essai++) {
            Point p = points.get(rnd.nextInt(points.size()));
            Voie v = choisir(p);
            if (v != null) {
                return new Skieur(v, 0.7 + rnd.nextDouble() * 0.7, couleur);
            }
        }
        return null;
    }

    private Voie choisir(Point p) {
        List<Voie> ouvertes = new ArrayList<>();
        for (Voie v : domaine.getSortantes(p)) {
            if (v.estOuverte()) {
                ouvertes.add(v);
            }
        }
        return ouvertes.isEmpty() ? null : ouvertes.get(rnd.nextInt(ouvertes.size()));
    }

    /** @return skieurs d'ambiance */
    public List<Skieur> getSkieurs() {
        return skieurs;
    }

    /** Fait avancer tous les skieurs de dt secondes réelles. */
    public void avancer(double dt) {
        for (Skieur s : skieurs) {
            boolean ferme = !s.voie.estOuverte();
            if (ferme && s.voie instanceof Remontee) {
                s.fige += dt;
                if (s.fige > 25) { // trop long : évacuation vers le départ
                    s.f = 0;
                    s.fige = 0;
                    Voie autre = choisir(s.voie.getDepart());
                    if (autre != null) {
                        s.voie = autre;
                    }
                }
                continue;
            }
            s.fige = 0;
            // durée d'animation d'une voie : proportionnelle à la durée réelle (60× accéléré)
            double duree = Math.max(4, s.voie.getDureeSecondes() / 50.0);
            if (s.voie instanceof Remontee) {
                duree = Math.max(5, s.voie.getDureeSecondes() / 40.0);
            }
            s.f += dt * s.facteur / duree;
            if (s.f >= 1) {
                Point arrivee = s.voie.getArrivee();
                Voie suivante = choisir(arrivee);
                if (suivante == null) {
                    Skieur n = nouveau(s.couleur);
                    if (n != null) {
                        s.voie = n.voie;
                    }
                } else {
                    s.voie = suivante;
                }
                s.f = 0;
            }
        }
    }
}
