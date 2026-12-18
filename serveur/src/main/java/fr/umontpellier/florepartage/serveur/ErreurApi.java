package fr.umontpellier.florepartage.serveur;

/**
 * Exception métier portant un statut HTTP et un message destiné au client.
 */
public class ErreurApi extends RuntimeException {
    private final int statut;

    public ErreurApi(int statut, String message) {
        super(message);
        this.statut = statut;
    }

    public int getStatut() { return statut; }
}
