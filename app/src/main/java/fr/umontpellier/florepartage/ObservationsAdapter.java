package fr.umontpellier.florepartage;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Associe une observation à une carte de la liste locale. */
public class ObservationsAdapter extends ArrayAdapter<Observation> {
    public ObservationsAdapter(Context contexte) {
        super(contexte, R.layout.ligne_observation);
    }

    @Override
    public View getView(int position, View ligne, ViewGroup parent) {
        if (ligne == null) {
            ligne = LayoutInflater.from(getContext()).inflate(
                    R.layout.ligne_observation, parent, false);
        }
        Observation observation = getItem(position);
        ((TextView) ligne.findViewById(R.id.texteNom)).setText(observation.getInformations().getNomPlante());
        ((TextView) ligne.findViewById(R.id.texteLieu)).setText(observation.getInformations().getLieu());
        TextView date = ligne.findViewById(R.id.texteDate);
        date.setText(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.FRANCE)
                .format(new Date(observation.getEnregistreeLe())));
        return ligne;
    }
}
