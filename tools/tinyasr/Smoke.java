package labs.almostnormal.koe;
import java.nio.*;
import java.nio.file.*;
import java.util.zip.*;
import java.io.*;
public class Smoke {
 static ByteBuffer weights(String file,int bytes)throws Exception{
  ByteBuffer b=ByteBuffer.allocateDirect(bytes);
  try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile("koe.apk"); InputStream in=apk.getInputStream(apk.getEntry("assets/tinyasr/"+file))){
   byte[] tmp=new byte[65536]; for(int n;(n=in.read(tmp))!=-1;)b.put(tmp,0,n);
  }
  b.flip(); return b;
 }
 public static void main(String[] args)throws Exception{
  android.os.Looper.prepareMainLooper(); System.loadLibrary("koetiny");

  ShortBuffer a=ByteBuffer.wrap(Files.readAllBytes(Paths.get("test.pcm"))).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
  ByteBuffer vad=weights("silero_vad.onnx",2204103);
  short[] start=new short[Math.min(48000,a.remaining())];
  a.duplicate().get(start);
  int lang=Modelo.detectar(weights("tinylid.bin",4443098),vad,start,start.length,false);
  System.out.println("Detected language index: "+lang);
  if(args.length>0 && lang!=Integer.parseInt(args[0]))throw new AssertionError("language");
  long h=Modelo.abrir(weights("en-es-it-pt.tzf",36923569),vad,Math.max(0,lang));
  if(h==0)throw new AssertionError();
  short[] p=new short[512];int changes=0;
  while(a.hasRemaining()){int n=Math.min(a.remaining(),512);a.get(p,0,n);byte[] r=Modelo.procesar(h,p,n);if(r!=null)changes++;}
  System.out.println(changes+" updates: "+new String(Modelo.procesar(h,p,0),"UTF-8"));Modelo.cerrar(h);
 }
}
