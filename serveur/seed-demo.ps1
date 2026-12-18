# Jeu de démonstration Flore Partage : comptes, réseau, groupes et publications.
# À lancer avec le serveur démarré :
#   .\seed-demo.ps1
# Les identifiants sont fixes : relancer le script ne crée pas de doublon.
# Les photos libres de droits sont décrites dans src\test\resources\photos\CREDITS.md.

param(
    [string]$Serveur = "http://127.0.0.1:8080",
    [string]$MotDePasse = "FlorePartage2026!",
    [string]$Photos = ""
)

$ErrorActionPreference = "Stop"
if (-not $Photos) {
    $Photos = Join-Path $PSScriptRoot "src\test\resources\photos"
}
if (-not (Test-Path $Photos)) {
    throw "Dossier de photos de démonstration introuvable : $Photos"
}

$utf8 = New-Object System.Text.UTF8Encoding($false)

function Statut($erreur) {
    # Le statut est porté par l'exception levée par EnvoyerJson (PowerShell 5.1
    # ne décode pas toujours l'UTF-8 des réponses JSON, curl le fait ici).
    $exception = $erreur.Exception
    while ($exception) {
        $propriete = $exception.PSObject.Properties["StatutHttp"]
        if ($propriete) { return [int]$propriete.Value }
        $exception = $exception.InnerException
    }
    return 0
}

function Entete($session) {
    return @{ Authorization = "Bearer $($session.jeton)" }
}

function EnvoyerJson($methode, $uri, $session, $objet) {
    # curl transmet la méthode telle quelle : Spring attend des majuscules.
    $methode = $methode.ToUpperInvariant()
    $entree = [System.IO.Path]::GetTempFileName()
    $sortie = [System.IO.Path]::GetTempFileName()
    $arguments = @("-s", "--max-time", "120", "-o", $sortie, "-w", "%{http_code}", "-X", $methode, $uri)
    if ($session) { $arguments += @("-H", "Authorization: Bearer $($session.jeton)") }
    if ($null -ne $objet) {
        [System.IO.File]::WriteAllText($entree, ($objet | ConvertTo-Json -Compress), $utf8)
        $arguments += @("-H", "Content-Type: application/json; charset=utf-8", "--data-binary", "@$entree")
    }
    try {
        $code = & curl.exe @arguments
        if ($LASTEXITCODE -ne 0) { throw "Échec réseau pendant l'appel à $uri." }
        $code = [int](($code | Select-Object -Last 1).ToString().Trim())
        $reponse = Get-Content $sortie -Raw -Encoding UTF8
        if ($code -lt 200 -or $code -ge 300) {
            $exception = New-Object System.Exception("HTTP $code : $reponse")
            $exception | Add-Member -NotePropertyName StatutHttp -NotePropertyValue $code
            throw $exception
        }
        if ([string]::IsNullOrWhiteSpace($reponse)) { return $null }
        return $reponse | ConvertFrom-Json
    } finally {
        Remove-Item $entree, $sortie -ErrorAction SilentlyContinue
    }
}

function OuvrirSession($compte) {
    try {
        return EnvoyerJson "Post" "$Serveur/api/comptes" $null @{
            pseudo = $compte.pseudo; courriel = $compte.courriel; motDePasse = $MotDePasse
        }
    } catch {
        if ((Statut $_) -eq 409) {
            return EnvoyerJson "Post" "$Serveur/api/session" $null @{
                courriel = $compte.courriel; motDePasse = $MotDePasse
            }
        }
        throw
    }
}

function PublierObservation($o, $session, $groupeId) {
    $photo = Join-Path $Photos $o.photo
    if (-not (Test-Path $photo)) { throw "Photo introuvable : $photo" }
    $donnees = @{
        nomPlante = $o.nom; lieu = $o.lieu; description = $o.description
        dateDebut = $o.debut; dateFin = $o.fin
        latitude = $o.lat; longitude = $o.lon
        lieuApproximatif = $false; indicationsAcces = $o.acces
    } | ConvertTo-Json -Compress
    $fichier = [System.IO.Path]::GetTempFileName()
    $sortie = [System.IO.Path]::GetTempFileName()
    [System.IO.File]::WriteAllText($fichier, $donnees, $utf8)
    $arguments = @(
        "-s", "-o", $sortie, "-w", "%{http_code}", "-X", "PUT",
        "$Serveur/api/observations/$($o.id)",
        "-H", "Authorization: Bearer $($session.jeton)",
        "-F", "donnees=<$fichier;type=application/json",
        "-F", "photo=@$photo;type=image/jpeg"
    )
    if ($groupeId) { $arguments += @("-F", "groupe=$groupeId") }
    try {
        $code = & curl.exe @arguments
        $code = [int](($code | Select-Object -Last 1).ToString().Trim())
        $reponse = Get-Content $sortie -Raw -Encoding UTF8
        return @{ code = $code; reponse = $reponse }
    } finally {
        Remove-Item $fichier, $sortie -ErrorAction SilentlyContinue
    }
}

try {
    Invoke-RestMethod -Uri "$Serveur/api/etat" -TimeoutSec 5 | Out-Null
} catch {
    throw "Le serveur ne répond pas sur $Serveur. Démarrez-le puis relancez le script."
}

$comptes = @(
    @{ pseudo = "Camille"; courriel = "camille@flore.test" },
    @{ pseudo = "Lucas";   courriel = "lucas@flore.test" },
    @{ pseudo = "Ines";    courriel = "ines@flore.test" },
    @{ pseudo = "Noah";    courriel = "noah@flore.test" },
    @{ pseudo = "Jade";    courriel = "jade@flore.test" },
    @{ pseudo = "Hugo";    courriel = "hugo@flore.test" }
)

$sessions = @{}
foreach ($compte in $comptes) {
    $sessions[$compte.pseudo] = OuvrirSession $compte
    Write-Host "Compte prêt : $($compte.pseudo)"
}

# Le premier nom suit le second : « Lucas suit Camille ».
$liens = @(
    @("Lucas", "Camille"), @("Ines", "Camille"), @("Noah", "Camille"),
    @("Jade", "Lucas"), @("Hugo", "Ines"), @("Camille", "Lucas"),
    @("Noah", "Lucas"), @("Jade", "Ines")
)
foreach ($lien in $liens) {
    $suiveur = $sessions[$lien[0]]
    $cible = $sessions[$lien[1]]
    EnvoyerJson "Post" "$Serveur/api/comptes/$($cible.compte.id)/suivre" $suiveur $null | Out-Null
}
Write-Host "$($liens.Count) abonnements en place."

# Deux groupes de démonstration, avec leurs membres.
$groupesDemo = @(
    @{ nom = "Botanistes du Peyrou";      proprietaire = "Camille"; membres = @("Lucas", "Ines", "Noah", "Jade", "Hugo") },
    @{ nom = "Herbiers méditerranéens";   proprietaire = "Ines";    membres = @("Camille", "Lucas", "Noah", "Jade", "Hugo") }
)
$groupes = @{}
foreach ($g in $groupesDemo) {
    $liste = EnvoyerJson "Get" "$Serveur/api/groupes" $sessions[$g.proprietaire] $null
    $trouve = @($liste.groupes) | Where-Object { $_.nom -eq $g.nom } | Select-Object -First 1
    if (-not $trouve) {
        $trouve = EnvoyerJson "Post" "$Serveur/api/groupes" $sessions[$g.proprietaire] @{ nom = $g.nom }
        Write-Host "Groupe créé : $($g.nom)"
    }
    foreach ($pseudo in $g.membres) {
        EnvoyerJson "Post" "$Serveur/api/groupes/$($trouve.id)/membres" $sessions[$pseudo] $null | Out-Null
    }
    $groupes[$g.nom] = $trouve
}
Write-Host "$($groupesDemo.Count) groupes prêts."

# Abonnements lieu/plante : ils alimentent les notifications des publications publiques.
EnvoyerJson "Post" "$Serveur/api/notifications/abonnements" $sessions["Jade"] @{ lieu = "Parc du Peyrou"; plante = "" } | Out-Null
EnvoyerJson "Post" "$Serveur/api/notifications/abonnements" $sessions["Hugo"] @{ lieu = ""; plante = "Lavande" } | Out-Null
EnvoyerJson "Post" "$Serveur/api/notifications/abonnements" $sessions["Camille"] @{ lieu = "Jardin des plantes"; plante = "" } | Out-Null
EnvoyerJson "Post" "$Serveur/api/notifications/abonnements" $sessions["Noah"] @{ lieu = ""; plante = "Ginkgo" } | Out-Null

$observations = @(
    @{ id = "a1111111-1111-4111-8111-111111111111"; auteur = "Camille"; nom = "Lavande vraie";
       espece = "2927305"; photo = "lavande.jpg"; groupe = "";
       lieu = "Jardin des plantes, Montpellier"; lat = 43.6119; lon = 3.8772;
       debut = "2026-06-12"; fin = "2026-06-12"; acces = "Bordure est, près de l'entrée botanique.";
       description = "Épis violets et parfum marqué, en plein soleil sur la bordure du jardin." },
    @{ id = "a2222222-2222-4222-8222-222222222222"; auteur = "Camille"; nom = "Olivier";
       espece = "5415040"; photo = "olivier.jpg"; groupe = "";
       lieu = "Place de la Comédie, Montpellier"; lat = 43.6086; lon = 3.8797;
       debut = "2026-07-03"; fin = "2026-07-03"; acces = "Au pied de la statue, côté nord.";
       description = "Feuilles argentées et tronc noueux, arbre planté en alignement sur la place." },
    @{ id = "a3333333-3333-4333-8333-333333333333"; auteur = "Lucas"; nom = "Chêne vert";
       espece = "2879098"; photo = "chene-vert.jpg"; groupe = "Botanistes du Peyrou";
       lieu = "Parc du Peyrou, Montpellier"; lat = 43.6117; lon = 3.8702;
       debut = "2026-05-21"; fin = "2026-05-21"; acces = "Allée sud, à droite de la grande perspective.";
       description = "Feuillage persistant coriace, glands courts sur un sujet âgé du parc." },
    @{ id = "a4444444-4444-4444-8444-444444444444"; auteur = "Ines"; nom = "Romarin";
       espece = "10902460"; photo = "romarin.jpg"; groupe = "Herbiers méditerranéens";
       lieu = "Colline de la Gardiole"; lat = 43.5600; lon = 3.7500;
       debut = "2026-04-08"; fin = "2026-04-08"; acces = "Sentier calcaire, au-dessus du virage.";
       description = "Buisson bas sur sol calcaire, aiguilles linéaires et odeur camphrée." },
    @{ id = "a5555555-5555-4555-8555-555555555555"; auteur = "Noah"; nom = "Platane";
       espece = "7400250"; photo = "platane.jpg"; groupe = "";
       lieu = "Esplanade Charles-de-Gaulle, Montpellier"; lat = 43.6115; lon = 3.8817;
       debut = "2026-08-19"; fin = "2026-08-19"; acces = "Alignement central, devant le Corum.";
       description = "Écorce qui pèle en plaques, large houppier au-dessus de l'esplanade." },
    @{ id = "a6666666-6666-4666-8666-666666666666"; auteur = "Jade"; nom = "Figuier";
       espece = "5361909"; photo = "figuier.jpg"; groupe = "";
       lieu = "Cours Gambetta, Montpellier"; lat = 43.6067; lon = 3.8790;
       debut = "2026-09-02"; fin = "2026-09-02"; acces = "Cour intérieure, derrière la grille verte.";
       description = "Feuilles profondément lobées et jeunes figues encore vertes." },
    @{ id = "a7777777-7777-4777-8777-777777777777"; auteur = "Hugo"; nom = "Ginkgo";
       espece = "2687885"; photo = "ginkgo.jpg"; groupe = "";
       lieu = "Faculté des Sciences, Montpellier"; lat = 43.6340; lon = 3.8600;
       debut = "2026-10-14"; fin = "2026-10-14"; acces = "Parvis du bâtiment 36, côté ombre.";
       description = "Feuilles en éventail devenues dorées, arbre isolé devant le bâtiment." },
    @{ id = "a8888888-8888-4888-8888-888888888888"; auteur = "Ines"; nom = "Chêne pubescent";
       espece = "2881283"; photo = "chene-pubescent.jpg"; groupe = "Botanistes du Peyrou";
       lieu = "Parc du Peyrou, Montpellier"; lat = 43.6121; lon = 3.8697;
       debut = "2026-05-28"; fin = "2026-05-28"; acces = "Sous les grands chênes, côté ouest.";
       description = "Jeunes feuilles duveteuses et bourgeons clairs, au milieu des chênes du parc." },
    @{ id = "a9999999-9999-4999-8999-999999999999"; auteur = "Noah"; nom = "Coquelicot";
       espece = "2888443"; photo = "coquelicot.jpg"; groupe = "Herbiers méditerranéens";
       lieu = "Chemin de la Gardiole"; lat = 43.5680; lon = 3.7420;
       debut = "2026-05-02"; fin = "2026-05-02"; acces = "Bord du chemin, après le premier virage.";
       description = "Taches rouges dans l'herbe sèche, en bordure du chemin." },
    @{ id = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"; auteur = "Jade"; nom = "Lavande vraie";
       espece = "2927305"; photo = "lavande-champ.jpg"; groupe = "";
       lieu = "Jardin des plantes, Montpellier"; lat = 43.6123; lon = 3.8768;
       debut = "2026-06-18"; fin = "2026-06-18"; acces = "Parterre ouest, derrière la serre.";
       description = "Rangées de lavande en fleur, butineurs au-dessus des épis." }
)

foreach ($o in $observations) {
    $session = $sessions[$o.auteur]
    $groupeId = if ($o.groupe) { $groupes[$o.groupe].id } else { $null }
    $resultat = PublierObservation $o $session $groupeId
    if ($resultat.code -eq 409) {
        # Même UUID mais contenu différent (jeu de démonstration mis à jour) :
        # l'auteur supprime son ancienne publication puis republie.
        Write-Host "Mise à jour de $($o.nom) : suppression de l'ancienne version."
        EnvoyerJson "Delete" "$Serveur/api/observations/$($o.id)" $session $null | Out-Null
        $resultat = PublierObservation $o $session $groupeId
    }
    if ($resultat.code -notin @(200, 201)) {
        throw "Publication impossible pour '$($o.nom)' (HTTP $($resultat.code)) : $($resultat.reponse)"
    }
    try {
        EnvoyerJson "Put" "$Serveur/api/observations/$($o.id)/espece" $session @{ identifiant = $o.espece } | Out-Null
    } catch {
        Write-Warning "Espèce GBIF non associée pour '$($o.nom)' : $($_.Exception.Message)"
    }
    Write-Host "Publication prête : $($o.nom) par $($o.auteur)"
}

# Likes : quelques comptes différents par publication (idempotent).
$likes = @(
    @{ id = "a1111111-1111-4111-8111-111111111111"; par = @("Lucas", "Ines", "Noah", "Jade") },
    @{ id = "a2222222-2222-4222-8222-222222222222"; par = @("Lucas", "Noah", "Hugo") },
    @{ id = "a3333333-3333-4333-8333-333333333333"; par = @("Camille", "Noah", "Hugo") },
    @{ id = "a4444444-4444-4444-8444-444444444444"; par = @("Camille", "Jade", "Hugo") },
    @{ id = "a5555555-5555-4555-8555-555555555555"; par = @("Camille", "Ines") },
    @{ id = "a6666666-6666-4666-8666-666666666666"; par = @("Camille", "Lucas", "Ines") },
    @{ id = "a7777777-7777-4777-8777-777777777777"; par = @("Camille", "Lucas", "Jade", "Noah") },
    @{ id = "a8888888-8888-4888-8888-888888888888"; par = @("Camille", "Lucas", "Jade") },
    @{ id = "a9999999-9999-4999-8999-999999999999"; par = @("Ines", "Jade") },
    @{ id = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"; par = @("Camille", "Lucas", "Hugo") }
)
foreach ($l in $likes) {
    foreach ($pseudo in $l.par) {
        EnvoyerJson "Put" "$Serveur/api/observations/$($l.id)/like" $sessions[$pseudo] @{ appareil = $null } | Out-Null
    }
}
Write-Host "Likes en place."

# Commentaires : ajoutés une seule fois (même auteur et même texte).
$commentaires = @(
    @{ id = "a1111111-1111-4111-8111-111111111111"; pseudo = "Lucas"; texte = "Les épis sont bien nets, on sent presque le parfum." },
    @{ id = "a1111111-1111-4111-8111-111111111111"; pseudo = "Ines";  texte = "Belle lumière sur la bordure du jardin." },
    @{ id = "a2222222-2222-4222-8222-222222222222"; pseudo = "Noah";  texte = "Les olives commencent à peine à mûrir." },
    @{ id = "a2222222-2222-4222-8222-222222222222"; pseudo = "Jade";  texte = "Le tronc a une sacrée allure." },
    @{ id = "a3333333-3333-4333-8333-333333333333"; pseudo = "Camille"; texte = "Un classique du Peyrou, bien identifié." },
    @{ id = "a4444444-4444-4444-8444-444444444444"; pseudo = "Camille"; texte = "Cette odeur camphrée ne trompe pas." },
    @{ id = "a4444444-4444-4444-8444-444444444444"; pseudo = "Jade";  texte = "J'en ai vu tout autour de la Gardiole." },
    @{ id = "a5555555-5555-4555-8555-555555555555"; pseudo = "Ines";  texte = "L'écorce se détache par grandes plaques." },
    @{ id = "a6666666-6666-4666-8666-666666666666"; pseudo = "Lucas"; texte = "Les figues seront prêtes à la fin de l'été." },
    @{ id = "a7777777-7777-4777-8777-777777777777"; pseudo = "Camille"; texte = "Superbe couleur d'automne devant la faculté." },
    @{ id = "a8888888-8888-4888-8888-888888888888"; pseudo = "Camille"; texte = "Le duvet des feuilles est bien visible." },
    @{ id = "a9999999-9999-4999-8999-999999999999"; pseudo = "Ines";  texte = "Elles illuminent le bord du chemin." },
    @{ id = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"; pseudo = "Hugo";  texte = "Champ superbe, les rangées filent vers l'horizon." }
)
foreach ($c in $commentaires) {
    $session = $sessions[$c.pseudo]
    $existants = EnvoyerJson "Get" "$Serveur/api/observations/$($c.id)/commentaires" $session $null
    $deja = @($existants.commentaires) | Where-Object {
        $_.auteurPseudo -eq $c.pseudo -and $_.texte -eq $c.texte
    }
    if (-not $deja) {
        EnvoyerJson "Post" "$Serveur/api/observations/$($c.id)/commentaires" $session @{ texte = $c.texte; appareil = $null } | Out-Null
    }
}
Write-Host "Commentaires en place."

Write-Host ""
Write-Host "Jeu de démonstration installé sur $Serveur."
Write-Host "Comptes : Camille, Lucas, Ines, Noah, Jade, Hugo"
Write-Host "Mot de passe commun : $MotDePasse"
Write-Host "Groupes : Botanistes du Peyrou (Camille), Herbiers méditerranéens (Ines)"
