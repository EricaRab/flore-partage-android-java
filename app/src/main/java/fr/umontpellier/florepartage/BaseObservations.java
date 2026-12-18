package fr.umontpellier.florepartage;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;

/** Création de la base et requêtes : aucun code d'interface dans cette classe. */
public class BaseObservations extends SQLiteOpenHelper {
    private static final String TABLE = "observations";
    private static final int VERSION = 7;
    private static final String[] COLONNES = {"_id", "nom_plante", "lieu", "description",
            "nom_photo", "enregistree_le", "date_debut", "date_fin", "latitude",
            "longitude", "lieu_approximatif", "indications_acces"};
    private final Context contexte;

    public BaseObservations(Context contexte) {
        super(contexte.getApplicationContext(), "observations.db", null, VERSION);
        this.contexte = contexte.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase base) {
        base.execSQL("CREATE TABLE observations ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nom_plante TEXT NOT NULL, lieu TEXT NOT NULL, "
                + "description TEXT NOT NULL, nom_photo TEXT NOT NULL, "
                + "enregistree_le INTEGER NOT NULL, "
                + "date_debut TEXT, date_fin TEXT, latitude REAL, longitude REAL, "
                + "lieu_approximatif INTEGER, indications_acces TEXT NOT NULL DEFAULT '', "
                + "compte TEXT)");
        creerTablePublications(base);
        creerTableBotanique(base);
        creerTableEspeces(base);
    }

    @Override
    public void onUpgrade(SQLiteDatabase base, int ancienneVersion, int nouvelleVersion) {
        if (ancienneVersion < 2) {
            // SQLite conserve les lignes existantes ; leurs métadonnées inconnues restent NULL.
            base.execSQL("ALTER TABLE observations ADD COLUMN date_debut TEXT");
            base.execSQL("ALTER TABLE observations ADD COLUMN date_fin TEXT");
            base.execSQL("ALTER TABLE observations ADD COLUMN latitude REAL");
            base.execSQL("ALTER TABLE observations ADD COLUMN longitude REAL");
            base.execSQL("ALTER TABLE observations ADD COLUMN lieu_approximatif INTEGER");
            base.execSQL("ALTER TABLE observations ADD COLUMN indications_acces TEXT NOT NULL DEFAULT ''");
        }
        if (ancienneVersion < 3) creerTablePublications(base);
        if (ancienneVersion < 4) creerTableBotanique(base);
        if (ancienneVersion < 5) creerTableEspeces(base);
        if (ancienneVersion < 6) base.execSQL("ALTER TABLE publications ADD COLUMN brouillon INTEGER NOT NULL DEFAULT 0");
        if (ancienneVersion < 7) {
            // Rattache les observations existantes au compte qui les a publiées, quand le lien existe.
            base.execSQL("ALTER TABLE observations ADD COLUMN compte TEXT");
            base.execSQL("UPDATE observations SET compte = (SELECT p.compte FROM publications p "
                    + "WHERE p.observation_locale = observations._id LIMIT 1) "
                    + "WHERE EXISTS (SELECT 1 FROM publications p WHERE p.observation_locale = observations._id)");
        }
    }

    private void creerTableEspeces(SQLiteDatabase base) {
        base.execSQL("CREATE TABLE especes_declarees (observation_locale INTEGER PRIMARY KEY, donnees TEXT NOT NULL)");
    }
    public EspeceDeclaree lireEspece(long observation) throws org.json.JSONException {
        try (Cursor ligne = getReadableDatabase().query("especes_declarees", new String[]{"donnees"},
                "observation_locale = ?", new String[]{String.valueOf(observation)}, null, null, null)) {
            return ligne.moveToFirst() ? EspeceDeclaree.depuisJson(new org.json.JSONObject(ligne.getString(0))) : null;
        }
    }
    public void enregistrerEspece(long observation, EspeceDeclaree espece) throws org.json.JSONException {
        if (chercher(observation) == null) throw new android.database.sqlite.SQLiteException("Observation absente");
        SQLiteDatabase base = getWritableDatabase();
        if (espece == null) { base.delete("especes_declarees", "observation_locale = ?", new String[]{String.valueOf(observation)}); return; }
        ContentValues valeurs = new ContentValues();
        valeurs.put("observation_locale", observation); valeurs.put("donnees", espece.versJson().toString());
        if (base.insertWithOnConflict("especes_declarees", null, valeurs, SQLiteDatabase.CONFLICT_REPLACE) == -1)
            throw new android.database.sqlite.SQLiteException("Espèce non enregistrée");
    }

    private void creerTableBotanique(SQLiteDatabase base) {
        base.execSQL("CREATE TABLE fiches_botaniques (nom_recherche TEXT PRIMARY KEY, donnees TEXT NOT NULL)");
    }
    public String lireFicheBotanique(String nom) {
        try (Cursor ligne = getReadableDatabase().query("fiches_botaniques", new String[]{"donnees"},
                "nom_recherche = ?", new String[]{cleBotanique(nom)}, null, null, null)) {
            return ligne.moveToFirst() ? ligne.getString(0) : null;
        }
    }
    public void enregistrerFicheBotanique(String nom, String donnees) {
        ContentValues valeurs = new ContentValues();
        valeurs.put("nom_recherche", cleBotanique(nom)); valeurs.put("donnees", donnees);
        if (getWritableDatabase().insertWithOnConflict("fiches_botaniques", null, valeurs, SQLiteDatabase.CONFLICT_REPLACE) == -1)
            throw new android.database.sqlite.SQLiteException("Copie botanique non enregistrée");
    }
    private String cleBotanique(String nom) { return nom.trim().toLowerCase(java.util.Locale.ROOT); }

    private void creerTablePublications(SQLiteDatabase base) {
        base.execSQL("CREATE TABLE publications (observation_locale INTEGER NOT NULL, "
                + "serveur TEXT NOT NULL, compte TEXT NOT NULL, identifiant TEXT NOT NULL, "
                + "brouillon INTEGER NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (observation_locale, serveur, compte))");
    }

    /** Vrai si l'observation a déjà été publiée (et non seulement envoyée comme brouillon). */
    public boolean aPublication(long observation) {
        try (Cursor ligne = getReadableDatabase().query("publications", new String[]{"observation_locale"},
                "observation_locale = ? AND brouillon = 0", new String[]{String.valueOf(observation)},
                null, null, null, "1")) {
            return ligne.moveToFirst();
        }
    }

    public boolean aBrouillon(long observation) {
        try (Cursor ligne = getReadableDatabase().query("publications", new String[]{"observation_locale"},
                "observation_locale = ? AND brouillon = 1", new String[]{String.valueOf(observation)},
                null, null, null, "1")) {
            return ligne.moveToFirst();
        }
    }

    /** Après l'envoi, distingue un brouillon serveur d'une publication visible. */
    public void marquerBrouillon(long observation, String serveur, String compte, boolean brouillon) {
        ContentValues valeurs = new ContentValues();
        valeurs.put("brouillon", brouillon ? 1 : 0);
        getWritableDatabase().update("publications", valeurs,
                "observation_locale = ? AND serveur = ? AND compte = ?",
                new String[]{String.valueOf(observation), serveur, compte});
    }

    public String identifiantPublication(long observation, String serveur, String compte) {
        try (Cursor ligne = getReadableDatabase().query("publications", new String[]{"identifiant"},
                "observation_locale = ? AND serveur = ? AND compte = ?",
                new String[]{String.valueOf(observation), serveur, compte}, null, null, null, "1")) {
            return ligne.moveToFirst() ? ligne.getString(0) : null;
        }
    }

    /** Suppression locale définitive : observation, association de publication et espèce déclarée. */
    public void supprimer(long observation) {
        SQLiteDatabase base = getWritableDatabase();
        base.beginTransaction();
        try {
            String[] cle = new String[]{String.valueOf(observation)};
            base.delete("publications", "observation_locale = ?", cle);
            base.delete("especes_declarees", "observation_locale = ?", cle);
            base.delete(TABLE, "_id = ?", cle);
            base.setTransactionSuccessful();
        } finally { base.endTransaction(); }
    }

    /** Supprime la copie locale liée à une publication serveur (après suppression en ligne). */
    public void supprimerParPublication(String compte, String identifiant) {
        long local = -1;
        String photo = null;
        try (Cursor ligne = getReadableDatabase().query("publications", new String[]{"observation_locale"},
                "compte = ? AND identifiant = ?", new String[]{compte, identifiant}, null, null, null, "1")) {
            if (ligne.moveToFirst()) local = ligne.getLong(0);
        }
        if (local <= 0) return;
        try (Cursor ligne = getReadableDatabase().query(TABLE, new String[]{"nom_photo"},
                "_id = ?", new String[]{String.valueOf(local)}, null, null, null, "1")) {
            if (ligne.moveToFirst()) photo = ligne.getString(0);
        }
        supprimer(local);
        if (photo != null && !photo.isEmpty()) {
            java.io.File fichier = new java.io.File(contexte.getFilesDir(), photo);
            if (fichier.exists()) fichier.delete();
        }
    }

    /** Le même envoi retrouve son UUID après une coupure ou une relance, sans créer de doublon distant. */
    public String obtenirIdentifiantPublication(long observation, String serveur, String compte) {
        SQLiteDatabase base = getWritableDatabase();
        base.beginTransaction();
        try {
            ContentValues valeurs = new ContentValues();
            valeurs.put("observation_locale", observation);
            valeurs.put("serveur", serveur);
            valeurs.put("compte", compte);
            valeurs.put("identifiant", java.util.UUID.randomUUID().toString());
            base.insertWithOnConflict("publications", null, valeurs, SQLiteDatabase.CONFLICT_IGNORE);
            try (Cursor ligne = base.query("publications", new String[]{"identifiant"},
                    "observation_locale = ? AND serveur = ? AND compte = ?",
                    new String[]{String.valueOf(observation), serveur, compte}, null, null, null)) {
                if (!ligne.moveToFirst()) throw new android.database.sqlite.SQLiteException("Identifiant non enregistré");
                String id = ligne.getString(0);
                base.setTransactionSuccessful();
                return id;
            }
        } finally { base.endTransaction(); }
    }

    public long ajouter(InformationsObservation informations, String nomPhoto, String compte) {
        ContentValues valeurs = new ContentValues();
        valeurs.put("nom_plante", informations.getNomPlante());
        valeurs.put("lieu", informations.getLieu());
        valeurs.put("description", informations.getDescription());
        valeurs.put("nom_photo", nomPhoto);
        valeurs.put("enregistree_le", System.currentTimeMillis());
        valeurs.put("date_debut", informations.getDateDebut());
        valeurs.put("date_fin", informations.getDateFin());
        valeurs.put("latitude", informations.getLatitude());
        valeurs.put("longitude", informations.getLongitude());
        Boolean approximatif = informations.getLieuApproximatif();
        if (approximatif == null) valeurs.putNull("lieu_approximatif");
        else valeurs.put("lieu_approximatif", approximatif ? 1 : 0);
        valeurs.put("indications_acces", informations.getIndicationsAcces());
        if (compte == null) valeurs.putNull("compte");
        else valeurs.put("compte", compte);
        return getWritableDatabase().insertOrThrow(TABLE, null, valeurs);
    }

    /** Carnet local : observations anonymes, ou celles du compte connecté. */
    public ArrayList<Observation> lister(String compte) {
        ArrayList<Observation> observations = new ArrayList<>();
        String selection = compte == null ? "compte IS NULL" : "compte = ?";
        String[] arguments = compte == null ? null : new String[]{compte};
        try (Cursor lignes = getReadableDatabase().query(TABLE, COLONNES, selection, arguments,
                null, null, "_id DESC")) {
            while (lignes.moveToNext()) observations.add(lireObservation(lignes));
        }
        return observations;
    }

    public Observation chercher(long id) {
        try (Cursor lignes = getReadableDatabase().query(TABLE, COLONNES, "_id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return lignes.moveToFirst() ? lireObservation(lignes) : null;
        }
    }

    private Observation lireObservation(Cursor ligne) {
        // Les positions suivent l'ordre explicite de COLONNES, pas celui de SELECT *.
        InformationsObservation informations = new InformationsObservation(
                ligne.getString(1), ligne.getString(2), ligne.getString(3),
                ligne.getString(6), ligne.getString(7),
                ligne.isNull(8) ? null : ligne.getDouble(8),
                ligne.isNull(9) ? null : ligne.getDouble(9),
                ligne.isNull(10) ? null : ligne.getInt(10) == 1, ligne.getString(11));
        return new Observation(ligne.getLong(0), ligne.getString(4), ligne.getLong(5), informations);
    }
}
