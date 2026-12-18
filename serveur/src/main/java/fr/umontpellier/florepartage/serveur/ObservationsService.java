package fr.umontpellier.florepartage.serveur;

import fr.umontpellier.florepartage.serveur.jpa.Groupe;
import fr.umontpellier.florepartage.serveur.jpa.GroupeRepository;
import fr.umontpellier.florepartage.serveur.jpa.Observation;
import fr.umontpellier.florepartage.serveur.jpa.ObservationRepository;
import fr.umontpellier.florepartage.serveur.jpa.Utilisateur;
import fr.umontpellier.florepartage.serveur.jpa.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cœur métier des observations : validation, idempotence, publication, filtres,
 * carte, similarité et suppression. Le stockage passe par JPA (PostgreSQL).
 */
@Service
public class ObservationsService {
    private static final int TAILLE_PAGE = 20;
    private final ObservationRepository observations;
    private final UtilisateurRepository utilisateurs;
    private final GroupeRepository groupesRepo;
    private final ComptesService comptes;
    private final PhotosServeur photos;
    private final AudiosServeur audios;
    private final GroupesService groupes;
    private final NotificationsService notifications;
    private final Clock horloge;
    public record Publication(ObservationPublique observation, boolean creee) { }

    public ObservationsService(ObservationRepository observations, UtilisateurRepository utilisateurs,
                               GroupeRepository groupesRepo, ComptesService comptes, PhotosServeur photos,
                               AudiosServeur audios, GroupesService groupes, NotificationsService notifications,
                               Clock horloge) {
        this.observations = observations;
        this.utilisateurs = utilisateurs;
        this.groupesRepo = groupesRepo;
        this.comptes = comptes;
        this.photos = photos;
        this.audios = audios;
        this.groupes = groupes;
        this.notifications = notifications;
        this.horloge = horloge;
    }

    @Transactional
    public Publication publier(String autorisation, String idSaisi, DemandeObservation saisie, byte[] image) {
        return publier(autorisation, idSaisi, saisie, image, null, null);
    }

    @Transactional
    public Publication publier(String autorisation, String idSaisi, DemandeObservation saisie,
                               byte[] image, byte[] audio) {
        return publier(autorisation, idSaisi, saisie, image, audio, null);
    }

    @Transactional
    public Publication publier(String autorisation, String idSaisi, DemandeObservation saisie,
                               byte[] image, byte[] audio, String groupeId) {
        return publier(autorisation, idSaisi, saisie, image, audio, groupeId, false);
    }

    /**
     * Enregistre un brouillon ({@code brouillon = true}) ou publie une observation.
     * Republier un brouillon existant le rend public sans créer de doublon.
     */
    @Transactional
    public Publication publier(String autorisation, String idSaisi, DemandeObservation saisie,
                               byte[] image, byte[] audio, String groupeId, boolean brouillon) {
        ProfilCompte auteur = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        DemandeObservation infos = valider(saisie);
        if (groupeId != null) groupes.exigerMembreCompte(groupeId, auteur.id());
        if (image.length > PhotosServeur.MAX_OCTETS) throw new ErreurApi(413, "La photo dépasse la taille autorisée (4 Mo).");
        if (audio != null && audio.length > 0) audios.verifier(audio);
        else audio = null;
        String empreinte = empreinte(image), empreinteAudio = audio == null ? null : empreinte(audio);
        synchronized (this) {
            byte[] audioFinal = audio;
            String empreinteAudioFinale = empreinteAudio;
            Observation existante = observations.findById(id).orElse(null);
            if (existante != null) {
                return completerOuRenvoyer(existante, auteur, infos, empreinte, audioFinal,
                        empreinteAudioFinale, groupeId, brouillon);
            }
            boolean fichiersCommences = false;
            try {
                PhotosServeur.Images images = photos.preparer(image);
                fichiersCommences = true;
                photos.enregistrer(id.toString(), images);
                if (audioFinal != null) audios.enregistrer(id.toString(), audioFinal);
                Utilisateur auteurEntite = utilisateurs.getReferenceById(UUID.fromString(auteur.id()));
                Observation nouvelle = new Observation(id, auteurEntite, infos.nomPlante());
                nouvelle.setLocation(infos.lieu());
                nouvelle.setDescription(infos.description());
                nouvelle.setDateStart(LocalDate.parse(infos.dateDebut()));
                nouvelle.setDateEnd(LocalDate.parse(infos.dateFin()));
                nouvelle.setLatitude(infos.latitude());
                nouvelle.setLongitude(infos.longitude());
                nouvelle.setApproximate(infos.lieuApproximatif());
                nouvelle.setAccessNotes(infos.indicationsAcces());
                nouvelle.setAudioUrl(audioFinal == null ? null : "true");
                nouvelle.setEmpreinteEnvoi(empreinte);
                nouvelle.setEmpreinteAudio(empreinteAudioFinale);
                if (groupeId != null) nouvelle.setGroup(groupesRepo.getReferenceById(UUID.fromString(groupeId)));
                nouvelle.setVisibility(brouillon ? "private" : groupeId == null ? "public" : "group");
                if (!brouillon) nouvelle.setPublishedAt(horloge.instant());
                Observation sauvegardee = observations.save(nouvelle);
                if (!brouillon) notifications.annoncerPublication(sauvegardee);
                return new Publication(MapperObservations.publique(sauvegardee), true);
            } catch (IOException | RuntimeException erreur) {
                if (fichiersCommences) {
                    try { photos.retirer(id.toString()); }
                    catch (IOException nettoyage) { erreur.addSuppressed(nettoyage); }
                    try { audios.retirer(id.toString()); }
                    catch (IOException nettoyage) { erreur.addSuppressed(nettoyage); }
                }
                if (erreur instanceof ErreurApi metier) throw metier;
                throw new ErreurApi(503, "La publication n’a pas pu être enregistrée. Réessayez.");
            }
        }
    }

    /**
     * Réponse à un renvoi du même UUID : soit c'est le même contenu (idempotence),
     * soit c'est la publication d'un brouillon existant.
     */
    private Publication completerOuRenvoyer(Observation existante, ProfilCompte auteur,
                                            DemandeObservation infos, String empreinte, byte[] audio,
                                            String empreinteAudio, String groupeId, boolean brouillon) {
        ObservationPublique precedente = MapperObservations.publique(existante);
        boolean privee = precedente.brouillon();
        if (!precedente.auteurId().equals(auteur.id())
                || !precedente.informations().equals(infos)
                || !java.util.Objects.equals(existante.getEmpreinteEnvoi(), empreinte)) {
            throw new ErreurApi(409, "Cet identifiant correspond déjà à une autre publication.");
        }
        String groupeExistant = precedente.groupe() == null ? null : precedente.groupe().id();
        if (!privee && !java.util.Objects.equals(groupeExistant, groupeId)) {
            throw new ErreurApi(409, "Cet identifiant correspond déjà à une autre publication.");
        }
        if (precedente.audio() != (audio != null)
                && !(privee && !precedente.audio() && audio != null)) {
            throw new ErreurApi(409, "Cet identifiant correspond déjà à une autre publication.");
        }
        if (audio != null && existante.getEmpreinteAudio() != null
                && !empreinteAudio.equals(existante.getEmpreinteAudio())) {
            throw new ErreurApi(409, "Cet identifiant correspond déjà à une autre publication.");
        }
        if (!privee) return new Publication(precedente, false);
        try {
            if (audio != null && existante.getEmpreinteAudio() == null) {
                audios.enregistrer(existante.getId().toString(), audio);
                existante.setAudioUrl("true");
                existante.setEmpreinteAudio(empreinteAudio);
            }
        } catch (IOException erreur) {
            throw new ErreurApi(503, "La publication n’a pas pu être enregistrée. Réessayez.");
        }
        if (!brouillon) {
            if (groupeId != null) existante.setGroup(groupesRepo.getReferenceById(UUID.fromString(groupeId)));
            existante.setVisibility(groupeId == null ? "public" : "group");
            existante.setPublishedAt(horloge.instant());
        }
        Observation enregistree = observations.save(existante);
        if (!brouillon) notifications.annoncerPublication(enregistree);
        return new Publication(MapperObservations.publique(enregistree), false);
    }

    /** Publie un brouillon déjà stocké sur le serveur, sans renvoyer la photo. */
    @Transactional
    public ObservationPublique publierBrouillon(String autorisation, String idSaisi, String groupeId) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        Observation observation = observations.findById(id)
                .orElseThrow(() -> new ErreurApi(404, "Cette observation est introuvable."));
        if (!observation.getAuthor().getId().toString().equals(compte.id()))
            throw new ErreurApi(403, "Seul l’auteur peut publier cette observation.");
        if (!"private".equals(observation.getVisibility()))
            throw new ErreurApi(409, "Cette observation est déjà publiée.");
        if (groupeId != null) {
            groupes.exigerMembreCompte(groupeId, compte.id());
            observation.setGroup(groupesRepo.getReferenceById(UUID.fromString(groupeId)));
        }
        observation.setVisibility(groupeId == null ? "public" : "group");
        observation.setPublishedAt(horloge.instant());
        Observation enregistree = observations.save(observation);
        notifications.annoncerPublication(enregistree);
        return MapperObservations.publique(enregistree);
    }

    /** Observations du compte connecté, brouillons compris. */
    @Transactional(readOnly = true)
    public List<ObservationPublique> mesObservations(String autorisation) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        return observations.findByAuthorId(UUID.fromString(compte.id())).stream()
                .sorted(Comparator.comparing(Observation::getCreatedAt).reversed())
                .map(MapperObservations::publique)
                .toList();
    }

    @Transactional(readOnly = true)
    public ObservationPublique chercher(String idSaisi) {
        UUID id = identifiant(idSaisi);
        return observations.findById(id)
                .map(MapperObservations::publique)
                .orElseThrow(() -> new ErreurApi(404, "Cette observation est introuvable."));
    }

    @Transactional(readOnly = true)
    public ObservationPublique chercher(String idSaisi, String autorisation) {
        ObservationPublique observation = chercher(idSaisi);
        if (observation.brouillon()) {
            ProfilCompte compte = comptes.exigerCompte(autorisation);
            if (!observation.auteurId().equals(compte.id()))
                throw new ErreurApi(404, "Cette observation est introuvable.");
        }
        if (observation.groupe() != null) {
            ProfilCompte compte = comptes.exigerCompte(autorisation);
            groupes.exigerMembreCompte(observation.groupe().id(), compte.id());
        }
        return observation;
    }

    @Transactional
    public void supprimer(String autorisation, String idSaisi) {
        ProfilCompte compte = comptes.exigerCompte(autorisation);
        UUID id = identifiant(idSaisi);
        Observation observation = observations.findById(id)
                .orElseThrow(() -> new ErreurApi(404, "Cette observation est introuvable."));
        if (!observation.getAuthor().getId().toString().equals(compte.id()))
            throw new ErreurApi(403, "Seul l’auteur peut supprimer cette publication.");
        observations.delete(observation);
        try { photos.retirer(id.toString()); }
        catch (IOException erreur) { /* Fichier orphelin, non servi. */ }
        try { audios.retirer(id.toString()); }
        catch (IOException erreur) { /* Même principe pour l'audio. */ }
    }

    @Transactional(readOnly = true)
    public List<SimilairePublic> similaires(String idSaisi, String autorisation) {
        ObservationPublique reference = chercher(idSaisi, autorisation);
        String idReference = reference.id();
        String groupeReference = reference.groupe() == null ? null : reference.groupe().id();
        List<ObservationPublique> candidates = observations.findAll().stream()
                .map(MapperObservations::publique)
                .filter(observation -> !observation.brouillon())
                .filter(observation -> !observation.id().equals(idReference))
                .filter(observation -> groupeReference == null
                        ? observation.groupe() == null
                        : (observation.groupe() == null || groupeReference.equals(observation.groupe().id())))
                .collect(Collectors.toList());
        String especeReference = reference.espece() == null ? null : reference.espece().identifiant();
        String genreReference = reference.espece() == null ? null : reference.espece().identifiantGenre();
        ArrayList<SimilairePublic> memeEspece = new ArrayList<>(), memeGenre = new ArrayList<>();
        for (ObservationPublique candidate : candidates) {
            EspeceDeclaree espece = candidate.espece();
            if (especeReference != null && espece != null && especeReference.equals(espece.identifiant())) {
                memeEspece.add(new SimilairePublic(candidate, "espece"));
            } else if (genreReference != null && espece != null
                    && genreReference.equals(espece.identifiantGenre())) {
                memeGenre.add(new SimilairePublic(candidate, "genre"));
            }
        }
        Comparator<SimilairePublic> parDate = Comparator.comparingLong(
                (SimilairePublic similaire) -> similaire.observation().publieeLe()).reversed();
        memeEspece.sort(parDate);
        memeGenre.sort(parDate);
        ArrayList<SimilairePublic> resultat = new ArrayList<>(memeEspece);
        resultat.addAll(memeGenre);

        // Rapprochement visuel pour les photos sans correspondance botanique :
        // empreinte perceptuelle calculée sur la miniature, sans appel externe.
        EmpreinteImage referenceVisuelle = photos.empreinte(idReference);
        if (referenceVisuelle != null && referenceVisuelle.estInformative()) {
            Set<String> dejaRapproches = new HashSet<>();
            for (SimilairePublic similaire : resultat) dejaRapproches.add(similaire.observation().id());
            java.util.HashMap<String, Double> scores = new java.util.HashMap<>();
            for (ObservationPublique candidate : candidates) {
                if (dejaRapproches.contains(candidate.id())) continue;
                EmpreinteImage empreinteCandidate = photos.empreinte(candidate.id());
                if (empreinteCandidate == null || !empreinteCandidate.estInformative()) continue;
                double score = referenceVisuelle.similarite(empreinteCandidate);
                if (score >= EmpreinteImage.SEUIL) scores.put(candidate.id(), score);
            }
            ArrayList<ObservationPublique> visuelles = new ArrayList<>();
            for (ObservationPublique candidate : candidates)
                if (scores.containsKey(candidate.id())) visuelles.add(candidate);
            visuelles.sort(Comparator
                    .comparingDouble((ObservationPublique candidate) -> scores.get(candidate.id())).reversed()
                    .thenComparing(Comparator.comparingLong(ObservationPublique::publieeLe).reversed()));
            for (ObservationPublique candidate : visuelles)
                resultat.add(new SimilairePublic(candidate, "image"));
        }
        return resultat.size() > 20 ? new ArrayList<>(resultat.subList(0, 20)) : resultat;
    }

    @Transactional(readOnly = true)
    public PageObservations lister(int page, long graine) {
        return lister(page, graine, CriteresRecherche.aucun());
    }

    @Transactional(readOnly = true)
    public PageObservations lister(int page, long graine, CriteresRecherche criteres) {
        if (page < 0 || page > 1_000_000) throw new ErreurApi(400, "Le numéro de page est invalide.");
        ArrayList<ObservationPublique> liste = observations.findByVisibility("public").stream()
                .map(MapperObservations::publique)
                .collect(Collectors.toCollection(ArrayList::new));
        var auteursParId = new TreeMap<String, AuteurPublic>();
        for (ObservationPublique observation : liste)
            auteursParId.put(observation.auteurId(), new AuteurPublic(observation.auteurId(), observation.auteurPseudo()));
        ArrayList<AuteurPublic> auteurs = new ArrayList<>(auteursParId.values());
        auteurs.sort(Comparator.comparing((AuteurPublic auteur) -> CriteresRecherche.normaliser(auteur.pseudo()))
                .thenComparing(AuteurPublic::id));
        var especesParId = new TreeMap<String, ChoixBotanique>();
        for (ObservationPublique observation : liste) {
            EspeceDeclaree espece = observation.espece();
            if (espece != null) especesParId.put(espece.identifiant(), new ChoixBotanique(espece.identifiant(),
                    espece.nomScientifique(), espece.identifiantGenre(), espece.genre()));
        }
        ArrayList<ChoixBotanique> botaniques = new ArrayList<>(especesParId.values());
        botaniques.sort(Comparator.comparing(ChoixBotanique::nomScientifique).thenComparing(ChoixBotanique::identifiant));
        liste.removeIf(observation -> !criteres.correspond(observation));
        liste.sort(Comparator.comparing(ObservationPublique::id));
        Collections.shuffle(liste, new Random(graine));
        int debut = Math.min(page * TAILLE_PAGE, liste.size());
        int fin = Math.min(debut + TAILLE_PAGE, liste.size());
        return new PageObservations(new ArrayList<>(liste.subList(debut, fin)), page, liste.size(),
                fin < liste.size(), auteurs, criteres, botaniques);
    }

    @Transactional(readOnly = true)
    public Nouveautes nouveautes(long depuis, String lieuSaisi) {
        return nouveautes(depuis, lieuSaisi, null, null);
    }

    @Transactional(readOnly = true)
    public Nouveautes nouveautes(long depuis, String lieuSaisi, String autorisation) {
        return nouveautes(depuis, lieuSaisi, null, autorisation);
    }

    @Transactional(readOnly = true)
    public Nouveautes nouveautes(long depuis, String lieuSaisi, String planteSaisie, String autorisation) {
        if (depuis < 0) throw new ErreurApi(400, "L’instant de vérification est invalide.");
        String lieu = lieuSaisi == null ? "" : lieuSaisi.trim();
        String plante = planteSaisie == null ? "" : planteSaisie.trim();
        if (lieu.length() > 200) throw new ErreurApi(400, "Le lieu suivi est trop long.");
        if (plante.length() > 100) throw new ErreurApi(400, "La plante suivie est trop longue.");
        Set<String> groupesMembre = new HashSet<>();
        if (autorisation != null) {
            ProfilCompte compte = comptes.exigerCompte(autorisation);
            groupesMembre.addAll(groupes.groupesDe(compte.id()));
        }
        long maintenant = horloge.millis();
        ArrayList<ObservationPublique> liste = observations.findAll().stream()
                .map(MapperObservations::publique)
                .filter(observation -> !observation.brouillon())
                .filter(observation -> observation.publieeLe() > depuis)
                .filter(observation -> observation.groupe() == null || groupesMembre.contains(observation.groupe().id()))
                .filter(observation -> lieu.isEmpty()
                        || CriteresRecherche.normaliser(observation.informations().lieu())
                        .contains(CriteresRecherche.normaliser(lieu)))
                .filter(observation -> plante.isEmpty()
                        || CriteresRecherche.normaliser(observation.informations().nomPlante())
                        .contains(CriteresRecherche.normaliser(plante)))
                .sorted(Comparator.comparingLong(ObservationPublique::publieeLe).thenComparing(ObservationPublique::id))
                .collect(Collectors.toCollection(ArrayList::new));
        if (liste.size() > 50) liste.subList(50, liste.size()).clear();
        return new Nouveautes(liste, maintenant);
    }

    @Transactional(readOnly = true)
    public ArrayList<PointCarte> carte(CriteresRecherche criteres) {
        return observations.findByVisibility("public").stream()
                .map(MapperObservations::publique)
                .filter(criteres::correspond)
                .map(observation -> new PointCarte(observation.id(), observation.informations().nomPlante(),
                        observation.informations().lieu(), observation.informations().latitude(),
                        observation.informations().longitude(), observation.informations().lieuApproximatif(),
                        observation.auteurPseudo()))
                .sorted(Comparator.comparing(PointCarte::nomPlante).thenComparing(PointCarte::id))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional(readOnly = true)
    public Path photo(String id, boolean miniature) {
        chercher(id);
        Path chemin = photos.chemin(id, miniature);
        if (!Files.isRegularFile(chemin)) throw new ErreurApi(404, "Cette photo est indisponible.");
        return chemin;
    }

    @Transactional(readOnly = true)
    public Path photo(String id, boolean miniature, String autorisation) {
        chercher(id, autorisation);
        Path chemin = photos.chemin(id, miniature);
        if (!Files.isRegularFile(chemin)) throw new ErreurApi(404, "Cette photo est indisponible.");
        return chemin;
    }

    @Transactional(readOnly = true)
    public Path audio(String idSaisi) {
        UUID id = identifiant(idSaisi);
        Observation observation = observations.findById(id)
                .orElseThrow(() -> new ErreurApi(404, "Cette observation est introuvable."));
        if (observation.getAudioUrl() == null || observation.getAudioUrl().isEmpty())
            throw new ErreurApi(404, "Aucun commentaire audio pour cette publication.");
        Path chemin = audios.chemin(idSaisi);
        if (!Files.isRegularFile(chemin)) throw new ErreurApi(404, "Ce commentaire audio est indisponible.");
        return chemin;
    }

    @Transactional(readOnly = true)
    public Path audio(String idSaisi, String autorisation) {
        chercher(idSaisi, autorisation);
        return audio(idSaisi);
    }

    private UUID identifiant(String valeur) {
        try {
            UUID id = UUID.fromString(valeur);
            if (!id.toString().equals(valeur)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException | NullPointerException erreur) {
            throw new ErreurApi(400, "L’identifiant de publication est invalide.");
        }
    }

    private DemandeObservation valider(DemandeObservation infos) {
        if (infos == null) throw new ErreurApi(400, "Les informations de l’observation sont absentes.");
        String plante = texte(infos.nomPlante(), 100, true), lieu = texte(infos.lieu(), 200, true);
        String description = texte(infos.description(), 2000, false), acces = texte(infos.indicationsAcces(), 1000, false);
        try {
            if (infos.dateDebut() == null || infos.dateFin() == null
                    || !infos.dateDebut().matches("\\d{4}-\\d{2}-\\d{2}") || !infos.dateFin().matches("\\d{4}-\\d{2}-\\d{2}"))
                throw new IllegalArgumentException();
            LocalDate debut = LocalDate.parse(infos.dateDebut()), fin = LocalDate.parse(infos.dateFin());
            if (debut.getYear() < 1 || fin.isBefore(debut)) throw new IllegalArgumentException();
        } catch (DateTimeParseException erreur) {
            throw new ErreurApi(400, "Les dates de l’observation sont invalides.");
        } catch (IllegalArgumentException erreur) {
            throw new ErreurApi(400, "Renseignez une date ou une période valide.");
        }
        Double latitude = infos.latitude(), longitude = infos.longitude();
        if (latitude == null || longitude == null || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180 || infos.lieuApproximatif() == null) {
            throw new ErreurApi(400, "Renseignez des coordonnées et une précision de lieu valides.");
        }
        if (infos.lieuApproximatif()) {
            latitude = Math.round(latitude * 100) / 100.0;
            longitude = Math.round(longitude * 100) / 100.0;
        }
        return new DemandeObservation(plante, lieu, description, infos.dateDebut(), infos.dateFin(),
                latitude, longitude, infos.lieuApproximatif(), acces);
    }

    private String texte(String valeur, int maximum, boolean obligatoire) {
        String texte = valeur == null ? "" : valeur.trim();
        if ((obligatoire && texte.isEmpty()) || texte.length() > maximum) {
            throw new ErreurApi(400, "Un champ de l’observation est vide ou trop long.");
        }
        return texte;
    }

    private String empreinte(byte[] image) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(image)); }
        catch (NoSuchAlgorithmException erreur) { throw new IllegalStateException(erreur); }
    }
}
