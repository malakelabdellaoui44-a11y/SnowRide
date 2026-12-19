package snowride.model;

/** Niveau de difficulté d'une piste (du plus facile au plus difficile). */
public enum Niveau {
    VERTE(1), BLEUE(2), ROUGE(3), NOIRE(4);

    private final int rang;

    Niveau(int rang) {
        this.rang = rang;
    }

    /** @return le rang de difficulté (1 = facile, 4 = très difficile) */
    public int getRang() {
        return rang;
    }

    /**
     * Convertit un texte en niveau.
     *
     * @param texte nom du niveau (insensible à la casse)
     * @return le niveau correspondant
     * @throws DonneesInvalidesException si le texte ne correspond à aucun niveau
     */
    public static Niveau depuisTexte(String texte) throws DonneesInvalidesException {
        for (Niveau n : values()) {
            if (n.name().equalsIgnoreCase(texte.trim())) {
                return n;
            }
        }
        throw new DonneesInvalidesException("Niveau de piste inconnu : '" + texte + "'");
    }
}
