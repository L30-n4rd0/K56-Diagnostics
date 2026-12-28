package br.k56.diagnostico;
import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.util.*;
import java.text.*;
import java.io.*;
class Store{
 static final String PATH="Download/K56-Diagnostics/";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("local",0);}
 static File dir(Context c){return new File(c.getFilesDir(),"s"+prefs(c).getLong("start",0));}
 static void write(File dir,String name,String body,boolean append)throws IOException{
  try(FileOutputStream s=new FileOutputStream(new File(dir,name),append)){s.write(body.getBytes("UTF-8"));}
 }
 static String date(long time,String fmt){return new SimpleDateFormat(fmt,Locale.US).format(new Date(time));}
 static void save(Context c,String answers,Uri choice)throws Exception{
  step=1;
  SharedPreferences p=prefs(c);
  File d=dir(c);
  long start=p.getLong("start",0);
  if(answers!=null && (!answers.equals("{}")||!new File(d,"Questionario.json").exists()))write(d,"Questionario.json",answers,false);
  int count=0,extra=0;long end=start;double low=Double.MAX_VALUE,high=0;
  try(BufferedReader r=new BufferedReader(new FileReader(new File(d,"Sessao.csv")))){
   String l;r.readLine();
   while((l=r.readLine())!=null){
    String[] a=l.split(",",-1);if(a.length<9)continue;
    try{end=Long.parseLong(a[0]);double free=Double.parseDouble(a[2]);low=Math.min(low,free);high=Math.max(high,free);count++;if(!a[8].equals("basico"))extra++;}catch(Exception ignored){}
   }
  }
  if(count==0)throw new IOException("Sem amostras");
  write(d,"Permissoes.json",new org.json.JSONObject().put("shizuku_samples",extra).put("basic_samples",count-extra).put("internet",false).put("access_by_sample","Sessao.csv").toString(2),false);
  String fmt="dd/MM/yyyy HH:mm:ss Z";
  write(d,"Resumo.txt","K56 Diagnostics 1.0.1 • "+android.os.Build.MODEL+"\nInício: "+date(start,fmt)+"\nÚltima leitura: "+date(end,fmt)+"\nLeituras: "+count+" (com acesso adicional: "+extra+")\nMemória disponível: "+(long)low+" a "+(long)high+" MiB\n"+(p.getBoolean("interrupted",false)?"Sessão interrompida. Dados parciais.\n":"")+
   "Os detalhes Vulkan dependem do serviço gráfico do sistema. Um objeto vazio indica consulta indisponível.\nA ausência de um campo indica leitura indisponível. O registro não determina a causa de falhas.\nSessao.csv: horários em milissegundos. Temperatura da bateria em décimos de °C. current_now em µA conforme o fabricante. thermalStatus é o estado térmico geral do Android. CPU do coletor em ms acumulados do processo principal.\nLeituras.jsonl: cada linha é uma amostra do sistema. Valores de sensores e frequências nas unidades do kernel. Não interpretar pa-thmzone como temperatura da CPU. cpuN fornece contadores cumulativos de /proc/stat. app é o pacote em primeiro plano, quando detectado, com memória do processo principal. present_ns são janelas móveis do compositor, podem se sobrepor, não equivalem à velocidade interna do jogo. Remover duplicatas antes de calcular intervalos.\n",false);
  ContentResolver cr=c.getContentResolver();
  String name=suggest(c);
  boolean automatic=choice==null;
  Uri u=choice;
  ContentValues v=new ContentValues();
  if(automatic){
   step=2;
   v.put("_display_name",name);v.put("mime_type","application/zip");
   v.put("relative_path",PATH);v.put("is_pending",1);
   u=cr.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);
  }
  if(u==null)throw new IOException("No destination");
  boolean published=false;
  try{
   step=3;
   long check=Archive.write(d,cr.openOutputStream(u,"w"));
   step=4;
   Archive.verify(cr.openInputStream(u),check);
   step=5;
   if(automatic){
    v.clear();v.put("is_pending",0);
    if(cr.update(u,v,null,null)<1)throw new IOException("Publish");
   }
   published=true;
   String real=name;
   try(android.database.Cursor rows=cr.query(u,new String[]{"_display_name"},null,null,null)){
    if(rows!=null&&rows.moveToFirst()&&!rows.isNull(0))real=rows.getString(0);
   }catch(Exception ignored){}
   String key=real;int i=1;
   while(p.contains("file:"+key))key=real+" ("+(++i)+")";
   step=6;
   if(!p.edit().putString("file:"+key,u.toString()).putBoolean("picked:"+key,!automatic)
       .putString("last",key).remove("start").remove("interrupted").commit()){
    p.edit().putLong("start",start).putBoolean("interrupted",true).apply();
    throw new IOException("History");
   }
  }catch(Exception e){
   if(automatic&&!published)try{cr.delete(u,null,null);}catch(Exception ignored){}
   throw e;
  }
  new File(c.getCacheDir(),"export.tmp").delete();
  File[] files=d.listFiles();if(files!=null)for(File f:files)f.delete();d.delete();
 }
 static volatile int step;
 static String suggest(Context c){
  SharedPreferences p=prefs(c);
  String base=date(p.getLong("start",System.currentTimeMillis()),"yyyy-MM-dd_HH-mm"),name=base+".zip";
  int i=1;while(p.contains("file:"+name))name=base+"_"+(++i)+".zip";
  return name;
 }
 static String reason(Exception e){
  for(Throwable t=e;t!=null;t=t.getCause()){
   String msg=String.valueOf(t.getMessage());
   if(msg.contains("ENOSPC")||msg.contains("EDQUOT")||msg.contains("No space left"))return "O espaço disponível acabou. Libere espaço ou escolha outro armazenamento.";
   if(t instanceof SecurityException||msg.contains("EACCES")||msg.contains("EPERM"))
    return "O Android negou o acesso. Escolha outra pasta pelo seletor do aparelho.";
   if(msg.contains("EROFS"))return "Esse local permite apenas leitura. Escolha outro.";
   if(msg.equals("Sem amostras"))return "Não encontrei leituras completas nesta sessão.";
  }
  switch(step){
   case 2:return "Não consegui criar o arquivo em Downloads.";
   case 3:return "A gravação do arquivo foi interrompida.";
   case 4:return "Não consegui confirmar se o arquivo foi gravado por inteiro.";
   case 5:return "Não consegui tornar o arquivo visível em Downloads.";
   case 6:return "O arquivo foi salvo, mas o histórico não foi atualizado. Confira a pasta escolhida.";
   default:return "Não consegui preparar as leituras para exportação.";
  }
 }
}
