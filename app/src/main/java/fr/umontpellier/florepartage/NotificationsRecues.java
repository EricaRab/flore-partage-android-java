package fr.umontpellier.florepartage;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Réponse de {@code GET /api/notifications} : la liste et le nombre de non-lues. */
public final class NotificationsRecues {
    private final List<NotificationPublique> notifications;
    private final long nonLues;

    public NotificationsRecues(List<NotificationPublique> notifications, long nonLues) {
        this.notifications = notifications;
        this.nonLues = nonLues;
    }

    public List<NotificationPublique> getNotifications() { return notifications; }
    public long getNonLues() { return nonLues; }

    public static NotificationsRecues depuisJson(JSONObject objet) throws JSONException {
        JSONArray tableau = objet.getJSONArray("notifications");
        ArrayList<NotificationPublique> liste = new ArrayList<>();
        for (int i = 0; i < tableau.length(); i++) {
            liste.add(NotificationPublique.depuisJson(tableau.getJSONObject(i)));
        }
        return new NotificationsRecues(liste, objet.optLong("nonLues", 0));
    }
}
