package br.k56.diagnostico;

import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

// Interface sem argumentos. O chamador não fornece comandos, pacotes nem caminhos.
public final class Probe extends Binder {
 static final String NAME="br.k56.diagnostico.leitura";
 public Probe(){attachInterface(null,NAME);}
 protected boolean onTransact(int n,Parcel in,Parcel out,int flags)throws RemoteException{
  if(n==16777115){System.exit(0);return true;}
  if(n!=1 && n!=2)return super.onTransact(n,in,out,flags);
  in.enforceInterface(NAME);
  String result=sample(n==2,true).toString();
  out.writeNoException();out.writeString(result.length()<110000?result:"{}");return true;
 }
 static String read(String path,int max){
  try(Reader r=new FileReader(path)){
   char[] buf=new char[max];int n=r.read(buf);return n>0?new String(buf,0,n).trim():"";
  }catch(Exception e){return "";}
 }
 static String cmd(String... args){
  java.lang.Process p=null;
  try {
   p=new ProcessBuilder(args).redirectErrorStream(true).start();
   final java.lang.Process pp=p;
   FutureTask<String> reader=new FutureTask<>(()->{
    try(InputStream s=pp.getInputStream(); ByteArrayOutputStream b=new ByteArrayOutputStream()){
     byte[] buf=new byte[4096];int n;
     while((n=s.read(buf))>0 && b.size()<1200000)b.write(buf,0,n);
     return b.toString("UTF-8");
    }
   });
   new Thread(reader).start();return reader.get(1800,TimeUnit.MILLISECONDS);
  }catch(Exception ignored){return "";}finally{if(p!=null)p.destroyForcibly();}
 }
 static void add(JSONObject j,String key,String s)throws Exception{if(!s.isEmpty())j.put(key,s);}
 static File[] list(String path){
  File[] fs=new File(path).listFiles();return fs==null?new File[0]:fs;
 }
 static JSONObject sample(boolean extended,boolean privileged){
  JSONObject j=new JSONObject();
  try{
   j.put("uid",android.os.Process.myUid());
   String cpu="/sys/devices/system/cpu/";
   for(File f:list(cpu+"cpufreq"))if(f.getName().matches("policy[0-9]+")){
    for(String s:(extended?"scaling_cur_freq scaling_min_freq scaling_max_freq scaling_governor related_cpus scaling_available_frequencies":"scaling_cur_freq").split(" "))
     add(j,f.getName()+"."+s,read(f+"/"+s,512));
   }
   for(File f:list("/sys/class/thermal"))if(f.getName().matches("thermal_zone[0-9]+")){
    String k=f.getName()+"."+read(f+"/type",70);
    add(j,k,read(f+"/temp",30));
   }
   for(File f:list("/sys/class/devfreq"))if(f.getName().toLowerCase(Locale.ROOT).matches(".*(mali|gpu).*"))
    for(String s:"cur_freq load governor min_freq max_freq available_frequencies".split(" "))add(j,"gpu."+s,read(f+"/"+s,300));
   for(String s:new String[]{"/sys/zedfan/duty_cycle","/sys/block/zram0/mm_stat","/proc/pressure/memory","/proc/pressure/cpu","/proc/pressure/io","/sys/class/power_supply/battery/current_now","/sys/class/power_supply/battery/voltage_now"})add(j,s,read(s,400));
   for(String line:read("/proc/stat",3500).split("\n"))if(line.startsWith("cpu"))add(j,line.split(" ")[0],line);
   for(String line:read("/proc/meminfo",4096).split("\n"))if(line.matches("(MemAvailable|Cached|MemFree|SwapTotal|SwapFree|Buffers|MemTotal|Dirty):.*"))j.put(line.split(":")[0],line.split(":")[1].trim());
   if(extended){
    add(j,"cpu_info",read("/proc/cpuinfo",12000).replaceAll("(?im)^.*serial.*$",""));
    for(File core:list(cpu))if(core.getName().matches("cpu[0-9]+"))
     for(File cache:list(core+"/cache"))if(cache.getName().startsWith("index"))add(j,core.getName()+"."+cache.getName(),read(cache+"/type",40)+" "+read(cache+"/size",32));
    add(j,"fan",read("/sys/zedfan/duty_cycle",30));
    if(privileged){
     j.put("vulkan",gpu());
     String gfx=cmd("/system/bin/dumpsys","-t","1","SurfaceFlinger","--displays");
     for(String l:gfx.split("\n"))if(l.trim().startsWith("GLES:"))j.put("GLES",l.trim());
    }
   }
   if(privileged)target(j);
  }catch(Exception e){try{j.put("error",e.getClass().getSimpleName());}catch(Exception ignored){}}
  return j;
 }
 static JSONObject gpu(){
  JSONObject data=new JSONObject();
  try{
   String raw=cmd("/system/bin/cmd","gpu","vkjson").trim();
   JSONArray devices=raw.startsWith("[")?new JSONArray(raw):new JSONObject(raw).optJSONArray("devices");
   if(devices==null||devices.length()==0)return data;
   JSONObject device=devices.getJSONObject(0);
   JSONObject properties=device.optJSONObject("properties");
   if(properties!=null)for(String k:"deviceName apiVersion driverVersion vendorID deviceID limits".split(" "))data.put(k,properties.opt(k));
   for(String k:new String[]{"extensions","features","memory"})data.put(k,device.opt(k));
  }catch(Exception ignored){}
  return data;
 }
 static void target(JSONObject j)throws Exception{
  String a=cmd("/system/bin/dumpsys","-t","1","activity","activities");
  Matcher m=Pattern.compile("(?im)^.*?(?:topResumedActivity|mResumedActivity|ResumedActivity:).*? u[0-9]+ ([a-zA-Z][a-zA-Z0-9_.]+)/").matcher(a);
  if(!m.find())return;
  String pkg=m.group(1);j.put("app",pkg);
  String pid=cmd("/system/bin/pidof",pkg).trim().split(" ")[0];
  if(pid.matches("[0-9]{1,8}") && read("/proc/"+pid+"/cmdline",200).split("\\x00")[0].equals(pkg)){
   for(String l:read("/proc/"+pid+"/smaps_rollup",4000).split("\n"))if(l.matches("(Pss|Rss|SwapPss):.*"))j.put("app_"+l.split(":")[0],l.split(":")[1].trim());
   String stat=read("/proc/"+pid+"/stat",1200);
   String[] v=stat.substring(stat.lastIndexOf(')')+1).trim().split(" +");
   if(v.length>12)j.put("app_cpu_ticks",Long.parseLong(v[11])+Long.parseLong(v[12]));
  }
  for(String layer:cmd("/system/bin/dumpsys","-t","1","SurfaceFlinger","--list").split("\n")){
   if(!layer.contains(pkg+"/")||!layer.contains("SurfaceView")||layer.length()>300)continue;
   String times=cmd("/system/bin/dumpsys","-t","1","SurfaceFlinger","--latency",layer);
   JSONArray frames=new JSONArray();
   for(String row:times.split("\n")){
    String[] cols=row.trim().split("\\s+");
    if(cols.length==3 && cols[1].matches("[0-9]{1,19}") && !cols[1].equals("0")&&!cols[1].equals("9223372036854775807"))frames.put(cols[1]);
   }
   if(frames.length()>1){j.put("present_ns",frames);break;}
  }
 }
}
