package snowride.model;

/** Type de remontée mécanique. */
public enum TypeRemontee {
    TAPIS, TELESKI, TELESIEGE, TELECABINE, TELEPHERIQUE;

    /**
     * Convertit un texte en type de remontée.
     *
     * @param texte nom du type (insensible à la casse)
     * @return le type correspondant
     * @throws DonneesInvalidesException si le texte est inconnu
     */
    public static TypeRemontee depuisTexte(String texte) throws DonneesInvalidesException {
        for (TypeRemontee t : values()) {
            if (t.name().equalsIgnoreCase(texte.trim())) {
                return t;
            }
        }
        throw new DonneesInvalidesException("Type de remontée inconnu : '" + texte + "'");
    }
}
