package mx.clima;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.net.*;
import java.util.*;
import org.json.*;

public class Alerta extends BroadcastReceiver {
  static void programar(Context c,long cuando){
    AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent p=PendingIntent.getBroadcast(c,2,new Intent(c,Alerta.class),67108864);
    try{ a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cuando,p); }catch(SecurityException e){ a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cuando,p); }
  }
  public void onReceive(final Context c,Intent i){
    programar(c,System.currentTimeMillis()+600000);
    final PendingResult fin=goAsync();
    new Thread(){ public void run(){ try{ try{ version(c); }catch(Exception e){ android.util.Log.e("Clima","version",e); } revisar(c); }catch(Exception e){ android.util.Log.e("Clima","alerta",e); } finally{ fin.finish(); } }}.start();
  }
  static void version(Context c) throws Exception {
    SharedPreferences s=c.getSharedPreferences("estilo",0);
    String repo=Main.REPO;
    if(System.currentTimeMillis()-s.getLong("revisado",0)<3600000) return;
    s.edit().putLong("revisado",System.currentTimeMillis()).commit();
    HttpURLConnection h=(HttpURLConnection)new URL("https://api.github.com/repos/"+repo+"/releases/latest").openConnection();
    h.setConnectTimeout(3000); h.setReadTimeout(3000);
    JSONObject j=new JSONObject(new Scanner(h.getInputStream(),"UTF-8").useDelimiter("\\A").next());
    int v=Integer.parseInt(j.getString("tag_name").replaceFirst("^[vV]","").split("\\.")[0]);
    if(v>c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode&&v!=s.getInt("avisada",0)){
      avisar(c,20,"Actualización disponible","Toca para instalar la versión "+v+" de climaf3n1x");
      s.edit().putInt("avisada",v).commit();
    }
  }
  static void revisar(Context c) throws Exception {
    SharedPreferences s=c.getSharedPreferences("clima",0);
    String lat=s.getString("lat",null); if(lat==null) return;
    HttpURLConnection h=(HttpURLConnection)new URL("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+s.getString("lon","")+"&minutely_15=precipitation,weather_code,temperature_2m&hourly=uv_index&past_minutely_15=4&forecast_minutely_15=16&past_hours=2&forecast_hours=6&timeformat=unixtime&timezone=auto").openConnection();
    h.setConnectTimeout(4000); h.setReadTimeout(4000);
    JSONObject j=new JSONObject(new Scanner(h.getInputStream(),"UTF-8").useDelimiter("\\A").next());
    JSONObject m=j.getJSONObject("minutely_15"), u=j.getJSONObject("hourly");
    JSONArray t=m.getJSONArray("time"), p=m.getJSONArray("precipitation"), w=m.getJSONArray("weather_code"), g=m.getJSONArray("temperature_2m");
    int n=t.length();
    boolean[][] ev=new boolean[4][n]; long[] ini=new long[n];
    for(int k=0;k<n;k++){
      ini[k]=t.getLong(k);
      int cod=w.optInt(k);
      ev[0][k]=p.optDouble(k,0)>=0.1;
      ev[1][k]=cod<=1&&g.optDouble(k,0)>=25;
      ev[2][k]=cod==3;
      JSONArray ht=u.getJSONArray("time");
      for(int q=0;q<ht.length();q++) if(ini[k]>=ht.getLong(q)&&ini[k]<ht.getLong(q)+3600) ev[3][k]=u.getJSONArray("uv_index").optDouble(q,0)>=6;
    }
    String[] texto={"Lluvia","Sol muy fuerte","Cielo nublado","Radiación solar alta"};
    long ahora=System.currentTimeMillis()/1000;
    for(int e=0;e<4;e++) for(int k=1;k<n;k++){
      long inicio=e==0?ini[k]-900:ini[k];
      if(!ev[e][k]||ev[e][k-1]||inicio<=ahora) continue;
      long falta=inicio-ahora;
      if(falta<=2100){
        if(inicio-s.getLong("aviso"+e+lat+","+s.getString("lon",""),0)>7200){
          String hora=new java.text.SimpleDateFormat("HH:mm").format(new Date(inicio*1000));
          avisar(c,e+1,texto[e]+" en unos "+Math.max(1,Math.round(falta/60f))+" min",texto[e]+" a partir de las "+hora+" en "+s.getString("nombre",""));
          s.edit().putLong("aviso"+e+lat+","+s.getString("lon",""),inicio).commit();
        }
      } else if(falta<2400) programar(c,(inicio-1800)*1000);
      break;
    }
  }
  static void avisar(Context c,int id,String titulo,String texto) throws Exception {
    NotificationManager m=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    Notification.Builder n=new Notification.Builder(c).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(titulo).setContentText(texto).setAutoCancel(true)
      .setContentIntent(PendingIntent.getActivity(c,0,new Intent(c,Main.class),67108864));
    if(Build.VERSION.SDK_INT>=26){
      Class<?> k=Class.forName("android.app.NotificationChannel");
      Object canal=k.getConstructor(String.class,CharSequence.class,int.class).newInstance("previo","Avisos anticipados",4);
      NotificationManager.class.getMethod("createNotificationChannel",k).invoke(m,canal);
      Notification.Builder.class.getMethod("setChannelId",String.class).invoke(n,"previo");
    }
    m.notify(id,n.build());
  }
}
