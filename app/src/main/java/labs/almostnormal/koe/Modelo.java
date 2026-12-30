// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;

// Descarga única de Parakeet TDT v3. 
public final class Modelo {
 static boolean parakeet(Context c){
  return c.getSharedPreferences("voz",0).getBoolean("parakeet",false) && listo(c);
 }
 static void seleccionar(Context c,boolean usarParakeet){
  c.getSharedPreferences("voz",0).edit().putBoolean("parakeet",usarParakeet).apply();
 }
 static final Archivo EXTRA=new Archivo("fr-de.tzf.gz",32274593,"bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226");
 static File extra(Context c){return new File(c.getNoBackupFilesDir(),EXTRA.nombre);}
 static boolean ampliado(Context c){return extra(c).length()==EXTRA.bytes;}
 static int idioma(Context c){
  int i=c.getSharedPreferences("voz",0).getInt("idioma",-1);
  return i>=0 && i<(ampliado(c)?6:4)?i:-1;
 }
 static void idioma(Context c,int i){c.getSharedPreferences("voz",0).edit().putInt("idioma",i).apply();}
 static native int detectar(java.nio.ByteBuffer lid,java.nio.ByteBuffer vad,short[] pcm,int n,boolean extra);
 static native long abrir(java.nio.ByteBuffer modelo,java.nio.ByteBuffer vad,int idioma);
 static native byte[] procesar(long sesion,short[] pcm,int n);
 static native void cerrar(long sesion);

 record Archivo(String nombre,long bytes,String sha){}
 // Revisión fija: el autor reemplaza los pesos en «main» de vez en cuando.
 private static final String BASE="https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8/resolve/47ae16ffe8296c615b38407145d645adf5f9e8c0/";
 static final Archivo[] ARCHIVOS={
  new Archivo("tokens.txt",93939,"d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d"),
  new Archivo("joiner.int8.onnx",6355277,"cbd02f3696e9944970111fb439d9c3fd365a80374565f13f2b9c7007d253fc98"),
  new Archivo("decoder.int8.onnx",11845274,"0222a86147299d4dee90edf95b6d13827edb42ad8b7c9cf0b2582f030937c0b5"),
  new Archivo("encoder.int8.onnx",653312901,"269c3819b33395c9a85b68afa6378d76cb52ccb2f38cb9e657285c23e0a1ebe8")};
 static final Handler main=new Handler(Looper.getMainLooper());
 static volatile boolean bajando,idiomas;
 static volatile String error;
 private static volatile long hechos;

 static File carpeta(Context c){return new File(c.getNoBackupFilesDir(),"parakeet");}
 public static boolean listo(Context c){
  for(Archivo a:ARCHIVOS)if(new File(carpeta(c),a.nombre).length()!=a.bytes)return false;
  return true;
 }
 static long total(){long t=0;for(Archivo a:ARCHIVOS)t+=a.bytes;return t;}
 static int porcentaje(){return (int)(hechos*100/(idiomas?EXTRA.bytes:total()));}

 static synchronized void bajar(Context contexto,boolean pack){
  if(bajando||(pack?ampliado(contexto):listo(contexto)))return;
  Context c=contexto.getApplicationContext();
  idiomas=pack;error=null;hechos=0;bajando=true;
  new Thread(()->{
   try{
    if(pack){
     traer(EXTRA,extra(c),0);
     return;
    }
    File d=carpeta(c);d.mkdirs();
    if(d.getUsableSpace()<total()+200_000_000L)throw new IOException("Libera al menos 900 MB e inténtalo de nuevo.");
    long previos=0;
    for(Archivo a:ARCHIVOS){
     File f=new File(d,a.nombre);
     if(f.length()!=a.bytes)traer(a,f,previos);
     previos+=a.bytes;hechos=previos;
    }
   }catch(UnknownHostException|SocketException|SocketTimeoutException e){
    error="Se cortó la conexión. Al reintentar sigue donde se quedó.";
   }catch(Exception e){error=e.getMessage()==null?"No se pudo descargar.":e.getMessage();}
   finally{bajando=false;}
  },"modelo").start();
 }
 private static void traer(Archivo a,File destino,long previos)throws Exception{
  File parte=new File(destino.getPath()+".part");
  if(parte.length()>a.bytes)parte.delete();
  if(parte.length()<a.bytes){
   HttpURLConnection h=(HttpURLConnection)new URL((a==EXTRA?"https://raw.githubusercontent.com/dkaraush/tinyasr/c2e03f26442ab2e4b9e14c3919a85eede2f86d84/models/":BASE)+a.nombre).openConnection();
   h.setConnectTimeout(20000);h.setReadTimeout(30000);h.setRequestProperty("User-Agent","koe-android");
   long desde=parte.length();
   if(desde>0)h.setRequestProperty("Range","bytes="+desde+"-");
   try{
    int code=h.getResponseCode();
    if(code!=200&&code!=206)throw new IOException("El servidor respondió "+code+".");
    if(code==200)desde=0;
    try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(parte,desde>0)){
     byte[] b=new byte[1<<17];
     for(int n;(n=in.read(b))>0;){
      desde+=n;
      if(desde>a.bytes)throw new IOException("Tamaño inesperado.");
      out.write(b,0,n);hechos=previos+desde;
     }
    }
   }finally{h.disconnect();}
   if(parte.length()!=a.bytes)throw new SocketException("incompleto");
  }
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(parte)){byte[] b=new byte[1<<17];for(int n;(n=in.read(b))>0;)md.update(b,0,n);}
  if(!java.util.HexFormat.of().formatHex(md.digest()).equals(a.sha)){
   parte.delete();throw new IOException("El archivo llegó dañado. Inténtalo de nuevo.");
  }
  if(!parte.renameTo(destino))throw new IOException("No se pudo guardar el modelo.");
 }
}
