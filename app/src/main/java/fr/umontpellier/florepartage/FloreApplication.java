package fr.umontpellier.florepartage;

import android.app.Application;

/** Prépare le canal de notifications dès le démarrage de l'application. */
public class FloreApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        NotificationsFlore.creerCanal(this);
    }
}
