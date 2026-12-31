package mx.clima;
import android.app.PendingIntent;
import android.app.AlarmManager;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.net.*;
import java.util.Scanner;
import org.json.*;

public class Widget extends AppWidgetProvider {
  static final String TICK="mx.clima.TICK";
  public void onUpdate(Context c, AppWidgetManager m, int[] ids){ programar(c); pintar(c,m,ids,goAsync()); }
  public void onReceive(Context c, Intent i){
    if(!TICK.equals(i.getAction())){ super.onReceive(c,i); return; }
    AppWidgetManager m=AppWidgetManager.getInstance(c);
    int[] ids=m.getAppWidgetIds(new ComponentName(c,Widget.class));
    if(ids.length==0) return;
    if(!c.getSharedPreferences("estilo",0).getString("azar","").equals("no")){
      float[] hsv={(float)(Math.random()*360),0.55f,1f};
      c.getSharedPreferences("clima",0).edit().putInt("color",android.graphics.Color.HSVToColor(hsv)).commit();
    }
    RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
    colorear(c,v);
    m.partiallyUpdateAppWidget(ids,v);
    if(System.currentTimeMillis()-c.getSharedPreferences("clima",0).getLong("wcuando",0)>1800000) pintar(c,m,ids,goAsync());
    programar(c);
  }
  static long grados(double t,String u){ return Math.round(u.equals("F")?t*9/5+32:t); }
  static void colorear(Context c,RemoteViews v){
    SharedPreferences e=c.getSharedPreferences("estilo",0);
    int c1=-1,c2=-1;
    try{ c1=android.graphics.Color.parseColor(e.getString("c1","#ffffff")); c2=android.graphics.Color.parseColor(e.getString("c2","#ffffff")); }catch(Exception x){}
    int reloj=e.getString("azar","").equals("no")?c1:c.getSharedPreferences("clima",0).getInt("color",c1);
    v.setTextColor(R.id.hora,reloj); v.setTextColor(R.id.seg,reloj); v.setTextColor(R.id.fecha,reloj);
    v.setTextColor(R.id.temp,c1); v.setTextColor(R.id.lugar,c2); v.setTextColor(R.id.info,c2);
  }
  public void onDisabled(Context c){ ((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(tick(c)); }
  static PendingIntent tick(Context c){ return PendingIntent.getBroadcast(c,1,new Intent(c,Widget.class).setAction(TICK),67108864); }
  static void programar(Context c){
    AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
    long t=(System.currentTimeMillis()/60000+1)*60000;
    try{ a.setExact(AlarmManager.RTC,t,tick(c)); }catch(SecurityException e){ a.set(AlarmManager.RTC,t,tick(c)); }
  }
  static void pintar(final Context c, final AppWidgetManager m, final int[] ids, final BroadcastReceiver.PendingResult fin){
    new Thread(){ public void run(){
      try{
        SharedPreferences s=c.getSharedPreferences("clima",0);
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
        v.setOnClickPendingIntent(R.id.raiz,PendingIntent.getActivity(c,0,new Intent(c,Main.class),67108864));
        colorear(c,v);
        String lat=s.getString("lat",null);
        String unidad=c.getSharedPreferences("estilo",0).getString("unidad","C");
        if(lat!=null){
          v.setTextViewText(R.id.lugar,s.getString("nombre",""));
          if((lat+","+s.getString("lon","")+unidad).equals(s.getString("wsitio",""))){
            v.setTextViewText(R.id.temp,s.getString("wtemp","--°"));
            v.setTextViewText(R.id.info,s.getString("winfo","")+"\nDatos de las "+new java.text.SimpleDateFormat("HH:mm").format(new java.util.Date(s.getLong("wcuando",0))));
          } else { v.setTextViewText(R.id.temp,"--°"); v.setTextViewText(R.id.info,"Sin conexión. Toca para abrir."); }
          try{
            HttpURLConnection h=(HttpURLConnection)new URL("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+s.getString("lon","")+"&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto").openConnection();
            h.setConnectTimeout(4000); h.setReadTimeout(4000);
            JSONObject j=new JSONObject(new Scanner(h.getInputStream(),"UTF-8").useDelimiter("\\A").next());
            JSONObject a=j.getJSONObject("current"), d=j.getJSONObject("daily");
            int w=a.getInt("weather_code");
            String cielo=w==0?"Despejado":w<=2?"Parcialmente nublado":w==3?"Nublado":w<=48?"Niebla":w>=95?"Tormenta":(w>=71&&w<=77)||w==85||w==86?"Nieve":"Lluvia";
            String vt=(grados(a.getDouble("temperature_2m"),unidad)+"°");
            String vi=(cielo+"\n"+grados(d.getJSONArray("temperature_2m_max").getDouble(0),unidad)+"° / "+grados(d.getJSONArray("temperature_2m_min").getDouble(0),unidad)+"°  ·  lluvia "+d.getJSONArray("precipitation_probability_max").optInt(0)+" %");
            v.setTextViewText(R.id.temp,vt); v.setTextViewText(R.id.info,vi);
            s.edit().putString("wtemp",vt).putString("winfo",vi).putString("wsitio",lat+","+s.getString("lon","")+unidad).putLong("wcuando",System.currentTimeMillis()).commit();
          }catch(Exception e){ android.util.Log.e("Clima","widget",e); }
        }
        m.updateAppWidget(ids,v);
      }finally{ if(fin!=null) fin.finish(); }
    }}.start();
  }
}
