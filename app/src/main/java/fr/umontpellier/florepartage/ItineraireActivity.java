package fr.umontpellier.florepartage;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Itinéraire routier calculé par OSRM et dessiné sur osmdroid. */
public class ItineraireActivity extends AppCompatActivity {
    public static final String EXTRA_DEPART_LATITUDE = "depart_latitude";
    public static final String EXTRA_DEPART_LONGITUDE = "depart_longitude";
    public static final String EXTRA_ARRIVEE_LATITUDE = "arrivee_latitude";
    public static final String EXTRA_ARRIVEE_LONGITUDE = "arrivee_longitude";
    public static final String EXTRA_NOM = "nom_publication";
    private MapView carte;
    private String nom;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        preparerCacheOsmdroid();
        setContentView(R.layout.activity_itineraire);
        BarresSysteme.appliquer(this);
        carte = findViewById(R.id.carteItineraire);
        carte.setContentDescription(getString(R.string.carte_description));
        carte.setTileSource(TileSourceFactory.MAPNIK);
        carte.setBuiltInZoomControls(true);
        carte.setMultiTouchControls(true);
        findViewById(R.id.boutonRetourItineraire).setOnClickListener(vue -> finish());
        nom = getIntent().getStringExtra(EXTRA_NOM);
        double departLatitude = getIntent().getDoubleExtra(EXTRA_DEPART_LATITUDE, Double.NaN);
        double departLongitude = getIntent().getDoubleExtra(EXTRA_DEPART_LONGITUDE, Double.NaN);
        double arriveeLatitude = getIntent().getDoubleExtra(EXTRA_ARRIVEE_LATITUDE, Double.NaN);
        double arriveeLongitude = getIntent().getDoubleExtra(EXTRA_ARRIVEE_LONGITUDE, Double.NaN);
        if (!valide(departLatitude, departLongitude) || !valide(arriveeLatitude, arriveeLongitude)) {
            ((TextView) findViewById(R.id.messageItineraire)).setText(R.string.itineraire_coordonnees_invalides);
            return;
        }
        charger(departLatitude, departLongitude, arriveeLatitude, arriveeLongitude);
    }

    private boolean valide(double latitude, double longitude) {
        return Double.isFinite(latitude) && Double.isFinite(longitude)
                && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
    }

    private void preparerCacheOsmdroid() {
        Configuration.getInstance().load(getApplicationContext(), getSharedPreferences("osmdroid", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        File base = new File(getCacheDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(base);
        Configuration.getInstance().setOsmdroidTileCache(new File(base, "tiles"));
    }

    private void charger(double departLatitude, double departLongitude,
                         double arriveeLatitude, double arriveeLongitude) {
        TextView message = findViewById(R.id.messageItineraire);
        message.setText(R.string.calcul_itineraire);
        new Thread(() -> {
            Itineraire itineraire = null;
            String erreur = null;
            try {
                String adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this));
                itineraire = new ServeurApi(adresse).calculerItineraire(
                        departLatitude, departLongitude, arriveeLatitude, arriveeLongitude);
            } catch (ErreurApi exception) {
                erreur = exception.getStatut() == 404
                        ? getString(R.string.serveur_itineraire_indisponible) : exception.getMessage();
            } catch (Exception exception) {
                erreur = getString(R.string.itineraire_impossible);
            }
            Itineraire resultat = itineraire;
            String messageErreur = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (messageErreur != null) { message.setText(messageErreur); return; }
                afficher(resultat, departLatitude, departLongitude, arriveeLatitude, arriveeLongitude);
            });
        }).start();
    }

    private void afficher(Itineraire itineraire, double departLatitude, double departLongitude,
                          double arriveeLatitude, double arriveeLongitude) {
        ((TextView) findViewById(R.id.messageItineraire)).setText(R.string.itineraire_calcule);
        ((TextView) findViewById(R.id.distanceItineraire)).setText(
                getString(R.string.itineraire_distance, distanceLisible(itineraire.getDistanceMetres())));
        ((TextView) findViewById(R.id.dureeItineraire)).setText(
                getString(R.string.itineraire_duree, dureeLisible(itineraire.getDureeSecondes())));
        carte.getOverlays().clear();
        List<GeoPoint> positions = new ArrayList<>();
        double minLat = departLatitude, maxLat = departLatitude;
        double minLon = departLongitude, maxLon = departLongitude;
        for (PointItineraire point : itineraire.getPoints()) {
            positions.add(new GeoPoint(point.latitude, point.longitude));
            minLat = Math.min(minLat, point.latitude); maxLat = Math.max(maxLat, point.latitude);
            minLon = Math.min(minLon, point.longitude); maxLon = Math.max(maxLon, point.longitude);
        }
        Polyline trace = new Polyline(carte);
        trace.setPoints(positions);
        trace.setColor(ContextCompat.getColor(this, R.color.vert_principal));
        trace.setWidth(8f);
        carte.getOverlays().add(trace);
        carte.getOverlays().add(repere(departLatitude, departLongitude, R.string.itineraire_depart,
                R.drawable.repere_depart));
        String arrivee = nom == null || nom.isEmpty() ? getString(R.string.itineraire)
                : getString(R.string.itineraire_arrivee, nom);
        carte.getOverlays().add(repere(arriveeLatitude, arriveeLongitude, arrivee, R.drawable.repere_precis));
        double margeLat = Math.max(0.005, (maxLat - minLat) * 0.2);
        double margeLon = Math.max(0.005, (maxLon - minLon) * 0.2);
        carte.zoomToBoundingBox(new BoundingBox(maxLat + margeLat, maxLon + margeLon,
                minLat - margeLat, minLon - margeLon), true, 80);
        carte.invalidate();
    }

    private Marker repere(double latitude, double longitude, int titre, int icone) {
        return repere(latitude, longitude, getString(titre), icone);
    }

    private Marker repere(double latitude, double longitude, String titre, int icone) {
        Marker repere = new Marker(carte);
        repere.setPosition(new GeoPoint(latitude, longitude));
        repere.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        repere.setIcon(ContextCompat.getDrawable(this, icone));
        repere.setTitle(titre);
        return repere;
    }

    private String distanceLisible(long metres) {
        if (metres >= 1000) return getString(R.string.distance_km,
                String.format(Locale.FRANCE, "%.1f", metres / 1000.0));
        return getString(R.string.distance_metres, metres);
    }

    private String dureeLisible(long secondes) {
        long minutes = Math.max(1, Math.round(secondes / 60.0));
        if (minutes < 60) return getString(R.string.itineraire_minutes, minutes);
        return getString(R.string.itineraire_heures, minutes / 60, minutes % 60);
    }

    @Override protected void onResume() {
        super.onResume();
        if (carte != null) carte.onResume();
    }

    @Override protected void onPause() {
        if (carte != null) carte.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (carte != null) carte.onDetach();
        super.onDestroy();
    }
}
