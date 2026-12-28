package br.k56.diagnostico;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.io.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public class Monitor extends Service{
 static volatile boolean running,finishing;
 static volatile int samples;
 static volatile String state="";
 static volatile String mode="basico";
 static final String STOP="finish";
 HandlerThread thread;Handler work;Handler ui=new Handler(Looper.getMainLooper());
 File dir;volatile IBinder remote;volatile boolean bound;boolean received;int step;View bubble;
 Shizuku.UserServiceArgs args;
 WindowManager wm; WindowManager.LayoutParams lp;
 static boolean permission(){
  try{return Shizuku.pingBinder() && Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;}catch(Exception e){return false;}
 }
 final ServiceConnection conn=new ServiceConnection(){
  public void onServiceConnected(ComponentName n,IBinder b){remote=b;}
  public void onServiceDisconnected(ComponentName n){remote=null;bound=false;paint(0xffffc34d);}
 };
 public IBinder onBind(Intent i){return null;}
 void connect(){
  try{
   if(!bound&&permission()){
    args=new Shizuku.UserServiceArgs(new ComponentName(this,Probe.class)).daemon(false).processNameSuffix("leituras").version(1);
    Shizuku.bindUserService(args,conn);bound=true;
   }
  }catch(Exception ignored){}
 }
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null && STOP.equals(i.getAction())){if(running)finishSession();else stopSelf();return START_NOT_STICKY;}
  if(running||finishing)return START_NOT_STICKY;
  SharedPreferences p=Store.prefs(this);
  if(p.contains("start")){stopSelf();return START_NOT_STICKY;}
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("monitor","Acompanhamento",NotificationManager.IMPORTANCE_LOW));
   PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
   startForeground(56,new Notification.Builder(this,"monitor").setSmallIcon(R.drawable.pulse).setContentTitle("Acompanhamento ativo").setContentText("Toque para voltar e encerrar.").setContentIntent(open).setOngoing(true).build());
   running=true;samples=0;mode="basico";state="Preparando a primeira leitura…";
   if(!p.edit().putLong("start",System.currentTimeMillis()).commit())throw new IOException();
   dir=Store.dir(this);if(!dir.mkdirs())throw new IOException();
   Store.write(dir,"Sessao.csv","time_ms,elapsed_ms,available_MiB,battery_pct,battery_temp_deciC,current_uA,thermalStatus,collector_cpu_ms,access,collector_pss_KiB,lowMemory,voltage_mV,charging\n",false);
   step=p.getBoolean("slow",false)?10000:5000;
   thread=new HandlerThread("Medicoes",android.os.Process.THREAD_PRIORITY_BACKGROUND);thread.start();work=new Handler(thread.getLooper());
   if(Settings.canDrawOverlays(this))try{overlay();}catch(Exception ignored){bubble=null;}
   connect();work.post(tick);
  }catch(Exception e){running=false;p.edit().remove("start").apply();state="Não foi possível iniciar. Confira o espaço livre.";stopSelf();}
  return START_NOT_STICKY;
 }
 JSONObject data(boolean first){
  IBinder b=remote;
  if(b!=null&&b.isBinderAlive()&&permission()){
   Parcel in=Parcel.obtain(),out=Parcel.obtain();
   try{
    in.writeInterfaceToken(Probe.NAME);
    if(b.transact(first?2:1,in,out,0)){
     out.readException();JSONObject j=new JSONObject(out.readString());
     if(j.has("uid"))return j;
    }
   }catch(Exception ignored){}finally{in.recycle();out.recycle();}
  }
  return Probe.sample(first,false);
 }
 void inventory()throws Exception{
  JSONObject j=new JSONObject();
  j.put("model",Build.MODEL).put("board",Build.BOARD).put("hardware",Build.HARDWARE).put("abis",new JSONArray(Build.SUPPORTED_ABIS))
   .put("android",Build.VERSION.RELEASE).put("kernel",System.getProperty("os.version")).put("build",Build.DISPLAY).put("patch",Build.VERSION.SECURITY_PATCH)
   .put("interval_after_sample_ms",step).put("overlay",bubble!=null);
  ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(mem);
  j.put("total_bytes",mem.totalMem);
  for(FeatureInfo f:getPackageManager().getSystemAvailableFeatures()){
   if(f.name==null)j.put("gles",f.getGlEsVersion());
   else if(f.name.contains("vulkan")||f.name.contains("opengles"))j.put(f.name,f.version);
  }
  android.hardware.display.DisplayManager dm=getSystemService(android.hardware.display.DisplayManager.class);
  Display display=dm.getDisplay(0);if(display!=null)j.put("display",display.getMode().toString());
  JSONArray controls=new JSONArray();
  for(int id:InputDevice.getDeviceIds()){
   InputDevice dev=InputDevice.getDevice(id);if(dev==null||dev.isVirtual()||!dev.supportsSource(InputDevice.SOURCE_GAMEPAD))continue;
   JSONObject pad=new JSONObject().put("model",dev.getName());
   for(InputDevice.MotionRange axis:dev.getMotionRanges())pad.put("axis_"+axis.getAxis(),axis.getMin()+".."+axis.getMax());
   pad.put("R2",dev.hasKeys(KeyEvent.KEYCODE_BUTTON_R2)[0]);controls.put(pad);
  }
  j.put("controls",controls);
  JSONArray disks=new JSONArray();
  for(File path:getExternalFilesDirs(null))if(path!=null)disks.put(new JSONObject().put("total",path.getTotalSpace()).put("free",path.getUsableSpace()));
  j.put("volumes",disks);
  Store.write(dir,"Hardware.json",j.toString(2),false);
  Store.write(dir,"OpenGL.json",Video.info(),false);
 }
 final Runnable tick=new Runnable(){
  public void run(){
   try{
    if(samples==0)try{inventory();}catch(Exception e){Store.write(dir,"Erros.txt","Inventário parcial\n",true);}
    if(samples%4==3&&remote==null)ui.post(()->{if(running&&!finishing)connect();});
    JSONObject j=data(samples==0||(!received&&remote!=null));
    if(j.has("vulkan")){
     Store.write(dir,"Vulkan.json",j.getJSONObject("vulkan").toString(2),false);j.remove("vulkan");
     received=true;
    }
    int uid=j.optInt("uid",-1);
    mode=uid==0?"root":uid==2000?"adb":"basico";
    long t=System.currentTimeMillis();
    j.put("time_ms",t).put("access",mode);
    ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(m);
    Intent batt=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    BatteryManager bm=getSystemService(BatteryManager.class);
    int current=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
    String row=t+","+SystemClock.elapsedRealtime()+","+m.availMem/1048576+","+bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+","+
     (batt==null?"":batt.getIntExtra("temperature",-1))+","+(current==Integer.MIN_VALUE?"":current)+","+getSystemService(PowerManager.class).getCurrentThermalStatus()+","+android.os.Process.getElapsedCpuTime()+","+mode+","+Debug.getPss()+","+m.lowMemory+","+(batt==null?"":batt.getIntExtra("voltage",-1))+","+bm.isCharging()+"\n";
    Store.write(dir,"Leituras.jsonl",j.toString()+"\n",true);
    Store.write(dir,"Sessao.csv",row,true);
    samples++;
    boolean ok=uid==0&&!j.has("error")&&j.has("cpu")&&j.has("app");
    state=ok?"Leituras em andamento":"Leituras em andamento • algumas informações indisponíveis";
    ui.post(()->paint(ok?0xff60df9a:0xffffc34d));
   }catch(Exception e){state="Falha na leitura. Tentando novamente…";ui.post(()->paint(0xffff6262));}
   if(!finishing&&running)work.postDelayed(this,step);
  }
 };
 void finishSession(){
  if(finishing)return;
  finishing=true;work.removeCallbacks(tick);
  work.post(()->ui.post(()->{
   if(samples==0){
    Store.prefs(this).edit().remove("start").apply();
    android.widget.Toast.makeText(this,"Não houve leituras. Verifique o espaço disponível.",android.widget.Toast.LENGTH_LONG).show();
   }
   running=false;finishing=false;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
  }));
 }
 void paint(int color){
  if(bubble==null)return;
  GradientDrawable g=new GradientDrawable();g.setShape(GradientDrawable.OVAL);g.setColor(color);g.setStroke(3,0xff17181b);
  bubble.setBackground(g);
 }
 void overlay(){
  wm=getSystemService(WindowManager.class);float density=getResources().getDisplayMetrics().density;
  int size=(int)(18*density);
  lp=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  lp.gravity=Gravity.TOP|Gravity.LEFT;
  Rect bounds=wm.getCurrentWindowMetrics().getBounds();
  SharedPreferences p=Store.prefs(this);
  lp.x=Math.min(bounds.width()-size,p.getInt("x",bounds.width()-size-32));lp.y=Math.min(bounds.height()-size,p.getInt("y",30));
  bubble=new View(this);paint(0xff9d9d9d);bubble.setContentDescription("Voltar ao diagnóstico");
  bubble.setOnClickListener(v->{try{startActivity(new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}catch(Exception ignored){}});
  bubble.setOnTouchListener(new View.OnTouchListener(){
   float x,y;int a,b;boolean moved;
   public boolean onTouch(View v,MotionEvent e){
    if(e.getAction()==0){x=e.getRawX();y=e.getRawY();a=lp.x;b=lp.y;moved=false;}
    int dx=(int)(e.getRawX()-x),dy=(int)(e.getRawY()-y);
    if(e.getAction()==2 && (moved||Math.abs(dx)+Math.abs(dy)>5*density)){
     moved=true;lp.x=Math.max(0,Math.min(bounds.width()-size,a+dx));lp.y=Math.max(0,Math.min(bounds.height()-size,b+dy));wm.updateViewLayout(v,lp);
    }
    if(e.getAction()==1){if(moved)p.edit().putInt("x",lp.x).putInt("y",lp.y).apply();else v.performClick();}
    return true;
   }
  });
  wm.addView(bubble,lp);
 }
 public void onDestroy(){
  if(running)Store.prefs(this).edit().putBoolean("interrupted",true).apply();
  running=false;finishing=false;
  if(thread!=null)thread.quitSafely();
  if(bound)try{Shizuku.unbindUserService(args,conn,true);}catch(Exception ignored){}
  if(bubble!=null)try{wm.removeView(bubble);}catch(Exception ignored){}
  super.onDestroy();
 }
}
