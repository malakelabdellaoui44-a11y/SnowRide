package snowride.model;

/** Utilisateur de l'application (gestionnaire du domaine ou usager d'une borne). */
public class Utilisateur {
    private final String nom;
    private final Role role;

    /**
     * @param nom  nom affiché (ex. "Borne 1", "Marie")
     * @param role rôle de l'utilisateur
     */
    public Utilisateur(String nom, Role role) {
        this.nom = nom;
        this.role = role;
    }

    /** @return le nom de l'utilisateur */
    public String getNom() {
        return nom;
    }

    /** @return le rôle de l'utilisateur */
    public Role getRole() {
        return role;
    }

    /** @return true si l'utilisateur est gestionnaire */
    public boolean estGestionnaire() {
        return role == Role.GESTIONNAIRE;
    }

    @Override
    public String toString() {
        return nom + " (" + role.name().toLowerCase() + ")";
    }
}
