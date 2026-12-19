package snowride.controller;

/** Levée lorsqu'un utilisateur tente une action réservée à un autre rôle. */
public class AccesRefuseException extends Exception {
    private static final long serialVersionUID = 1L;

    /** @param message explication du refus */
    public AccesRefuseException(String message) {
        super(message);
    }
}
