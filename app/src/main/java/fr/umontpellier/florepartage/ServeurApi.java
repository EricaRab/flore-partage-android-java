package fr.umontpellier.florepartage;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Échanges HTTP : aucune vue et aucune requête SQLite dans cette classe.
 * Les méthodes publiques suivent le contrat des routes ; les surcharges simples
 * sont documentées par leur variante principale et par le README du serveur.
 */
public final class ServeurApi {
    private final String adresse;

    public ServeurApi(String adresse) {
        this.adresse = ConfigurationServeur.normaliser(adresse);
    }

    public void testerConnexion() throws IOException, JSONException {
        JSONObject reponse = requete("GET", "/api/etat", null, null);
        if (!"flore-partage".equals(reponse.getString("service"))
                || reponse.getInt("versionApi") != 1
                || !"disponible".equals(reponse.getString("etat"))
                || reponse.getLong("nombreObservations") < 0) throw new JSONException("Service incompatible");
        try { UUID.fromString(reponse.getString("identifiant")); }
        catch (IllegalArgumentException erreur) { throw new JSONException("Identifiant de serveur invalide"); }
    }

    public SessionUtilisateur inscrire(String pseudo, String courriel, String motDePasse) throws IOException, JSONException {
        JSONObject donnees = new JSONObject().put("pseudo", pseudo).put("courriel", courriel).put("motDePasse", motDePasse);
        return SessionUtilisateur.depuisReponse(adresse, requete("POST", "/api/comptes", donnees, null));
    }

    public SessionUtilisateur connecter(String courriel, String motDePasse) throws IOException, JSONException {
        JSONObject donnees = new JSONObject().put("courriel", courriel).put("motDePasse", motDePasse);
        return SessionUtilisateur.depuisReponse(adresse, requete("POST", "/api/session", donnees, null));
    }

    public SessionUtilisateur verifierSession(SessionUtilisateur session) throws IOException, JSONException {
        return session.actualiserProfil(requete("GET", "/api/compte", null, session.getJeton()));
    }

    public void deconnecter(SessionUtilisateur session) throws IOException, JSONException {
        requete("DELETE", "/api/session", null, session.getJeton());
    }

    public ProfilPublic lireProfil(String id, SessionUtilisateur session) throws IOException, JSONException {
        return ProfilPublic.depuisJson(requete("GET", cheminCompte(id), null,
                session == null ? null : session.getJeton()));
    }

    public ProfilPublic suivre(String id, SessionUtilisateur session) throws IOException, JSONException {
        return ProfilPublic.depuisJson(requete("POST", cheminCompte(id) + "/suivre", null, session.getJeton()));
    }

    public ProfilPublic nePlusSuivre(String id, SessionUtilisateur session) throws IOException, JSONException {
        return ProfilPublic.depuisJson(requete("DELETE", cheminCompte(id) + "/suivre", null, session.getJeton()));
    }

    /** Annuaire des membres, filtré par pseudo quand un texte est fourni. */
    public java.util.List<ProfilPublic> chercherComptes(String recherche, SessionUtilisateur session)
            throws IOException, JSONException {
        String texte = recherche == null ? "" : recherche.trim();
        String chemin = "/api/comptes" + (texte.isEmpty() ? ""
                : "?recherche=" + java.net.URLEncoder.encode(texte, "UTF-8"));
        org.json.JSONArray tableau = requete("GET", chemin, null,
                session == null ? null : session.getJeton(), 256 * 1024).getJSONArray("comptes");
        java.util.ArrayList<ProfilPublic> liste = new java.util.ArrayList<>();
        for (int i = 0; i < tableau.length(); i++) liste.add(ProfilPublic.depuisJson(tableau.getJSONObject(i)));
        return liste;
    }

    public NotificationsRecues lireNotifications(SessionUtilisateur session) throws IOException, JSONException {
        return NotificationsRecues.depuisJson(requete("GET", "/api/notifications", null,
                session.getJeton(), 256 * 1024));
    }

    public void marquerNotificationsLues(SessionUtilisateur session) throws IOException, JSONException {
        requete("POST", "/api/notifications/lues", null, session.getJeton());
    }

    /** Enregistre le jeton FCM de cet appareil pour le compte connecté. */
    public void enregistrerJetonFcm(String token, SessionUtilisateur session) throws IOException, JSONException {
        requete("POST", "/api/fcm/jetons", new JSONObject().put("token", token), session.getJeton());
    }

    public JSONObject listerObservations(int page, long graine) throws IOException, JSONException {
        return listerObservations(page, graine, CriteresRecherche.aucun());
    }

    public JSONObject listerObservations(int page, long graine, CriteresRecherche criteres) throws IOException, JSONException {
        return requete("GET", "/api/observations?page=" + page + "&graine=" + graine + criteres.parametres(), null, null, 512 * 1024);
    }

    public ObservationPublique lireObservation(String id) throws IOException, JSONException {
        return lireObservation(id, null);
    }

    public ObservationPublique lireObservation(String id, SessionUtilisateur session) throws IOException, JSONException {
        return ObservationPublique.depuisJson(requete("GET", cheminObservation(id), null,
                session == null ? null : session.getJeton()));
    }

    public JSONObject lireLikes(String id) throws IOException, JSONException {
        return lireLikes(id, null);
    }

    public JSONObject lireLikes(String id, SessionUtilisateur session) throws IOException, JSONException {
        return requete("GET", cheminObservation(id) + "/likes", null,
                session == null ? null : session.getJeton());
    }

    public JSONObject aimer(String id, String appareil) throws IOException, JSONException {
        return aimer(id, appareil, null);
    }

    public JSONObject aimer(String id, String appareil, SessionUtilisateur session) throws IOException, JSONException {
        return requete("PUT", cheminObservation(id) + "/like", new JSONObject().put("appareil", appareil),
                session == null ? null : session.getJeton());
    }

    public JSONObject retirerAime(String id, String appareil) throws IOException, JSONException {
        return retirerAime(id, appareil, null);
    }

    public JSONObject retirerAime(String id, String appareil, SessionUtilisateur session) throws IOException, JSONException {
        return requete("DELETE", cheminObservation(id) + "/like?appareil="
                + java.net.URLEncoder.encode(appareil, "UTF-8"), null,
                session == null ? null : session.getJeton());
    }

    public void signaler(String id, String appareil, String motif) throws IOException, JSONException {
        signaler(id, appareil, motif, null);
    }

    public void signaler(String id, String appareil, String motif, SessionUtilisateur session) throws IOException, JSONException {
        requete("POST", cheminObservation(id) + "/signalements",
                new JSONObject().put("appareil", appareil).put("motif", motif),
                session == null ? null : session.getJeton());
    }

    public org.json.JSONArray lireCommentaires(String id) throws IOException, JSONException {
        return lireCommentaires(id, null);
    }

    public org.json.JSONArray lireCommentaires(String id, SessionUtilisateur session) throws IOException, JSONException {
        return requete("GET", cheminObservation(id) + "/commentaires", null,
                session == null ? null : session.getJeton()).getJSONArray("commentaires");
    }

    public org.json.JSONArray lireSimilaires(String id, SessionUtilisateur session) throws IOException, JSONException {
        if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Publication invalide");
        return requete("GET", cheminObservation(id) + "/similaires", null,
                session == null ? null : session.getJeton(), 512 * 1024).getJSONArray("similaires");
    }

    public void supprimerObservation(String id, SessionUtilisateur session) throws IOException, JSONException {
        requete("DELETE", cheminObservation(id), null, session.getJeton());
    }

    /**
     * Envoie une photo à l'identification Pl@ntNet et renvoie les candidats.
     */
    public org.json.JSONArray identifier(byte[] photo, SessionUtilisateur session) throws IOException, JSONException {
        String limite = "flore-" + UUID.randomUUID();
        byte[] debut = ("--" + limite + "\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] fin = ("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connexion = ouvrir("POST", "/api/identification", session.getJeton());
        try {
            connexion.setReadTimeout(60000);
            connexion.setDoOutput(true);
            connexion.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + limite);
            connexion.setFixedLengthStreamingMode(debut.length + photo.length + fin.length);
            try (java.io.OutputStream sortie = connexion.getOutputStream()) {
                sortie.write(debut); sortie.write(photo); sortie.write(fin);
            }
            verifierStatut(connexion);
            return new JSONObject(lireContenu(connexion.getInputStream(), 65536)).getJSONArray("candidats");
        } finally { connexion.disconnect(); }
    }

    public CommentairePublic ajouterCommentaire(String id, String texte, SessionUtilisateur session, String appareil)
            throws IOException, JSONException {
        org.json.JSONObject corps = new JSONObject().put("texte", texte).put("appareil", appareil);
        return CommentairePublic.depuisJson(requete("POST", cheminObservation(id) + "/commentaires",
                corps, session == null ? null : session.getJeton()));
    }

    /** Abonnement serveur aux nouvelles publications d'un lieu ou d'une plante. */
    public void enregistrerAbonnement(String lieu, String plante, SessionUtilisateur session)
            throws IOException, JSONException {
        requete("POST", "/api/notifications/abonnements",
                new JSONObject().put("lieu", lieu).put("plante", plante), session.getJeton());
    }

    public org.json.JSONArray lireCarte(CriteresRecherche criteres) throws IOException, JSONException {
        return requete("GET", "/api/carte?" + criteres.parametres().replaceFirst("^&", ""), null, null, 256 * 1024).getJSONArray("points");
    }

    public Itineraire calculerItineraire(double departLatitude, double departLongitude,
                                         double arriveeLatitude, double arriveeLongitude)
            throws IOException, JSONException {
        String chemin = "/api/itineraire?departLatitude=" + departLatitude
                + "&departLongitude=" + departLongitude
                + "&arriveeLatitude=" + arriveeLatitude
                + "&arriveeLongitude=" + arriveeLongitude;
        return Itineraire.depuisJson(requete("GET", chemin, null, null, 512 * 1024));
    }

    public JSONObject lireNouveautes(long depuis, String lieu) throws IOException, JSONException {
        return lireNouveautes(depuis, lieu, null, null);
    }

    public JSONObject lireNouveautes(long depuis, String lieu, SessionUtilisateur session) throws IOException, JSONException {
        return lireNouveautes(depuis, lieu, null, session);
    }

    public JSONObject lireNouveautes(long depuis, String lieu, String plante, SessionUtilisateur session)
            throws IOException, JSONException {
        String chemin = "/api/nouveautes?depuis=" + depuis;
        if (lieu != null && !lieu.trim().isEmpty()) {
            chemin += "&lieu=" + java.net.URLEncoder.encode(lieu.trim(), "UTF-8");
        }
        if (plante != null && !plante.trim().isEmpty()) {
            chemin += "&plante=" + java.net.URLEncoder.encode(plante.trim(), "UTF-8");
        }
        return requete("GET", chemin, null, session == null ? null : session.getJeton(), 512 * 1024);
    }

    public org.json.JSONArray listerGroupes(SessionUtilisateur session) throws IOException, JSONException {
        return requete("GET", "/api/groupes", null, session.getJeton(), 256 * 1024).getJSONArray("groupes");
    }

    public GroupePublic creerGroupe(String nom, SessionUtilisateur session) throws IOException, JSONException {
        return GroupePublic.depuisJson(requete("POST", "/api/groupes",
                new JSONObject().put("nom", nom), session.getJeton()));
    }

    public GroupePublic rejoindreGroupe(String id, SessionUtilisateur session) throws IOException, JSONException {
        if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Groupe invalide");
        return GroupePublic.depuisJson(requete("POST", "/api/groupes/" + id + "/membres", null, session.getJeton()));
    }

    public org.json.JSONArray listerPublicationsGroupe(String id, SessionUtilisateur session) throws IOException, JSONException {
        if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Groupe invalide");
        return requete("GET", "/api/groupes/" + id + "/observations", null, session.getJeton(), 512 * 1024)
                .getJSONArray("observations");
    }

    public JSONObject chercherBotanique(String nom) throws IOException, JSONException {
        return requete("GET", "/api/botanique?nom=" + java.net.URLEncoder.encode(nom, "UTF-8"), null, null);
    }

    public EspeceDeclaree associerEspece(String id, String identifiantGbif, SessionUtilisateur session) throws IOException, JSONException {
        return EspeceDeclaree.depuisJson(requete("PUT", cheminObservation(id) + "/espece",
                new JSONObject().put("identifiant", identifiantGbif), session.getJeton()));
    }
    public void retirerEspece(String id, SessionUtilisateur session) throws IOException, JSONException {
        requete("DELETE", cheminObservation(id) + "/espece", null, session.getJeton());
    }

    public byte[] lirePhoto(String id, boolean miniature) throws IOException, JSONException {
        return lirePhoto(id, miniature, null);
    }

    public byte[] lirePhoto(String id, boolean miniature, SessionUtilisateur session) throws IOException, JSONException {
        HttpURLConnection connexion = ouvrir("GET", cheminObservation(id) + (miniature ? "/miniature" : "/photo"),
                session == null ? null : session.getJeton());
        try {
            verifierStatut(connexion);
            if (connexion.getContentType() == null || !connexion.getContentType().startsWith("image/jpeg")) throw new IOException("Format d'image inattendu");
            return lireOctets(connexion.getInputStream(), 4 * 1024 * 1024);
        } finally { connexion.disconnect(); }
    }

    public byte[] lireAudio(String id) throws IOException, JSONException {
        return lireAudio(id, null);
    }

    public byte[] lireAudio(String id, SessionUtilisateur session) throws IOException, JSONException {
        HttpURLConnection connexion = ouvrir("GET", cheminObservation(id) + "/audio",
                session == null ? null : session.getJeton());
        try {
            verifierStatut(connexion);
            if (connexion.getContentType() == null || !connexion.getContentType().startsWith("audio/mp4"))
                throw new IOException("Format audio inattendu");
            return lireOctets(connexion.getInputStream(), 3 * 1024 * 1024);
        } finally { connexion.disconnect(); }
    }

    /**
     * Publie une observation en multipart ; l'UUID rend l'envoi idempotent.
     */
    public ObservationPublique publier(String id, InformationsObservation infos, byte[] photo,
                                       SessionUtilisateur session) throws IOException, JSONException {
        return publier(id, infos, photo, null, session);
    }

    public ObservationPublique publier(String id, InformationsObservation infos, byte[] photo,
                                       byte[] audio, SessionUtilisateur session) throws IOException, JSONException {
        return publier(id, infos, photo, audio, null, session);
    }

    public ObservationPublique publier(String id, InformationsObservation infos, byte[] photo,
                                       byte[] audio, String groupe, SessionUtilisateur session) throws IOException, JSONException {
        return publier(id, infos, photo, audio, groupe, session, false);
    }

    /**
     * Publie une observation en multipart ; l'UUID rend l'envoi idempotent.
     * Avec {@code brouillon}, elle reste privée et visible seulement par son auteur.
     */
    public ObservationPublique publier(String id, InformationsObservation infos, byte[] photo,
                                       byte[] audio, String groupe, SessionUtilisateur session,
                                       boolean brouillon) throws IOException, JSONException {
        String limite = "flore-" + UUID.randomUUID();
        byte[] debut = ("--" + limite + "\r\nContent-Disposition: form-data; name=\"donnees\"\r\n"
                + "Content-Type: application/json; charset=UTF-8\r\n\r\n" + ObservationPublique.informationsJson(infos)
                + "\r\n--" + limite + "\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"observation.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] groupeDebut = groupe == null ? new byte[0]
                : ("\r\n--" + limite + "\r\nContent-Disposition: form-data; name=\"groupe\"\r\n\r\n"
                + groupe).getBytes(StandardCharsets.UTF_8);
        byte[] brouillonDebut = brouillon
                ? ("\r\n--" + limite + "\r\nContent-Disposition: form-data; name=\"brouillon\"\r\n\r\ntrue")
                .getBytes(StandardCharsets.UTF_8) : new byte[0];
        byte[] audioDebut = audio == null || audio.length == 0 ? new byte[0]
                : ("\r\n--" + limite + "\r\nContent-Disposition: form-data; name=\"audio\"; filename=\"commentaire.m4a\"\r\n"
                + "Content-Type: audio/mp4\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] fin = ("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connexion = ouvrir("PUT", cheminObservation(id), session.getJeton());
        try {
            connexion.setReadTimeout(60000);
            connexion.setDoOutput(true);
            connexion.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + limite);
            int longueur = debut.length + photo.length + groupeDebut.length + brouillonDebut.length
                    + audioDebut.length + fin.length + (audio == null ? 0 : audio.length);
            connexion.setFixedLengthStreamingMode(longueur);
            try (java.io.OutputStream sortie = connexion.getOutputStream()) {
                sortie.write(debut); sortie.write(photo);
                if (groupe != null) sortie.write(groupeDebut);
                if (brouillon) sortie.write(brouillonDebut);
                if (audio != null && audio.length > 0) { sortie.write(audioDebut); sortie.write(audio); }
                sortie.write(fin);
            }
            verifierStatut(connexion);
            ObservationPublique reponse = ObservationPublique.depuisJson(new JSONObject(lireContenu(connexion.getInputStream(), 16384)));
            if (!id.equals(reponse.getId()) || !session.getId().equals(reponse.getAuteurId())) throw new JSONException("Publication inattendue");
            return reponse;
        } finally { connexion.disconnect(); }
    }

    /** Observations du compte connecté, brouillons compris. */
    public java.util.List<ObservationPublique> lireMesObservations(SessionUtilisateur session)
            throws IOException, JSONException {
        org.json.JSONArray tableau = requete("GET", "/api/mes-observations", null, session.getJeton(), 512 * 1024)
                .getJSONArray("observations");
        java.util.ArrayList<ObservationPublique> liste = new java.util.ArrayList<>();
        for (int i = 0; i < tableau.length(); i++) liste.add(ObservationPublique.depuisJson(tableau.getJSONObject(i)));
        return liste;
    }

    /** Publie un brouillon déjà stocké sur le serveur, sans renvoyer la photo. */
    public ObservationPublique publierBrouillon(String id, String groupe, SessionUtilisateur session)
            throws IOException, JSONException {
        String chemin = cheminObservation(id) + "/publier" + (groupe == null ? ""
                : "?groupe=" + java.net.URLEncoder.encode(groupe, "UTF-8"));
        ObservationPublique reponse = ObservationPublique.depuisJson(requete("POST", chemin, null, session.getJeton()));
        if (!id.equals(reponse.getId())) throw new JSONException("Publication inattendue");
        return reponse;
    }

    private String cheminObservation(String id) {
        if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Identifiant invalide");
        return "/api/observations/" + id;
    }

    private String cheminCompte(String id) {
        if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Compte invalide");
        return "/api/comptes/" + id;
    }

    private JSONObject requete(String methode, String chemin, JSONObject donnees, String jeton)
            throws IOException, JSONException {
        return requete(methode, chemin, donnees, jeton, 16384);
    }

    private HttpURLConnection ouvrir(String methode, String chemin, String jeton) throws IOException {
        URL url = new URL(adresse + chemin);
        HttpURLConnection connexion = (HttpURLConnection) url.openConnection();
        connexion.setRequestMethod(methode);
        connexion.setConnectTimeout(15000);
        connexion.setReadTimeout(60000);
        connexion.setInstanceFollowRedirects(false);
        connexion.setUseCaches(false);
        connexion.setRequestProperty("Accept", "application/json");
        if (jeton != null) connexion.setRequestProperty("Authorization", "Bearer " + jeton);
        return connexion;
    }

    private JSONObject requete(String methode, String chemin, JSONObject donnees, String jeton, int maximum)
            throws IOException, JSONException {
        HttpURLConnection connexion = ouvrir(methode, chemin, jeton);
        try {
            if (donnees != null) {
                byte[] contenu = donnees.toString().getBytes(StandardCharsets.UTF_8);
                connexion.setDoOutput(true);
                connexion.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connexion.setFixedLengthStreamingMode(contenu.length);
                try (java.io.OutputStream sortie = connexion.getOutputStream()) { sortie.write(contenu); }
            }
            verifierStatut(connexion);
            if (connexion.getResponseCode() == HttpURLConnection.HTTP_NO_CONTENT) return new JSONObject();
            return new JSONObject(lireContenu(connexion.getInputStream(), maximum));
        } finally { connexion.disconnect(); }
    }

    private void verifierStatut(HttpURLConnection connexion) throws IOException {
        int statut = connexion.getResponseCode();
        if (statut < 200 || statut >= 300) {
                String message = "Le serveur a refusé la demande.";
                try {
                    JSONObject erreur = new JSONObject(lireContenu(connexion.getErrorStream(), 16384));
                    String explication = erreur.optString("message", "");
                    if (!explication.isEmpty() && explication.length() <= 300) message = explication;
                } catch (JSONException erreur) {
                    // Le statut HTTP reste exploitable si un intermédiaire ne renvoie pas notre JSON.
                }
                throw new ErreurApi(statut, message);
        }
    }

    private String lireContenu(InputStream flux, int maximum) throws IOException {
        return new String(lireOctets(flux, maximum), StandardCharsets.UTF_8);
    }

    private byte[] lireOctets(InputStream flux, int maximum) throws IOException {
        if (flux == null) return new byte[0];
        ByteArrayOutputStream contenu = new ByteArrayOutputStream();
        try (InputStream entree = flux) {
            byte[] tampon = new byte[2048];
            int nombre;
            while ((nombre = entree.read(tampon)) != -1) {
                if (contenu.size() + nombre > maximum) throw new IOException("Réponse trop longue");
                contenu.write(tampon, 0, nombre);
            }
        }
        return contenu.toByteArray();
    }
}
