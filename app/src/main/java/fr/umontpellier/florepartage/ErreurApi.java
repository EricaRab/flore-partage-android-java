package fr.umontpellier.florepartage;

import java.io.IOException;

/** Réponse de refus du serveur, distincte d'une absence de réseau. */
public class ErreurApi extends IOException {
    private final int statut;

    public ErreurApi(int statut, String message) {
        super(message);
        this.statut = statut;
    }

    public int getStatut() { return statut; }
}
