Réponses publiques de l'API GBIF enregistrées le 23 novembre 2026 pour des tests déterministes.
Source : https://api.gbif.org/v2/species/match
Documentation : https://techdocs.gbif.org/en/openapi/v1/species
Référentiel : d7dddbf4-2cf0-4f39-9b2a-bb099caae36c (GBIF Backbone Taxonomy).
Paramètres : scientificName, kingdom=Plantae, checklistKey ci-dessus.

exact.json : Quercus robur.
variante.json : Quercus robr, mode non strict.
genre.json : Quercus.
synonyme.json : Chene, mode non strict. Contre-exemple volontaire : un nom approchant Chone,
synonyme d'Eupatorium, ne doit pas être présenté comme un chêne identifié.
absent.json : PlanteImaginaireXYZ123, strict=true (NONE).
rang_superieur.json : Lycopersicon esculentum, strict=true, qui renvoie néanmoins HIGHERRANK
au moment de la vérification réelle. Le résultat doit rester distingué d'une espèce résolue.
repli_regne.json : PlanteImaginaireXYZ123, mode non strict, repli sur Plantae.

Le projet utilise strict=false avec avertissement pour les propositions ; le seul repli sur
le règne fourni est traité comme absence de résultat utile. Ces fichiers servent aux tests
du parseur et ne constituent ni une identification de photo, ni des données intégrées à l'APK.
