package snowride.controller;

import snowride.model.Domaine;
import snowride.model.Etat;
import snowride.model.Voie;

/**
 * Observateur des changements d'état d'un domaine (pattern Observer). Les vues (bornes
 * des usagers, écran du gestionnaire) s'abonnent pour être prévenues en « temps réel ».
 */
public interface ObservateurDomaine {
    /**
     * Appelée après chaque changement d'état d'une voie.
     *
     * @param d      domaine concerné
     * @param v      voie modifiée
     * @param ancien état précédent
     * @param auteur nom du gestionnaire à l'origine du changement
     */
    void etatModifie(Domaine d, Voie v, Etat ancien, String auteur);
}
