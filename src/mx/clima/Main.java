package mx.clima;
import android.app.*;
import android.os.*;
import android.webkit.*;
import android.content.Context;
import java.io.InputStream;
import java.util.Scanner;

public class Main extends Activity {
  static final String REPO="cascf3n1x1/climaf3n1x";
  static final String NOTIF="android.permission.POST_NOTIFICATIONS", LOC="android.permission.ACCESS_FINE_LOCATION", COARSE="android.permission.ACCESS_COARSE_LOCATION";
  WebView web; ValueCallback<android.net.Uri[]> archivo; GeolocationPermissions.Callback geo; String origen;

  protected void onCreate(Bundle b){
    super.onCreate(b);
    web=new WebView(this);
    android.widget.FrameLayout marco=new android.widget.FrameLayout(this);
    marco.setBackgroundColor(0xff394257);
    marco.setFitsSystemWindows(true);
    marco.addView(web);
    setContentView(marco);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setGeolocationEnabled(true);
    web.addJavascriptInterface(new Puente(),"Android");
    web.setWebViewClient(new WebViewClient(){
      public boolean shouldOverrideUrlLoading(WebView v,String u){
        try{ startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(u))); }catch(Exception e){ android.util.Log.e("Clima","enlace",e); }
        return true;
      }
    });
    web.setWebChromeClient(new WebChromeClient(){
      public boolean onShowFileChooser(WebView v,ValueCallback<android.net.Uri[]> cb,FileChooserParams p){
        if(archivo!=null) archivo.onReceiveValue(null);
        archivo=cb;
        try{ startActivityForResult(p.createIntent(),9); }catch(Exception e){ archivo=null; return false; }
        return true;
      }
      public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c){
        if(tiene(LOC)||tiene(COARSE)) c.invoke(o,true,false);
        else { geo=c; origen=o; requestPermissions(new String[]{LOC,COARSE},1); }
      }
    });
    Alerta.programar(this,System.currentTimeMillis()+5000);
    if(!getSharedPreferences("estilo",0).getBoolean("pedido",false)){ getSharedPreferences("estilo",0).edit().putBoolean("pedido",true).commit(); pedirTodo(); }
    try(InputStream in=getAssets().open("index.html")){
      String html=new Scanner(in,"UTF-8").useDelimiter("\\A").next();
      web.loadDataWithBaseURL("https://clima.local/",html,"text/html","UTF-8",null);
    }catch(Exception e){ throw new RuntimeException(e); }
  }
  void pedirTodo(){
    java.util.ArrayList<String> f=new java.util.ArrayList<String>();
    if(!tiene(LOC)){ f.add(LOC); f.add(COARSE); }
    if(Build.VERSION.SDK_INT>=33&&!tiene(NOTIF)) f.add(NOTIF);
    if(f.isEmpty()) bateria(); else requestPermissions(f.toArray(new String[0]),3);
  }
  void bateria(){
    PowerManager p=(PowerManager)getSystemService(Context.POWER_SERVICE);
    if(p.isIgnoringBatteryOptimizations(getPackageName())) return;
    try{ startActivity(new android.content.Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",android.net.Uri.parse("package:"+getPackageName()))); }catch(Exception e){ android.util.Log.e("Clima","bateria",e); }
  }
  protected void onActivityResult(int code,int res,android.content.Intent d){
    if(code==9&&archivo!=null){ archivo.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res,d)); archivo=null; }
  }
  boolean tiene(String p){ return checkSelfPermission(p)==0; }
  public void onRequestPermissionsResult(int code,String[] p,int[] r){
    if(code==3) bateria();
    if(code==1&&geo!=null){ geo.invoke(origen,tiene(LOC)||tiene(COARSE),false); geo=null; }
  }
  class Puente {
    @JavascriptInterface public int version(){
      try{ return getPackageManager().getPackageInfo(getPackageName(),0).versionCode; }catch(Exception e){ return 0; }
    }
    @JavascriptInterface public void instalar(final String url){
      if(!url.startsWith("https://github.com/"+REPO+"/releases/download/")) return;
      final android.app.DownloadManager d=(android.app.DownloadManager)getSystemService(Context.DOWNLOAD_SERVICE);
      final long id=d.enqueue(new android.app.DownloadManager.Request(android.net.Uri.parse(url))
        .setTitle("Actualización de climaf3n1x").setMimeType("application/vnd.android.package-archive")
        .setNotificationVisibility(1));
      new Thread(){ public void run(){
        for(int i=0;i<600;i++){
          android.os.SystemClock.sleep(1000);
          android.database.Cursor c=d.query(new android.app.DownloadManager.Query().setFilterById(id));
          int estado=c.moveToFirst()?c.getInt(c.getColumnIndex("status")):16;
          c.close();
          if(estado==8){
            try{ startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW)
              .setDataAndType(d.getUriForDownloadedFile(id),"application/vnd.android.package-archive")
              .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION|android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch(Exception e){ android.util.Log.e("Clima","instalar",e); }
            return;
          }
          if(estado==16) return;
        }
      }}.start();
    }
    @JavascriptInterface public String leer(String k){ return getSharedPreferences("estilo",0).getString(k,""); }
    @JavascriptInterface public void escribir(String k,String v){ getSharedPreferences("estilo",0).edit().putString(k,v).commit(); }
    @JavascriptInterface public void refrescar(){
      android.appwidget.AppWidgetManager m=android.appwidget.AppWidgetManager.getInstance(Main.this);
      Widget.pintar(getApplicationContext(),m,m.getAppWidgetIds(new android.content.ComponentName(Main.this,Widget.class)),null);
    }
    @JavascriptInterface public String lugar(){
      android.content.SharedPreferences s=getSharedPreferences("clima",0);
      if(!s.contains("lat")) return "";
      try{ return new org.json.JSONObject().put("lat",Double.parseDouble(s.getString("lat",""))).put("lon",Double.parseDouble(s.getString("lon",""))).put("nombre",s.getString("nombre","")).toString(); }catch(Exception e){ return ""; }
    }
    @JavascriptInterface public void guardar(String lat,String lon,String nombre){
      getSharedPreferences("clima",0).edit().putString("lat",lat).putString("lon",lon).putString("nombre",nombre).commit();
      android.appwidget.AppWidgetManager m=android.appwidget.AppWidgetManager.getInstance(Main.this);
      Alerta.programar(Main.this,System.currentTimeMillis()+2000);
      Widget.pintar(getApplicationContext(),m,m.getAppWidgetIds(new android.content.ComponentName(Main.this,Widget.class)),null);
    }
    @JavascriptInterface public boolean permitido(){ return Build.VERSION.SDK_INT<33||tiene(NOTIF); }
    @JavascriptInterface public void pedirPermiso(){
      runOnUiThread(new Runnable(){ public void run(){ pedirTodo(); }});
    }
    @JavascriptInterface public void avisar(String titulo,String texto){
      try{
        NotificationManager m=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder n=new Notification.Builder(Main.this).setSmallIcon(android.R.drawable.ic_dialog_info)
          .setContentTitle(titulo).setContentText(texto).setStyle(new Notification.BigTextStyle().bigText(texto));
        if(Build.VERSION.SDK_INT>=26){
          Class<?> c=Class.forName("android.app.NotificationChannel");
          Object canal=c.getConstructor(String.class,CharSequence.class,int.class).newInstance("clima","Avisos del clima",3);
          NotificationManager.class.getMethod("createNotificationChannel",c).invoke(m,canal);
          Notification.Builder.class.getMethod("setChannelId",String.class).invoke(n,"clima");
        }
        m.notify(1,n.build());
      }catch(Exception e){ android.util.Log.e("Clima","aviso",e); }
    }
  }
}
