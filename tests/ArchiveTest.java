package br.k56.diagnostico;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
public class ArchiveTest{
 public static void main(String[] args)throws Exception{
  File p=Files.createTempDirectory("sessao").toFile();
  File dest=new File(p,"out.zip");
  for(String f:new String[]{"Resumo.txt","Sessao.csv","Leituras.jsonl","Questionario.json","privado.bin"})
   Files.write(new File(p,f).toPath(),"Teste de medição • 27/12/2026\n".getBytes("UTF-8"));
  Archive.pack(p,dest);Archive.verify(new FileInputStream(dest));
  try(ZipFile z=new ZipFile(dest)){
   if(z.size()!=4||z.getEntry("privado.bin")!=null)throw new Exception();
  }
  byte[] b=Files.readAllBytes(dest.toPath());
  try{Archive.verify(new ByteArrayInputStream(b,0,25));throw new Exception("Truncado não detectado");}catch(IOException expected){}
  byte[] big=new byte[1000000];new java.util.Random(5).nextBytes(big);
  Files.write(new File(p,"Leituras.jsonl").toPath(),big);
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  long crc=Archive.write(p,out);byte[] bytes=out.toByteArray();
  Archive.verify(new ByteArrayInputStream(bytes),crc);
  bytes[bytes.length-1]^=4;
  try{Archive.verify(new ByteArrayInputStream(bytes),crc);throw new Exception("Alteração não detectada");}catch(IOException expected){}
  try{Archive.verify(new ByteArrayInputStream(bytes,0,bytes.length-6),crc);throw new Exception("Rodapé incompleto");}catch(IOException expected){}
  try{Archive.write(p,new OutputStream(){public void write(int b)throws IOException{throw new IOException("ENOSPC");}});throw new Exception("Falha ignorada");}catch(IOException expected){}
  if(!new File(p,"Sessao.csv").isFile())throw new Exception("Perda de sessão");
  System.out.println("OK: fluxo grande, alteração, rodapé incompleto e falha de gravação");
  new File(p,"Sessao.csv").delete();Archive.pack(p,dest);
  try{Archive.verify(new FileInputStream(dest));throw new Exception("Ausência não detectada");}catch(IOException expected){}
  for(File f:p.listFiles())f.delete();p.delete();
  System.out.println("OK: roundtrip, filtro, truncado e ausência de registro");
 }
}
