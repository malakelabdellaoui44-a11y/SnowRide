package snowride.gui.vue;

import snowride.gui.moteur.Monde;
import snowride.gui.rendu.RenduGraphe;
import snowride.gui.rendu.RenduStation;
import snowride.gui.rendu.RenduTerrain;
import snowride.model.Domaine;

/** Tout ce qui est calculé une fois pour un domaine : monde, images du relief, moteurs de rendu. */
public final class ContexteDomaine {
    /** Domaine métier. */
    public final Domaine domaine;
    /** Monde 3D. */
    public final Monde monde;
    /** Images du relief. */
    public final RenduTerrain terrain;
    /** Rendu isométrique. */
    public final RenduStation station;
    /** Rendu graphe. */
    public final RenduGraphe graphe;

    /** Construit le contexte (opération assez longue : à lancer hors du thread d'affichage). */
    public ContexteDomaine(Domaine d) {
        this.domaine = d;
        this.monde = new Monde(d);
        this.terrain = new RenduTerrain(monde);
        this.station = new RenduStation(monde, terrain);
        this.graphe = new RenduGraphe(monde);
    }
}
