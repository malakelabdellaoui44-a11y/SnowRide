package snowride.model;

/** État de fonctionnement d'une piste ou d'une remontée. */
public enum Etat {
    OUVERT, FERME;

    /**
     * Convertit un texte en état.
     *
     * @param texte OUVERT ou FERME (insensible à la casse)
     * @return l'état correspondant
     * @throws DonneesInvalidesException si le texte est inconnu
     */
    public static Etat depuisTexte(String texte) throws DonneesInvalidesException {
        for (Etat e : values()) {
            if (e.name().equalsIgnoreCase(texte.trim())) {
                return e;
            }
        }
        throw new DonneesInvalidesException("État inconnu : '" + texte + "' (OUVERT ou FERME attendu)");
    }
}
