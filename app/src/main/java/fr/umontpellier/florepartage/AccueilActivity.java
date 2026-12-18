package fr.umontpellier.florepartage;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Accueil et accès au formulaire. */
public class AccueilActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle etatSauvegarde) {
        super.onCreate(etatSauvegarde);
        setContentView(R.layout.activity_accueil);
        BarreNavigation.installer(this, R.id.navAccueil);

        // La même adaptation aux barres système figure dans le modèle TP2.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.ecranAccueil),
                (vue, insets) -> {
                    Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
                    return insets;
                });

        View boutonObservation = findViewById(R.id.boutonObservation);
        boutonObservation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View vue) {
                if (SessionUtilisateur.lire(AccueilActivity.this) == null) {
                    Toast.makeText(AccueilActivity.this, R.string.connexion_necessaire_creation, Toast.LENGTH_LONG).show();
                    startActivity(new Intent(AccueilActivity.this, CompteActivity.class));
                    return;
                }
                Intent intention = new Intent(AccueilActivity.this, PublicationActivity.class);
                startActivity(intention);
            }
        });

        findViewById(R.id.boutonListeObservations).setOnClickListener(vue -> {
            Intent intention = new Intent(this, ListeObservationsActivity.class);
            startActivity(intention);
        });
        findViewById(R.id.boutonServeur).setOnClickListener(vue -> {
            Intent intention = new Intent(this, ParametresServeurActivity.class);
            startActivity(intention);
        });
        findViewById(R.id.boutonCompte).setOnClickListener(vue ->
                startActivity(new Intent(this, CompteActivity.class)));
        findViewById(R.id.boutonFilPublic).setOnClickListener(vue ->
                startActivity(new Intent(this, FilPublicActivity.class)));
        findViewById(R.id.boutonCommunaute).setOnClickListener(vue ->
                startActivity(new Intent(this, ReseauActivity.class)));
        findViewById(R.id.boutonNotifications).setOnClickListener(vue ->
                startActivity(new Intent(this, NotificationsActivity.class)));
        findViewById(R.id.boutonGroupes).setOnClickListener(vue ->
                startActivity(new Intent(this, GroupesActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        NotificationsFlore.verifier(this, null);
        EnregistrementPush.enregistrer(this);
    }
}

