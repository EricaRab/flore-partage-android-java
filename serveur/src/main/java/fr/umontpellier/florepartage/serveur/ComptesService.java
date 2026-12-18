package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.SessionConnexion;
import fr.umontpellier.florepartage.serveur.jpa.SessionConnexionRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

/**
 * Gestion des comptes, des mots de passe BCrypt et des sessions expirables.
 * Le stockage passe par JPA (PostgreSQL) : table users et sessions.
 */
@Service
public class ComptesService {
    private static final Duration DUREE_SESSION = Duration.ofHours(24);
    private final UtilisateurRepository utilisateurs;
    private final SessionConnexionRepository sessions;
    private final Clock horloge;
    private final BCryptPasswordEncoder motsDePasse = new BCryptPasswordEncoder(12);
    private final SecureRandom aleatoire = new SecureRandom();
    private final String comparaisonSansCompte;

    public ComptesService(UtilisateurRepository utilisateurs, SessionConnexionRepository sessions, Clock horloge) {
        this.utilisateurs = utilisateurs;
        this.sessions = sessions;
        this.horloge = horloge;
        comparaisonSansCompte = motsDePasse.encode(UUID.randomUUID().toString());
    }

    /**
     * Crée un compte, hache le mot de passe et ouvre une première session.
     */
    @Transactional
    public SessionCompte inscrire(String pseudoSaisi, String courrielSaisi, String motDePasse) {
        String pseudo = pseudoSaisi == null ? "" : pseudoSaisi.trim();
        if (pseudo.isEmpty() || pseudo.length() > 50) {
            throw new ErreurApi(400, "Le pseudo doit contenir entre 1 et 50 caractères.");
        }
        String courriel = normaliserCourriel(courrielSaisi);
        verifierMotDePasse(motDePasse);
        if (utilisateurs.existsByEmail(courriel)) {
            throw new ErreurApi(409, "Un compte utilise déjà ce courriel.");
        }
        String empreinte = motsDePasse.encode(motDePasse);
        Utilisateur compte = utilisateurs.save(new Utilisateur(pseudo, courriel, empreinte));
        return creerSession(compte);
    }

    @Transactional
    public SessionCompte connecter(String courrielSaisi, String motDePasse) {
        String courriel = normaliserCourriel(courrielSaisi);
        verifierMotDePasse(motDePasse);
        Utilisateur compte = utilisateurs.findByEmail(courriel).orElse(null);
        // Un compte inconnu passe aussi par BCrypt, avec le même message de refus.
        boolean valide = motsDePasse.matches(motDePasse,
                compte == null ? comparaisonSansCompte : compte.getPasswordHash());
        if (compte == null || !valide) {
            throw new ErreurApi(401, "Courriel ou mot de passe incorrect.");
        }
        return creerSession(compte);
    }

    @Transactional(readOnly = true)
    public ProfilCompte exigerCompte(String autorisation) {
        SessionConnexion session = sessionValide(autorisation);
        Utilisateur compte = session.getUtilisateur();
        return profil(compte);
    }

    /**
     * Identifiant du compte connecté, ou {@code null} si aucune autorisation n'est fournie.
     * Une autorisation présente mais invalide lève toujours 401.
     */
    @Transactional(readOnly = true)
    public UUID compteEventuel(String autorisation) {
        if (autorisation == null || autorisation.isBlank()) return null;
        return UUID.fromString(exigerCompte(autorisation).id());
    }

    @Transactional
    public void deconnecter(String autorisation) {
        SessionConnexion session = sessionValide(autorisation);
        sessions.delete(session);
    }

    private SessionCompte creerSession(Utilisateur compte) {
        byte[] octets = new byte[32];
        aleatoire.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        Instant expiration = horloge.instant().plus(DUREE_SESSION);
        sessions.save(new SessionConnexion(empreinteJeton(jeton), compte, expiration));
        return new SessionCompte(jeton, expiration.toEpochMilli(), profil(compte));
    }

    private SessionConnexion sessionValide(String autorisation) {
        if (autorisation == null || !autorisation.matches("Bearer [A-Za-z0-9_-]{43}")) {
            throw new ErreurApi(401, "Session absente ou expirée. Reconnectez-vous.");
        }
        String empreinte = empreinteJeton(autorisation.substring(7));
        SessionConnexion session = sessions.findById(empreinte).orElse(null);
        if (session == null || !session.getExpiresAt().isAfter(horloge.instant())) {
            throw new ErreurApi(401, "Session absente ou expirée. Reconnectez-vous.");
        }
        return session;
    }

    private ProfilCompte profil(Utilisateur compte) {
        return new ProfilCompte(compte.getId().toString(), compte.getPseudo(), compte.getEmail());
    }

    private String normaliserCourriel(String valeur) {
        String courriel = valeur == null ? "" : valeur.trim().toLowerCase(Locale.ROOT);
        if (courriel.length() > 254 || !courriel.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ErreurApi(400, "Indiquez un courriel valide.");
        }
        return courriel;
    }

    private void verifierMotDePasse(String motDePasse) {
        if (motDePasse == null || motDePasse.codePointCount(0, motDePasse.length()) < 8) {
            throw new ErreurApi(400, "Le mot de passe doit contenir au moins 8 caractères.");
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ErreurApi(400, "Le mot de passe est trop long. Raccourcissez-le.");
        }
    }

    private String empreinteJeton(String jeton) {
        try {
            byte[] empreinte = MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(empreinte);
        } catch (NoSuchAlgorithmException erreur) {
            throw new IllegalStateException("SHA-256 indisponible", erreur);
        }
    }
}
