package fr.umontpellier.florepartage;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.core.content.ContextCompat;

/** Recherche ponctuelle au premier plan, arrêtée au résultat, après 20 s ou à la sortie de l'écran. */
public class LocalisationTelephone {
    public interface Reception {
        void surPosition(Location position);
        void surErreur(int message);
    }

    private final Context application;
    private final LocationManager gestionnaire;
    private final Handler attente = new Handler(Looper.getMainLooper());
    private LocationListener ecouteur;
    private Runnable expiration;

    public LocalisationTelephone(Context contexte) {
        application = contexte.getApplicationContext();
        gestionnaire = (LocationManager) application.getSystemService(Context.LOCATION_SERVICE);
    }

    public boolean estEnCours() { return ecouteur != null; }

    public void chercher(Reception reception) {
        annuler();
        if (ContextCompat.checkSelfPermission(application, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(application, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            reception.surErreur(R.string.position_refusee);
            return;
        }
        ecouteur = new LocationListener() {
            @Override
            public void onLocationChanged(Location position) {
                long age = (SystemClock.elapsedRealtimeNanos() - position.getElapsedRealtimeNanos()) / 1000000;
                if (!estEnCours() || age < 0 || age > 120000) return;
                annuler();
                reception.surPosition(position);
            }

            // Ces trois méthodes restent nécessaires pour les versions Android anciennes.
            @Override public void onStatusChanged(String fournisseur, int statut, Bundle infos) { }
            @Override public void onProviderEnabled(String fournisseur) { }
            @Override public void onProviderDisabled(String fournisseur) { }
        };
        boolean demandeFaite = false;
        try {
            for (String fournisseur : gestionnaire.getProviders(true)) {
                if (LocationManager.GPS_PROVIDER.equals(fournisseur)
                        || LocationManager.NETWORK_PROVIDER.equals(fournisseur)) {
                    gestionnaire.requestLocationUpdates(fournisseur, 0, 0, ecouteur, Looper.getMainLooper());
                    demandeFaite = true;
                }
            }
        } catch (SecurityException | IllegalArgumentException erreur) {
            annuler();
            reception.surErreur(R.string.position_indisponible);
            return;
        }
        if (!demandeFaite) {
            annuler();
            reception.surErreur(R.string.position_desactivee);
            return;
        }
        expiration = () -> {
            annuler();
            reception.surErreur(R.string.position_indisponible);
        };
        attente.postDelayed(expiration, 20000);
    }

    public void annuler() {
        if (expiration != null) attente.removeCallbacks(expiration);
        expiration = null;
        if (ecouteur != null) {
            gestionnaire.removeUpdates(ecouteur);
            ecouteur = null;
        }
    }
}
