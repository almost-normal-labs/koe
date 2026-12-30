// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.media.*;
import com.k2fsa.sherpa.onnx.*;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.*;

// Dictado largo y local. Transcribe en cada pausa el bloque completo en curso, de modo que la puntuación se
// corrige sola conforme hay más contexto. Un bloque se cierra en la primera pausa después de 20 segundos.
public final class Voz {
 interface Oyente{
  void nivel(float n);
  void texto(String bloque,boolean cerrado);
  void fin(String error);
 }
 private static final int HZ=16000,VENTANA=512,BLOQUE=HZ*20,TOPE=HZ*28,SIN_VOZ=HZ*30;
 private static final ExecutorService motor=Executors.newSingleThreadExecutor();
 private static OfflineRecognizer reconocedor; // solo se toca desde «motor»
 private static final Runnable soltar=()->motor.execute(()->{
  if(reconocedor!=null){reconocedor.release();reconocedor=null;}
 });
 private final Context c;private final Oyente o;
 private volatile boolean terminar,cancelado;
 private volatile Future<?> parcial;

 private Voz(Context c,Oyente o){this.c=c;this.o=o;}
 static Voz iniciar(Context c,Oyente o){
  Modelo.main.removeCallbacks(soltar);
  Voz v=new Voz(c.getApplicationContext(),o);
  if(!Modelo.parakeet(c)){
   new Thread(v::dictarTiny,"TinyASR").start();
   return v;
  }
  motor.submit(v::cargar);
  new Thread(v::grabar,"dictado").start();
  return v;
 }
 void terminar(){terminar=true;}
 void cancelar(){cancelado=true;terminar=true;}

 private void dictarTiny(){
  AudioManager am=c.getSystemService(AudioManager.class);
  AudioFocusRequest foco=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).build();
  String error=null;
  long sesion=0;
  try{
   am.requestAudioFocus(foco);
   try(Fuente mic=abrir()){
    System.loadLibrary("koetiny");
    int idioma=Modelo.idioma(c);
    java.nio.ByteBuffer vad=pesos("silero_vad.onnx",2204103);
    if(idioma>=0)sesion=iniciarTiny(idioma,vad);
    // Conservar el inicio para transcribirlo también después de identificar el idioma.
    short[] inicio=new short[HZ*3];
    int usados=0,voz=0;
    short[] pcm=new short[VENTANA];
    int silencio=0;
    while(!terminar){
     int n=mic.leer(pcm);
     if(n<=0)break;
     float suma=0;
     for(int i=0;i<n;i++){float v=pcm[i]/32768f;suma+=v*v;}
     float nivel=Math.min(1,(float)Math.sqrt(suma/n)*9);
     Modelo.main.post(()->{if(!terminar)o.nivel(nivel);});
     if(sesion==0){
      System.arraycopy(pcm,0,inicio,usados,n);
      usados+=n;
      if(nivel>.09f)voz+=n;
      if(voz==0 && usados>HZ/2){
       System.arraycopy(inicio,usados-HZ/4,inicio,0,HZ/4);
       usados=HZ/4;
      }
      silencio=nivel>.09f?0:silencio+n;
      if(silencio>=SIN_VOZ)break;
      if(voz<HZ*2 && usados+VENTANA<=inicio.length)continue;
      sesion=detectarTiny(vad,inicio,usados);
      continue;
     }
     byte[] texto=Modelo.procesar(sesion,pcm,n);
     if(texto!=null)mostrar(texto,false);
     silencio=texto!=null||nivel>.09f?0:silencio+n;
     if(silencio>=SIN_VOZ)break;
    }
    if(!cancelado && sesion==0 && usados>0)sesion=detectarTiny(vad,inicio,usados);
    if(!cancelado && sesion!=0)mostrar(Modelo.procesar(sesion,pcm,0),true);
   }
  }catch(Exception|LinkageError e){
   android.util.Log.e("koe","TinyASR",e);
   error="No se pudo iniciar el dictado";
  }finally{
   if(sesion!=0)Modelo.cerrar(sesion);
   am.abandonAudioFocusRequest(foco);
  }
  String mensaje=error;
  Modelo.main.post(()->{if(!cancelado)o.fin(mensaje);});
 }
 private long iniciarTiny(int idioma,java.nio.ByteBuffer vad)throws IOException{
  java.nio.ByteBuffer modelo;
  if(idioma>=4){
   try(InputStream in=new java.util.zip.GZIPInputStream(new FileInputStream(Modelo.extra(c)))){
    modelo=leerPesos(in,37013290);
   }
  }else modelo=pesos("en-es-it-pt.tzf",36923569);
  long sesion=Modelo.abrir(modelo,vad,idioma);
  if(sesion==0)throw new IOException("TinyASR");
  return sesion;
 }
 private long detectarTiny(java.nio.ByteBuffer vad,short[] inicio,int usados)throws IOException{
  int idioma=Modelo.detectar(pesos("tinylid.bin",4443098),vad,inicio,usados,Modelo.ampliado(c));
  long sesion=iniciarTiny(Math.max(0,idioma),vad);
  try{
   short[] bloque=new short[VENTANA];
   byte[] ultimo=null;
   for(int i=0;i<usados;i+=VENTANA){
    int n=Math.min(VENTANA,usados-i);
    System.arraycopy(inicio,i,bloque,0,n);
    byte[] texto=Modelo.procesar(sesion,bloque,n);
    if(texto!=null)ultimo=texto;
   }
   if(ultimo!=null)mostrar(ultimo,false);
   return sesion;
  }catch(Throwable e){Modelo.cerrar(sesion);throw e;}
 }
 private void mostrar(byte[] texto,boolean fin){
  String s=new String(texto,java.nio.charset.StandardCharsets.UTF_8).strip();
  Modelo.main.post(()->{if(!cancelado)o.texto(s,fin);});
 }
 // Android descomprime los assets .gz al empaquetar y elimina el sufijo.
 private java.nio.ByteBuffer pesos(String nombre,int bytes)throws IOException{
  try(InputStream in=c.getAssets().open("tinyasr/"+nombre)){return leerPesos(in,bytes);}
 }
 private java.nio.ByteBuffer leerPesos(InputStream in,int bytes)throws IOException{
  java.nio.ByteBuffer b=java.nio.ByteBuffer.allocateDirect(bytes);
   byte[] tmp=new byte[65536];
   for(int n;(n=in.read(tmp))!=-1;)b.put(tmp,0,n);
  if(b.hasRemaining())throw new EOFException();
  b.flip();
  return b;
 }
 private void cargar(){
  if(reconocedor!=null)return;
  File d=Modelo.carpeta(c);
  OfflineTransducerModelConfig t=new OfflineTransducerModelConfig();
  t.setEncoder(new File(d,"encoder.int8.onnx").getPath());
  t.setDecoder(new File(d,"decoder.int8.onnx").getPath());
  t.setJoiner(new File(d,"joiner.int8.onnx").getPath());
  OfflineModelConfig m=new OfflineModelConfig();
  m.setTransducer(t);m.setTokens(new File(d,"tokens.txt").getPath());m.setModelType("nemo_transducer");
  m.setNumThreads(4);m.setProvider("cpu");m.setDebug(false);
  OfflineRecognizerConfig r=new OfflineRecognizerConfig();
  r.setModelConfig(m);r.setDecodingMethod("greedy_search");
  reconocedor=new OfflineRecognizer(null,r);
 }
 private String transcribir(float[] audio){
  cargar();
  OfflineStream s=reconocedor.createStream();
  try{
   s.acceptWaveform(audio,HZ);reconocedor.decode(s);
   String x=reconocedor.getResult(s).getText();
   return x==null?"":x.strip();
  }finally{s.release();}
 }
 // Las parciales se saltan si el motor sigue ocupado; las que cierran bloque siempre se hacen.
 private void pedir(float[] audio,boolean cerrado){
  Future<?> antes=parcial;
  if(!cerrado&&antes!=null&&!antes.isDone())return;
  parcial=motor.submit(()->{
   if(cancelado)return;
   String x=transcribir(audio);
   Modelo.main.post(()->{if(!cancelado)o.texto(x,cerrado);});
  });
 }

 private void grabar(){
  String error=null;
  Vad vad=null;Fuente mic=null;
  AudioManager am=c.getSystemService(AudioManager.class);
  // Pausar la música mientras se dicta.
  AudioFocusRequest foco=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).build();
  try{
   SileroVadModelConfig sv=new SileroVadModelConfig();
   sv.setModel("silero_vad.onnx");sv.setThreshold(.5f);sv.setMinSilenceDuration(.45f);sv.setMinSpeechDuration(.12f);
   sv.setMaxSpeechDuration(60);sv.setWindowSize(VENTANA);
   VadModelConfig vc=new VadModelConfig();
   vc.setSileroVadModelConfig(sv);vc.setSampleRate(HZ);vc.setNumThreads(1);vc.setProvider("cpu");vc.setDebug(false);
   am.requestAudioFocus(foco);
   mic=abrir();
   vad=new Vad(c.getAssets(),vc);
   short[] pcm=new short[VENTANA];
   float[] bloque=new float[TOPE+VENTANA];
   int n=0,silencio=0;boolean voz=false,antes=false,algo=false;
   while(!terminar){
    int leidos=mic.leer(pcm);
    if(leidos<=0)break;
    float[] f=new float[VENTANA];float suma=0;
    for(int i=0;i<leidos;i++){f[i]=pcm[i]/32768f;suma+=f[i]*f[i];}
    float nivel=Math.min(1,(float)Math.sqrt(suma/leidos)*9);
    Modelo.main.post(()->{if(!terminar)o.nivel(nivel);});
    vad.acceptWaveform(f);
    while(!vad.empty())vad.pop();
    boolean hablando=vad.isSpeechDetected();
    System.arraycopy(f,0,bloque,n,leidos);n+=leidos;
    if(hablando){voz=algo=true;silencio=0;}
    else{
     silencio+=leidos;
     if(silencio>SIN_VOZ)break;
     // Antes de hablar solo se guarda medio segundo, para no perder la primera sílaba.
     if(!voz&&n>HZ){System.arraycopy(bloque,n-HZ/2,bloque,0,HZ/2);n=HZ/2;}
    }
    boolean pausa=antes&&!hablando;antes=hablando;
    if(voz&&(n>=TOPE||(n>=BLOQUE&&!hablando))){pedir(Arrays.copyOf(bloque,n),true);n=0;voz=false;}
    else if(pausa)pedir(Arrays.copyOf(bloque,n),false);
   }
   // Un toque muy corto en «terminar» puede llegar antes de que el detector confirme la voz.
   if(!cancelado&&n>HZ/4&&(voz||!algo))pedir(Arrays.copyOf(bloque,n),true);
  }catch(Throwable e){
   android.util.Log.e("koe","dictado",e);error="No pude usar el micrófono";
  }finally{
   if(mic!=null)mic.close();
   if(vad!=null)vad.release();
   am.abandonAudioFocusRequest(foco);
  }
  String x=error;
  // Después de la última transcripción. El modelo se queda un rato en memoria para el siguiente dictado.
  motor.execute(()->Modelo.main.post(()->{
   Modelo.main.removeCallbacks(soltar);Modelo.main.postDelayed(soltar,120000);
   if(!cancelado)o.fin(x);
  }));
 }

 private interface Fuente extends Closeable{int leer(short[] b)throws IOException;void close();}
 private Fuente abrir()throws IOException{
  // Solo en compilaciones de prueba: dictar un WAV de 16 kHz en lugar del micrófono.
  File wav=new File(c.getFilesDir(),"prueba.wav");
  if((c.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0&&wav.isFile()){
   DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(wav)));
   in.skipBytes(44);
   return new Fuente(){
    public int leer(short[] b)throws IOException{
     try{Thread.sleep(32);}catch(InterruptedException e){return -1;}
     Arrays.fill(b,(short)0);
     for(int i=0;i<b.length&&in.available()>1;i++)b[i]=Short.reverseBytes(in.readShort());
     return b.length;
    }
    public void close(){try{in.close();}catch(IOException ignored){}}
   };
  }
  int min=AudioRecord.getMinBufferSize(HZ,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
  AudioRecord r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,HZ,AudioFormat.CHANNEL_IN_MONO,
    AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,HZ*8)); // margen para detectar el idioma y procesar el inicio
  if(r.getState()!=AudioRecord.STATE_INITIALIZED){r.release();throw new IOException("micrófono");}
  r.startRecording();
  return new Fuente(){
   public int leer(short[] b){return r.read(b,0,b.length);}
   public void close(){try{r.stop();}catch(RuntimeException ignored){}r.release();}
  };
 }
}
