package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.JetonFcm;
import fr.umontpellier.florepartage.serveur.jpa.JetonFcmRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Association entre un compte et les jetons FCM de ses appareils. Un même
 * téléphone peut changer de compte : le jeton est alors réattribué.
 */
@Service
public class FcmService {
    private static final int LONGUEUR_MAX = 4096;
    private final JetonFcmRepository jetons;
    private final UtilisateurRepository utilisateurs;
    private final ComptesService comptes;

    public FcmService(JetonFcmRepository jetons, UtilisateurRepository utilisateurs, ComptesService comptes) {
        this.jetons = jetons;
        this.utilisateurs = utilisateurs;
        this.comptes = comptes;
    }

    /** Enregistre (ou remplace) le jeton de cet appareil pour le compte connecté. */
    @Transactional
    public void enregistrer(String autorisation, String tokenSaisi) {
        UUID utilisateurId = UUID.fromString(comptes.exigerCompte(autorisation).id());
        String token = tokenSaisi == null ? "" : tokenSaisi.trim();
        if (token.isEmpty() || token.length() > LONGUEUR_MAX) {
            throw new ErreurApi(400, "Jeton de notification invalide.");
        }
        Utilisateur utilisateur = utilisateurs.findById(utilisateurId)
                .orElseThrow(() -> new ErreurApi(401, "Compte introuvable. Reconnectez-vous."));
        JetonFcm existant = jetons.findByToken(token).orElse(null);
        if (existant == null) {
            jetons.save(new JetonFcm(utilisateur, token));
        } else if (existant.getUtilisateur() == null
                || !existant.getUtilisateur().getId().equals(utilisateurId)) {
            existant.setUtilisateur(utilisateur);
        }
    }

    /** Retire le jeton de cet appareil quand le compte se déconnecte. */
    @Transactional
    public void supprimer(String autorisation, String tokenSaisi) {
        UUID utilisateurId = UUID.fromString(comptes.exigerCompte(autorisation).id());
        String token = tokenSaisi == null ? "" : tokenSaisi.trim();
        if (token.isEmpty()) return;
        jetons.findByToken(token)
                .filter(jeton -> jeton.getUtilisateur() != null
                        && jeton.getUtilisateur().getId().equals(utilisateurId))
                .ifPresent(jetons::delete);
    }
}
