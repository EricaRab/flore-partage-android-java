package fr.umontpellier.florepartage.serveur;

/** Espèce botanique associée à une observation. */
public record EspeceDeclaree(String identifiant, String nomScientifique, String identifiantGenre,
        String genre, String famille, String referentiel, long associeeLe, long consulteeLe) {
    static EspeceDeclaree depuis(FicheBotanique fiche, long date) {
        if (!"EXACT".equals(fiche.correspondance()) || !"SPECIES".equals(fiche.rangAccepte())
                || !"Plantae".equals(fiche.regne()))
            throw new ErreurApi(400, "Choisissez une espèce végétale précise dans GBIF, puis réessayez.");
        return new EspeceDeclaree(fiche.identifiantAccepte(), fiche.nomAccepte(), fiche.identifiantGenre(),
                fiche.genre(), fiche.famille(), fiche.referentiel(), date, fiche.consulteeLe());
    }
}
