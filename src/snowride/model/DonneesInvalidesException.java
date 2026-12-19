package snowride.model;

/**
 * Levée lorsqu'une donnée du domaine skiable est invalide ou incohérente
 * (fichier mal formé, identifiant inconnu, altitude incohérente, etc.).
 */
public class DonneesInvalidesException extends Exception {
    private static final long serialVersionUID = 1L;

    /**
     * @param message description de l'erreur
     */
    public DonneesInvalidesException(String message) {
        super(message);
    }
}
