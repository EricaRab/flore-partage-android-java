param(
    [string]$AdresseEcoute = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$Port = 8080
)

$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME) {
    $jbrAndroid = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
    if (Test-Path -LiteralPath (Join-Path $jbrAndroid 'bin\java.exe')) {
        $env:JAVA_HOME = $jbrAndroid
    } else {
        throw 'Définissez JAVA_HOME vers un JDK 21 ou supérieur avant de lancer le serveur.'
    }
}
$javaServeur = Join-Path $env:JAVA_HOME 'bin\java.exe'
if (-not (Test-Path -LiteralPath $javaServeur)) {
    throw 'JAVA_HOME ne désigne pas un JDK utilisable.'
}

# Clé Pl@ntNet locale, jamais versionnée. Le fichier contient une ligne :
# plantnet.api-key=VOTRE_CLE
$fichierCle = Join-Path $PSScriptRoot 'plantnet.local.properties'
if (-not $env:PLANTNET_API_KEY -and (Test-Path -LiteralPath $fichierCle)) {
    $ligneCle = Get-Content -LiteralPath $fichierCle -Encoding UTF8 |
        Where-Object { $_ -match '^\s*plantnet\.api-key\s*=' } | Select-Object -First 1
    if ($ligneCle) {
        $env:PLANTNET_API_KEY = ($ligneCle -split '=', 2)[1].Trim()
    }
}

Push-Location -LiteralPath $PSScriptRoot
try {
    & .\gradlew.bat bootJar
    if ($LASTEXITCODE -ne 0) { throw 'La compilation du serveur a échoué.' }
    Write-Host "Serveur sur $AdresseEcoute, port $Port. Ctrl+C pour l’arrêter."
    & $javaServeur '-Xmx256m' '-jar' 'build/libs/flore-partage-serveur.jar' "--server.address=$AdresseEcoute" "--server.port=$Port"
} finally {
    Pop-Location
}
