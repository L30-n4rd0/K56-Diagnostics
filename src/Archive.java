package br.k56.diagnostico;
import java.util.zip.*;
import java.io.*;
import java.util.*;
final class Archive {
 static final int BUFFER=32768;
 static long copy(InputStream in, OutputStream out)throws IOException{
  byte[] buf=new byte[BUFFER];long count=0;int n;
  while((n=in.read(buf))!=-1){if(out!=null)out.write(buf,0,n);count+=n;}
  return count;
 }
 static void pack(File dir,File dest)throws IOException{write(dir,new FileOutputStream(dest));}
 // Sum over the full ZIP, including its central directory.
 static long write(File dir,OutputStream out)throws IOException{
  if(out==null)throw new IOException("No output");
  CRC32 sum=new CRC32();
  try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(new CheckedOutputStream(out,sum)))){
   File[] items=dir.listFiles();
   if(items==null)throw new IOException("No source files");
   for(File f:items){
    if(!f.isFile()||!f.getName().matches("[A-Za-z0-9_.-]+\\.(jsonl?|csv|txt)"))continue;
    z.putNextEntry(new ZipEntry(f.getName()));
    try(InputStream r=new FileInputStream(f)){copy(r,z);}
    z.closeEntry();
   }
  }
  return sum.getValue();
 }
 static void verify(InputStream input)throws IOException{verify(input,-1);}
 static void verify(InputStream input,long expected)throws IOException{
  if(input==null)throw new IOException("No input");
  boolean summary=false,samples=false;
  CRC32 sum=new CRC32();
  try(CheckedInputStream raw=new CheckedInputStream(input,sum);
      ZipInputStream z=new ZipInputStream(new BufferedInputStream(raw))){
   ZipEntry e;
   while((e=z.getNextEntry())!=null){
    long bytes=copy(z,null);
    z.closeEntry();
    summary|=e.getName().equals("Resumo.txt")&&bytes>0;
    samples|=e.getName().equals("Sessao.csv")&&bytes>0;
   }
   // All bytes already buffered were counted when fetched from raw.
   copy(raw,null);
  }
  if(!summary||!samples||(expected>=0&&sum.getValue()!=expected))throw new IOException("ZIP incompleto");
 }
}
