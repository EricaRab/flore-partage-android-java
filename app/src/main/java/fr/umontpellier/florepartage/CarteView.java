package fr.umontpellier.florepartage;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Vue personnalisée qui dessine les points de la carte et gère la sélection d'un repère.
 */
@Deprecated
public final class CarteView extends View {
    private final Paint peinture = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<PointCarte> points = new ArrayList<>();
    private final ArrayList<float[]> positions = new ArrayList<>();
    private double minLat, maxLat, minLon, maxLon;
    private int largeur, hauteur;
    private PointCarteSelection selection;
    public interface PointCarteSelection { void choisir(PointCarte point); }
    public CarteView(Context contexte) { this(contexte, null); }
    public CarteView(Context contexte, AttributeSet attributs) {
        super(contexte, attributs);
        peinture.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        setContentDescription(contexte.getString(R.string.carte_description));
    }
    public void setSelection(PointCarteSelection valeur) { selection = valeur; }
    public void afficher(List<PointCarte> valeurs) { points.clear(); points.addAll(valeurs); recalculer(); invalidate(); }
    private void recalculer() {
        if (points.isEmpty()) { positions.clear(); return; }
        minLat=maxLat=points.get(0).latitude; minLon=maxLon=points.get(0).longitude;
        for (PointCarte p : points) { minLat=Math.min(minLat,p.latitude); maxLat=Math.max(maxLat,p.latitude); minLon=Math.min(minLon,p.longitude); maxLon=Math.max(maxLon,p.longitude); }
        if (maxLat-minLat < .01) { minLat-=.005; maxLat+=.005; }
        if (maxLon-minLon < .01) { minLon-=.005; maxLon+=.005; }
        calculerPositions();
    }
    private void calculerPositions() {
        positions.clear();
        if (points.isEmpty() || largeur == 0 || hauteur == 0) return;
        for (PointCarte p : points) {
            float x = (float) (20 + (p.longitude - minLon) / (maxLon - minLon) * (largeur - 40));
            float y = (float) (hauteur - 20 - (p.latitude - minLat) / (maxLat - minLat) * (hauteur - 40));
            positions.add(new float[]{x, y});
        }
    }
    @Override protected void onSizeChanged(int w, int h, int ancienneLargeur, int ancienneHauteur) {
        super.onSizeChanged(w, h, ancienneLargeur, ancienneHauteur);
        largeur = w; hauteur = h; calculerPositions();
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); int w=getWidth(), h=getHeight(); c.drawColor(Color.rgb(232,244,235));
        peinture.setColor(Color.rgb(186,214,192)); peinture.setStrokeWidth(2);
        for(int i=1;i<5;i++) { float x=w*i/5f,y=h*i/5f; c.drawLine(x,0,x,h,peinture); c.drawLine(0,y,w,y,peinture); }
        for (int i = 0; i < points.size() && i < positions.size(); i++) {
            PointCarte p = points.get(i); float[] q = positions.get(i);
            peinture.setColor(p.approximatif ? Color.rgb(241,145,58) : Color.rgb(39,109,69)); c.drawCircle(q[0],q[1],13,peinture);
            peinture.setStyle(Paint.Style.STROKE); peinture.setColor(Color.WHITE); peinture.setStrokeWidth(3); c.drawCircle(q[0],q[1],13,peinture); peinture.setStyle(Paint.Style.FILL);
        }
        peinture.setTextSize(26); peinture.setColor(Color.DKGRAY); c.drawText(getContext().getString(R.string.carte_nord), 12, 30, peinture);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if(e.getAction()!=MotionEvent.ACTION_UP) return true;
        performClick();
        for(int i=0;i<positions.size();i++){float[] q=positions.get(i); if(Math.hypot(e.getX()-q[0],e.getY()-q[1])<34 && selection!=null){selection.choisir(points.get(i)); return true;}}
        return true;
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
