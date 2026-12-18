package fr.umontpellier.florepartage;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Réserve la place des barres système sur les écrans qui n'ont pas de gestion propre. */
final class BarresSysteme {
    private BarresSysteme() {
    }

    static void appliquer(Activity activite) {
        View racine = activite.findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(racine, (vue, insets) -> {
            Insets marges = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vue.setPadding(marges.left, marges.top, marges.right, marges.bottom);
            return insets;
        });
    }
}
