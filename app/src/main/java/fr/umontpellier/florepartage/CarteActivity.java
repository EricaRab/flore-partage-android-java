package fr.umontpellier.florepartage;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.util.ArrayList;

/** Carte OpenStreetMap : elle affiche les coordonnées publiées sur un vrai fond de rues. */
public class CarteActivity extends AppCompatActivity {
    private static final GeoPoint MONTPELLIER = new GeoPoint(43.63, 3.86);
    private MapView carte;

    @Override protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        preparerCacheOsmdroid();
        setContentView(R.layout.activity_carte);
        BarresSysteme.appliquer(this);
        carte = findViewById(R.id.carte);
        carte.setContentDescription(getString(R.string.carte_description));
        carte.setTileSource(TileSourceFactory.MAPNIK);
        carte.setBuiltInZoomControls(true);
        carte.setMultiTouchControls(true);
        carte.getController().setZoom(12.0);
        carte.getController().setCenter(MONTPELLIER);
        findViewById(R.id.boutonRetourCarte).setOnClickListener(vue -> finish());
        charger();
    }

    private void preparerCacheOsmdroid() {
        Configuration.getInstance().load(getApplicationContext(), getSharedPreferences("osmdroid", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        File base = new File(getCacheDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidBasePath(base);
        Configuration.getInstance().setOsmdroidTileCache(new File(base, "tiles"));
    }

    private void charger() {
        TextView message = findViewById(R.id.messageCarte);
        message.setText(R.string.chargement_observations);
        new Thread(() -> {
            ArrayList<PointCarte> points = new ArrayList<>();
            String erreur = null;
            try {
                String adresse = ConfigurationServeur.normaliser(ConfigurationServeur.lireAdresse(this));
                JSONArray valeurs = new ServeurApi(adresse).lireCarte(CriteresRecherche.lireDepuis(getIntent()));
                for (int i = 0; i < valeurs.length(); i++) points.add(PointCarte.depuisJson(valeurs.getJSONObject(i)));
            } catch (IllegalArgumentException exception) {
                erreur = getString(R.string.configurer_serveur_compte);
            } catch (Exception exception) {
                erreur = getString(R.string.erreur_connexion_serveur);
            }
            String resultat = erreur;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (resultat != null) {
                    message.setText(resultat);
                    return;
                }
                afficher(points);
            });
        }).start();
    }

    private void afficher(ArrayList<PointCarte> points) {
        TextView message = findViewById(R.id.messageCarte);
        message.setText(getResources().getQuantityString(R.plurals.nombre_resultats, points.size() == 1 ? 1 : 2, points.size()));
        carte.getOverlays().clear();
        if (points.isEmpty()) {
            carte.getController().setZoom(12.0);
            carte.getController().setCenter(MONTPELLIER);
            carte.invalidate();
            return;
        }
        double minLat = points.get(0).latitude, maxLat = minLat;
        double minLon = points.get(0).longitude, maxLon = minLon;
        for (PointCarte point : points) {
            minLat = Math.min(minLat, point.latitude); maxLat = Math.max(maxLat, point.latitude);
            minLon = Math.min(minLon, point.longitude); maxLon = Math.max(maxLon, point.longitude);
            carte.getOverlays().add(creerRepere(point));
        }
        double margeLat = Math.max(0.01, (maxLat - minLat) * 0.2);
        double margeLon = Math.max(0.01, (maxLon - minLon) * 0.2);
        carte.zoomToBoundingBox(new BoundingBox(maxLat + margeLat, maxLon + margeLon,
                minLat - margeLat, minLon - margeLon), true, 80);
        carte.invalidate();
    }

    private Marker creerRepere(PointCarte point) {
        Marker repere = new Marker(carte);
        repere.setPosition(new GeoPoint(point.latitude, point.longitude));
        repere.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        repere.setIcon(ContextCompat.getDrawable(this,
                point.approximatif ? R.drawable.repere_approximatif : R.drawable.repere_precis));
        repere.setTitle(point.nom);
        repere.setSnippet(getString(R.string.carte_repere, point.lieu,
                getString(point.approximatif ? R.string.lieu_approximatif : R.string.lieu_precis)));
        repere.setOnMarkerClickListener((marqueur, carteAffichee) -> {
            startActivity(new Intent(this, DetailPublicActivity.class)
                    .putExtra(DetailPublicActivity.EXTRA_ID, point.id));
            return true;
        });
        return repere;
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
