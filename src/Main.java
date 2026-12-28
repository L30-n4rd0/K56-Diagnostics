package br.k56.diagnostico;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.os.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public class Main extends Activity{
 final int orange=0xffff942e, light=0xfffafafa, gray=0xffc5c9ce, ink=0xff151619;
 LinearLayout content;TextView status;SharedPreferences pref;
 String page="";Handler h=new Handler(Looper.getMainLooper());
 static volatile boolean saving;static volatile String done="";
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 GradientDrawable shape(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
 }
 TextView label(LinearLayout parent,String txt,int size,int color,boolean bold){
  TextView t=new TextView(this);t.setText(txt);t.setTextSize(size);t.setTextColor(color);t.setLineSpacing(0,1.05f);
  t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
  t.setPadding(0,dp(3),0,dp(5));parent.addView(t,-1,-2);return t;
 }
 void note(String text){label(content,text,16,gray,false);}
 Button action(String title,boolean primary,Runnable run){
  Button b=new Button(this);b.setText(title);b.setTextSize(17);b.setAllCaps(false);
  b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setTextColor(primary?ink:light);
  b.setPadding(dp(14),dp(9),dp(14),dp(9));b.setMinHeight(dp(49));b.setGravity(Gravity.CENTER);
  StateListDrawable states=new StateListDrawable();
  GradientDrawable selected=shape(primary?0xffffb969:0xff42464b,13);selected.setStroke(dp(2),primary?light:orange);
  states.addState(new int[]{android.R.attr.state_pressed},shape(primary?0xffdc7821:0xff57595f,13));
  states.addState(new int[]{android.R.attr.state_focused},selected);
  states.addState(new int[0],shape(primary?orange:0xff303236,13));b.setBackground(states);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(9);content.addView(b,lp);
  b.setOnClickListener(v->run.run());return b;
 }
 void screen(String id,String title,String detail){
  page=id;
  LinearLayout row=new LinearLayout(this);row.setBackgroundColor(ink);
  LinearLayout left=new LinearLayout(this);left.setOrientation(1);left.setGravity(Gravity.CENTER_VERTICAL);left.setBackgroundColor(0xff202022);
  left.setPadding(dp(19),dp(8),dp(19),dp(8));
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
  logo.setContentDescription("K56 Diagnostics");
  left.addView(logo,new LinearLayout.LayoutParams(-1,0,1f));
  status=label(left,detail,15,orange,true);status.setGravity(Gravity.CENTER);
  TextView foot=label(left,"Dados só no aparelho",13,gray,false);foot.setGravity(Gravity.CENTER);foot.setPadding(0,0,0,dp(13));
  row.addView(left,new LinearLayout.LayoutParams(0,-1,0.34f));
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  content=new LinearLayout(this);content.setOrientation(1);content.setGravity(Gravity.CENTER_VERTICAL);
  content.setPadding(dp(26),dp(15),dp(26),dp(18));scroll.addView(content,-1,-2);
  row.addView(scroll,new LinearLayout.LayoutParams(0,-1,0.66f));setContentView(row);
  label(content,title,26,light,true);
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 String access(){
  try{if(Monitor.permission())return Shizuku.getUid()==0?"Acesso avançado ativo":"Acesso parcial ativo";}catch(Exception ignored){}
  return "Acesso básico";
 }
 void home(){
  screen("home","Vamos começar?",access());
  note("Inicie a análise e use o aparelho normalmente. O relatório fica salvo em Downloads.");
  action("Iniciar diagnóstico",true,()->{
   if(pref.contains("start")||Monitor.running){route();return;}
   if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!pref.getBoolean("asked",false)){
    pref.edit().putBoolean("asked",true).apply();
    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},10);
   }else startNow();
  });
  action("Meus relatórios",false,this::history);
  action("Configurações",false,this::settings);
  if(!Monitor.permission())note("Para incluir dados dos jogos, autorize o Shizuku em Configurações.");
  else note("A análise pode registrar os nomes dos aplicativos que você abrir.");
 }
 public void onRequestPermissionsResult(int req,String[] p,int[] r){super.onRequestPermissionsResult(req,p,r);if(req==10)startNow();}
 void startNow(){
  if(Monitor.running||pref.contains("start")){route();return;}
  try{
   startForegroundService(new Intent(this,Monitor.class));
   screen("starting","Preparando a análise…","Aguarde");
   h.postDelayed(()->{if(page.equals("starting")){route();if(page.equals("home"))toast("Não foi possível iniciar. Tente novamente.");}},2200);
  }catch(Exception e){toast("Volte à tela inicial e tente novamente.");home();}
 }
 void active(){
  screen("active","Acompanhando o aparelho","Lendo informações…");
  note("Abra o jogo pelo botão de início do aparelho. Quando terminar, volte a este aplicativo.");
  if(Settings.canDrawOverlays(this))note("Arraste o ponto para movê-lo. Toque nele para voltar aqui.\nVerde • gravando     Amarelo • leitura parcial\nVermelho • falha na leitura");
  else note("O ponto flutuante está desligado. Você pode voltar pela lista de aplicativos recentes.");
  action("Encerrar acompanhamento",true,()->{
   if(Monitor.samples==0&&!Monitor.state.startsWith("Falha")){toast("Aguarde a primeira leitura.");return;}
   startService(new Intent(this,Monitor.class).setAction(Monitor.STOP));
   screen("finishing","Concluindo a leitura…","Aguarde");
  });
 }
 void options(){
  screen("options","Como deseja concluir?",pref.getBoolean("interrupted",false)?"Leituras recuperadas":"Leituras guardadas");
  note("As perguntas são opcionais. O relatório inclui as mesmas medições nos dois casos.");
  action("Responder perguntas",true,this::questions);
  note("Acrescente informações sobre sua experiência.");
  action("Pular perguntas",false,()->save("{}"));
  note("Gere o relatório completo agora.");
 }
 void questions(){
  screen("questions","Como foi sua experiência?","Tudo é opcional");
  note("Você pode deixar qualquer resposta em branco.");
  RadioGroup group=new RadioGroup(this);content.addView(group);
  for(String s:new String[]{"Excelente","Boa","Regular","Ruim","Péssima"}){
   RadioButton b=new RadioButton(this);b.setText(s);b.setTextSize(17);b.setId(View.generateViewId());b.setMinHeight(dp(45));group.addView(b);
  }
  label(content,"O que você percebeu?",19,light,true);
  ArrayList<CheckBox> checks=new ArrayList<>();
  for(String s:new String[]{"Lentidão","Travamentos","Aquecimento","Falhas na imagem","Falhas no som","O aplicativo fechou sozinho","Nenhum problema","Outro"}){
   CheckBox b=new CheckBox(this);b.setText(s);b.setTextSize(17);b.setMinHeight(dp(45));checks.add(b);content.addView(b);
   b.setOnCheckedChangeListener((v,on)->{if(on)for(CheckBox other:checks)if(other!=b&&(other==checks.get(6)||b==checks.get(6)))other.setChecked(false);});
  }
  label(content,"Quer contar mais alguma coisa?",18,light,true);
  EditText edit=new EditText(this);edit.setHint("Ex. O som falhou durante uma batalha.");edit.setMinLines(2);edit.setMaxLines(5);edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});content.addView(edit,-1,-2);
  action("Gerar relatório",true,()->{
   try{
    JSONObject a=new JSONObject();RadioButton b=group.findViewById(group.getCheckedRadioButtonId());if(b!=null)a.put("experiencia",b.getText().toString());
    JSONArray list=new JSONArray();for(CheckBox ck:checks)if(ck.isChecked())list.put(ck.getText().toString());
    a.put("percepcoes",list);a.put("observacao",edit.getText().toString());save(a.toString(2));
   }catch(Exception e){toast("Não foi possível guardar as respostas.");}
  });
 }
 static volatile String failure="";
 void choose(){
  Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("application/zip").putExtra(Intent.EXTRA_TITLE,Store.suggest(this))
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  try{startActivityForResult(pick,67);}catch(ActivityNotFoundException e){toast("O seletor de arquivos não está disponível. Tente salvar em Downloads.");}
 }
 @Override protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req!=67||!pref.contains("start")||Monitor.running||saving)return;
  if(result!=RESULT_OK||data==null||data.getData()==null){
   failure="Você cancelou a escolha. Suas leituras estão guardadas.";failed();return;
  }
  Uri u=data.getData();
  if(!"content".equals(u.getScheme())){failure="Escolha uma pasta local.";failed();return;}
  try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
  save(null,u);
 }
 void failed(){
  screen("failed","Exportação pendente","Leituras guardadas");
  note(failure);
  action("Tentar novamente",true,()->save(null));
  action("Escolher onde salvar",false,this::choose);
  note("Escolha Downloads ou uma pasta do cartão de memória.");
 }
 void save(String a){save(a,null);}
 void save(String a,Uri u){
  if(saving)return;saving=true;done="";screen("saving","Salvando seu relatório…","Aguarde");
  Context c=getApplicationContext();
  new Thread(()->{try{Store.save(c,a,u);done="ok";}catch(Exception e){failure=Store.reason(e);done="error";}finally{saving=false;}}).start();
 }
 void report(String name){
  screen("report","Relatório salvo","Concluído");
  note(pref.getBoolean("picked:"+name,false)?"Na pasta que você escolheu":"Downloads  ›  K56-Diagnostics");label(content,name,18,orange,true);
  note("O arquivo pode incluir nomes dos aplicativos usados e suas respostas. Compartilhe apenas com quem você escolher.");
  action("Compartilhar relatório",true,()->{
   try{
    Uri uri=Uri.parse(pref.getString("file:"+name,""));
    try(java.io.InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new Exception();}
    Intent send=new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newRawUri("Relatório",uri));
    startActivity(Intent.createChooser(send,"Compartilhar relatório"));
   }catch(Exception e){toast("Confira se o arquivo ainda está em Downloads e se há um aplicativo para compartilhar.");}
  });
  action("Concluir",false,this::home);
 }
 void history(){
  screen("history","Meus relatórios","Arquivos salvos");
  action("Voltar",false,this::home);
  ArrayList<String> keys=new ArrayList<>(pref.getAll().keySet());Collections.sort(keys,Collections.reverseOrder());int count=0;
  for(String k:keys)if(k.startsWith("file:")){
   String name=k.substring(5);action(name,false,()->report(name));count++;
  }
  if(count==0)note("Ao concluir sua primeira análise, o relatório aparecerá aqui.");
 }
 void settings(){
  screen("settings","Configurações",access());
  action("Voltar",false,this::home);
  note("O Shizuku permite ler mais dados, incluindo o nome e o uso de memória do aplicativo aberto. Nenhuma configuração do sistema é alterada.");
  action(Monitor.permission()?"Abrir Shizuku":"Permitir acesso pelo Shizuku",false,()->{
   try{
    if(Shizuku.pingBinder()&&!Monitor.permission()){Shizuku.requestPermission(56);return;}
    Intent i=getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
    if(i!=null){startActivity(i);return;}
   }catch(Exception ignored){}
   toast("Abra o Shizuku, inicie o serviço e volte aqui. Você também pode usar o acesso básico.");
  });
  note("O ponto sobre o jogo mostra se as leituras estão sendo gravadas.");
  action(Settings.canDrawOverlays(this)?"Ponto flutuante • ligado":"Permitir ponto flutuante",false,()->{
   try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Procure por ‘Exibir sobre outros apps’ nos ajustes do aparelho.");}
  });
  action(pref.getBoolean("slow",false)?"Intervalo de leitura • 10 segundos":"Intervalo de leitura • 5 segundos",false,()->{pref.edit().putBoolean("slow",!pref.getBoolean("slow",false)).apply();settings();});
  note("Toque para alternar. Um intervalo maior reduz a frequência das leituras.");
  note("Versão 1.0.1 • Sem envio automático. As permissões podem ser retiradas nos ajustes do aparelho ou no Shizuku.");
 }
 void route(){
  if(saving){screen("saving","Salvando seu relatório…","Aguarde");return;}
  if(Monitor.running){active();return;}
  if(pref.contains("start")){options();return;}
  home();
 }
 final Runnable refresh=new Runnable(){
  public void run(){
   if(!saving&&!done.isEmpty()){
    boolean ok=done.equals("ok");done="";
    if(ok)report(pref.getString("last",""));
    else failed();
   }else if(Monitor.running&&page.equals("starting"))active();
   else if((page.equals("active")||page.equals("finishing"))&&!Monitor.running)route();
   else if(page.equals("active"))status.setText(Monitor.state+"\n"+Monitor.samples+" leituras");
   else if(page.equals("settings")||page.equals("home"))status.setText(access());
   h.postDelayed(this,650);
  }
 };
 final Shizuku.OnRequestPermissionResultListener granted=(request,result)->{if(page.equals("settings"))settings();};
 public void onCreate(Bundle b){
  super.onCreate(b);pref=Store.prefs(this);
  Shizuku.addRequestPermissionResultListener(granted);
  if(pref.contains("start")&&!Monitor.running&&!saving){
   java.io.File f=new java.io.File(Store.dir(this),"Sessao.csv");
   if(!f.exists()||f.length()==0)pref.edit().remove("start").apply();
   else pref.edit().putBoolean("interrupted",true).apply();
  }
  route();
 }
 protected void onResume(){super.onResume();if(page.equals("settings"))settings();refresh.run();}
 protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
 protected void onDestroy(){Shizuku.removeRequestPermissionResultListener(granted);super.onDestroy();}
 public void onBackPressed(){
  if(page.equals("questions"))options();
  else if(page.equals("history")||page.equals("settings")||page.equals("report"))home();
  else moveTaskToBack(true);
 }
 public boolean dispatchKeyEvent(KeyEvent e){
  if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_B){if(e.getAction()==1)onBackPressed();return true;}
  if(e.getKeyCode()==KeyEvent.KEYCODE_BUTTON_A&&getCurrentFocus()!=null&&!(getCurrentFocus() instanceof EditText)){if(e.getAction()==1)getCurrentFocus().performClick();return true;}
  return super.dispatchKeyEvent(e);
 }
}
