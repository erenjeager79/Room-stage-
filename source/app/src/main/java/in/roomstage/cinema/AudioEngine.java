// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.nio.*;
import java.util.concurrent.*;

/** Android decoder on producer thread, bounded pooled PCM queue, DSP/AudioTrack worker.
 * No file/URI operations or filter construction in the DSP loop. */
public final class AudioEngine {
 public interface Listener{void state(String text);void failed(String error);}
 private final Context context;private final Listener listener;
 public volatile float targetOutputDb=-120,referenceOutputDb=-120,volumeGainDb=0,targetErrorDb=0,feedbackDb=0;public volatile int targetState=MasterDynamics.SILENT;
 public volatile DialogueClarity.Settings dialogueSettings=DialogueClarity.Settings.defaults();public volatile float dialogueMix=0;
 public volatile MasterDynamics.Settings dynamicsSettings=MasterDynamics.Settings.defaults();
 /** S2 (build 3, item 3.1): the dry path used only while the owner is holding "Hold to bypass". It is
  *  created here but never touched unless BypassCompare.active is true, so the normal path is unchanged. */
 private final BypassCompare.DryPath dry=new BypassCompare.DryPath(48000);public volatile float levelerGain=1,autoPreampDb=0,detectorDb=-120;
 public volatile AmbienceSteerer.Settings ambienceSettings=AmbienceSteerer.Settings.defaults();
 public volatile BinauralEnhanced.Bank bank;public volatile boolean playing=false,running=false,loaded=false;public volatile double duration=30,position=0;public volatile float reduction=0;public volatile String format="Demo · stereo 48 kHz";
 private Thread producer,consumer;private volatile AudioTrack track;private int serial=0;private volatile Seek request=new Seek(0,0);
 private final Object playLock=new Object();private ArrayBlockingQueue<Block> empty,full;
 private static final class Seek{final int gen;final double sec;Seek(int g,double s){gen=g;sec=s;}}
 private static final class Block{final float[] data=new float[512];int gen,frames;double start;boolean end;}
 public AudioEngine(Context c,Listener l){context=c.getApplicationContext();listener=l;}
 public synchronized void open(Uri uri,BinauralEnhanced.Bank b){stop();if(producer!=null||consumer!=null){listener.failed("The previous document provider is still closing. Please retry after it responds; a second stream was not started.");return;}bank=b;request=new Seek(++serial,0);empty=new ArrayBlockingQueue<>(20);full=new ArrayBlockingQueue<>(20);for(int i=0;i<20;i++)empty.add(new Block());running=true;loaded=false;playing=false;position=0;producer=new Thread(()->decode(uri),"RoomStage decoder");consumer=new Thread(this::output,"RoomStage binaural");producer.start();consumer.start();}
 public void play(boolean on){playing=on;synchronized(playLock){playLock.notifyAll();}}
 public void seek(double sec){request=new Seek(++serial,Math.max(0,Math.min(Math.max(0,duration-.01),sec)));position=request.sec;synchronized(playLock){playLock.notifyAll();}}
 public synchronized void stop(){running=false;playing=false;synchronized(playLock){playLock.notifyAll();}if(producer!=null)producer.interrupt();if(consumer!=null)consumer.interrupt();join(producer);join(consumer);if(producer!=null&&!producer.isAlive())producer=null;if(consumer!=null&&!consumer.isAlive())consumer=null;loaded=false;}
 private void join(Thread t){if(t!=null&&t!=Thread.currentThread())try{t.join(1500);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
 private final class Collector{
  Block block;int frames;final int gen;final double origin;long written;
  Collector(int g,double o){gen=g;origin=o;}
  void push(float l,float r)throws InterruptedException{if(!running||request.gen!=gen)throw new InterruptedException("New source position");if(block==null){block=empty.take();block.gen=gen;block.end=false;block.start=origin+written/48000.0;frames=0;}block.data[2*frames]=Float.isFinite(l)?l:0;block.data[2*frames+1]=Float.isFinite(r)?r:0;frames++;written++;if(frames==256){block.frames=frames;full.put(block);block=null;}}
  void finish()throws InterruptedException{if(block!=null){block.frames=frames;for(int i=frames*2;i<512;i++)block.data[i]=0;full.put(block);block=null;}Block end=empty.take();end.gen=gen;end.frames=0;end.end=true;end.start=origin+written/48000.0;full.put(end);}
  void discard(){if(block!=null){empty.offer(block);block=null;}}
 }
 /** 64–256-tap / 1024-phase windowed-sinc conversion, prepared only on decoder thread. */
 public static final class Resampler {
  private final float[][] ring=new float[2][1024],kernel;private final int rate,taps,half;private long received=0,emitted=0;private double next=0;
  public interface Sink{void push(float l,float r)throws InterruptedException;}private final Sink sink;
  public Resampler(int rate,Sink sink){this.rate=rate;this.sink=sink;taps=64*Math.max(1,Math.min(4,(rate+47999)/48000));half=taps/2;if(rate==48000){kernel=null;return;}kernel=new float[1024][taps];double cut=Math.min(1,48000.0/rate)*.94;for(int p=0;p<1024;p++){double f=p/1024.0,sum=0;for(int k=0;k<taps;k++){double x=k-half+1-f,w=.42-.5*Math.cos(2*Math.PI*k/(taps-1))+.08*Math.cos(4*Math.PI*k/(taps-1)),h=Math.abs(x)<1e-10?cut:Math.sin(Math.PI*cut*x)/(Math.PI*x);kernel[p][k]=(float)(w*h);sum+=kernel[p][k];}for(int k=0;k<taps;k++)kernel[p][k]/=sum;}}
  public void push(float l,float r)throws InterruptedException{if(rate==48000){sink.push(l,r);received++;return;}ring[0][(int)(received%1024)]=l;ring[1][(int)(received%1024)]=r;received++;produce();}
  private void produce()throws InterruptedException{while((long)Math.floor(next)+half<received){long center=(long)Math.floor(next);int phase=Math.min(1023,(int)((next-center)*1024));float l=0,r=0;for(int k=0;k<taps;k++){long at=center+k-half+1;if(at>=0){int ix=(int)(at%1024);l+=ring[0][ix]*kernel[phase][k];r+=ring[1][ix]*kernel[phase][k];}}sink.push(l,r);emitted++;next=emitted*(rate/48000.0);}}
  public void finish()throws InterruptedException{if(rate==48000)return;long target=Math.round(received*48000.0/rate);for(int i=0;i<half+1;i++){ring[0][(int)(received%1024)]=ring[1][(int)(received%1024)]=0;received++;while(emitted<target&&(long)Math.floor(next)+half<received){long center=(long)Math.floor(next);int phase=Math.min(1023,(int)((next-center)*1024));float l=0,r=0;for(int k=0;k<taps;k++){long at=center+k-half+1;if(at>=0){int ix=(int)(at%1024);l+=ring[0][ix]*kernel[phase][k];r+=ring[1][ix]*kernel[phase][k];}}sink.push(l,r);emitted++;next=emitted*(rate/48000.0);}}}
 }
 private void demo()throws Exception{duration=30;format="Generated alternating stereo tones · 48 kHz";loaded=true;listener.state("Demo ready · press Play");while(running){Seek q=request;Collector out=new Collector(q.gen,q.sec);try{long first=(long)(q.sec*48000),last=30*48000;for(long n=first;n<last;n++){double t=n/48000.0,env=Math.min(1,(t%2)*30)*Math.min(1,(2-t%2)*30);float v=(float)(.12*env*(Math.sin(2*Math.PI*220*t)+.45*Math.sin(2*Math.PI*660*t)+.2*Math.sin(2*Math.PI*1540*t)));boolean left=((int)(t/2)%2)==0;out.push(left?v:0,left?0:v);}out.finish();waitForSeek(q.gen);}catch(InterruptedException e){out.discard();if(!running)throw e;}}}
 private void waitForSeek(int gen)throws InterruptedException{synchronized(playLock){while(running&&request.gen==gen)playLock.wait();}}
 private float sample(ByteBuffer b,int encoding){if(encoding==AudioFormat.ENCODING_PCM_FLOAT)return b.getFloat();if(encoding==21){int v=(b.get()&255)|((b.get()&255)<<8)|(b.get()<<16);return v/8388608f;}if(encoding==22)return b.getInt()/2147483648f;if(encoding==AudioFormat.ENCODING_PCM_8BIT)return ((b.get()&255)-128)/128f;return b.getShort()/32768f;}
 private void decodeRaw(MediaExtractor extractor,MediaFormat fmt)throws Exception{
  int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT),encoding=fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)?fmt.getInteger(MediaFormat.KEY_PCM_ENCODING):2;
  if(rate<8000||rate>384000||channels<1||channels>2)throw new Exception("Unsupported PCM layout/rate");
  if(encoding!=2&&encoding!=3&&encoding!=4&&encoding!=21&&encoding!=22)throw new Exception("Unsupported raw PCM encoding "+encoding);
  int bytes=encoding==4||encoding==22?4:encoding==21?3:encoding==3?1:2;
  ByteBuffer pcm=ByteBuffer.allocateDirect(1024*1024).order(ByteOrder.LITTLE_ENDIAN);
  format="PCM · "+rate+" Hz · "+channels+" ch · encoding "+encoding+" → binaural 48 kHz";loaded=true;listener.state("Ready · press Play");
  while(running){Seek q=request;extractor.seekTo((long)(q.sec*1e6),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);Collector out=new Collector(q.gen,q.sec);Resampler res=new Resampler(rate,out::push);
   try{while(running&&request.gen==q.gen){pcm.clear();int size=extractor.readSampleData(pcm,0);if(size<0)break;long stamp=extractor.getSampleTime();pcm.position(0);pcm.limit(size);int frame=0;while(pcm.remaining()>=bytes*channels){float l=sample(pcm,encoding),r=channels==2?sample(pcm,encoding):l;long at=stamp+(long)(frame++*1000000.0/rate);if(at>=q.sec*1e6)res.push(l,r);}extractor.advance();}
    if(!running)return;if(request.gen!=q.gen){out.discard();continue;}res.finish();out.finish();waitForSeek(q.gen);
   }catch(InterruptedException e){out.discard();if(!running)throw e;}
  }
 }
 private void decode(Uri uri){MediaExtractor extractor=null;MediaCodec codec=null;try{if(uri==null){demo();return;}
  extractor=new MediaExtractor();extractor.setDataSource(context,uri,null);MediaFormat fmt=null;for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){fmt=f;extractor.selectTrack(i);break;}}if(fmt==null)throw new Exception("No supported audio track found");
  int initialChannels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);if(initialChannels>2)throw new Exception("This milestone accepts mono/stereo files only. Multichannel routing is not implemented; no silent downmix is applied.");
  duration=fmt.containsKey(MediaFormat.KEY_DURATION)?fmt.getLong(MediaFormat.KEY_DURATION)/1e6:0;String mime=fmt.getString(MediaFormat.KEY_MIME);if("audio/raw".equals(mime)){decodeRaw(extractor,fmt);return;}
  try{fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_FLOAT);codec=MediaCodec.createDecoderByType(mime);codec.configure(fmt,null,null,0);codec.start();}catch(Exception first){if(codec!=null)codec.release();fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);codec=MediaCodec.createDecoderByType(mime);codec.configure(fmt,null,null,0);codec.start();}
  int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=initialChannels,encoding=AudioFormat.ENCODING_PCM_16BIT;if(rate<8000||rate>384000)throw new Exception("Unsupported sample rate "+rate);
  while(running){Seek q=request;Collector out=new Collector(q.gen,q.sec);Resampler res=new Resampler(rate,out::push);boolean endedInput=false,endedOutput=false;long skipUntil=(long)(q.sec*1e6);if(q.sec>0||q.gen!=request.gen){extractor.seekTo(skipUntil,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);codec.flush();}
   try{while(running&&request.gen==q.gen&&!endedOutput){
    if(!endedInput){int ix=codec.dequeueInputBuffer(10000);if(ix>=0){ByteBuffer in=codec.getInputBuffer(ix);int size=extractor.readSampleData(in,0);if(size<0){codec.queueInputBuffer(ix,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);endedInput=true;}else{codec.queueInputBuffer(ix,0,size,extractor.getSampleTime(),0);extractor.advance();}}}
    MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();int ix=codec.dequeueOutputBuffer(info,10000);
    if(ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=codec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);if(rate<8000||rate>384000)throw new Exception("Unsupported decoded sample rate "+rate);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):2;if(channels<1||channels>2)throw new Exception("Decoded channel layout is not mono/stereo");if(encoding!=2&&encoding!=3&&encoding!=4&&encoding!=21&&encoding!=22)throw new Exception("Unsupported PCM encoding "+encoding);res=new Resampler(rate,out::push);format=mime+" · "+rate+" Hz · "+channels+" ch · PCM "+encoding+" → binaural 48 kHz";loaded=true;listener.state("Ready · press Play");}
    else if(ix>=0){ByteBuffer pcm=codec.getOutputBuffer(ix);pcm.position(info.offset);pcm.limit(info.offset+info.size);pcm.order(ByteOrder.LITTLE_ENDIAN);int bytes=encoding==4||encoding==22?4:encoding==21?3:encoding==3?1:2,frame=0;try{while(pcm.remaining()>=bytes*channels){float l=sample(pcm,encoding),r=channels==2?sample(pcm,encoding):l;long stamp=info.presentationTimeUs+(long)(frame++*1000000.0/rate);if(stamp>=skipUntil)res.push(l,r);}}finally{codec.releaseOutputBuffer(ix,false);}endedOutput=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;}
   }
   if(!running)return;if(request.gen!=q.gen){out.discard();extractor.seekTo((long)(request.sec*1e6),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);codec.flush();continue;}
   res.finish();out.finish();waitForSeek(q.gen);
   extractor.seekTo((long)(request.sec*1e6),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);codec.flush();
   }catch(InterruptedException e){out.discard();if(!running)throw e;extractor.seekTo((long)(request.sec*1e6),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);codec.flush();}
  }
 }catch(InterruptedException ignored){}catch(Exception e){if(running){listener.failed(e.getClass().getSimpleName()+": "+e.getMessage());running=false;if(consumer!=null)consumer.interrupt();}}finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}if(extractor!=null)extractor.release();}}
 private void output(){AudioTrack local=null;try{
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
  int min=AudioTrack.getMinBufferSize(48000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_FLOAT);if(min<0)throw new Exception("48 kHz float stereo output unavailable");
  local=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(min*2,8192)).build();track=local;
  if(local.getState()!=AudioTrack.STATE_INITIALIZED)throw new Exception("AudioTrack initialization failed");
  BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(bank,dynamicsSettings,dialogueSettings,ambienceSettings);float[] out=new float[512];int generation=-1;boolean started=false;
  while(running){if(!playing){if(started){local.pause();started=false;}synchronized(playLock){while(running&&!playing)playLock.wait();}if(!running)break;}
   Block b=full.take();if(b.gen!=request.gen){empty.put(b);continue;}if(b.gen!=generation){local.pause();local.flush();dsp.reset();generation=b.gen;started=false;}
   if(b.end){int endGen=b.gen;empty.put(b);java.util.Arrays.fill(out,0);dsp.process(out,out);local.write(out,0,512,AudioTrack.WRITE_BLOCKING);Thread.sleep(180);if(endGen==request.gen){playing=false;listener.state("Finished · Play restarts");position=duration;}continue;}
   dsp.pending=bank;dsp.dynamicsSettings=dynamicsSettings;dsp.dialogueSettings=dialogueSettings;dsp.ambienceEnabled=ambienceSettings.enabled;dsp.ambienceGainDb=ambienceSettings.gainDb;dsp.process(b.data,out);
   // S2 (build 3, item 3.1). The processed block is always produced first, and only then, if the owner is
   // holding "Hold to bypass", is the output replaced by the loudness-matched dry signal. Doing it in this
   // order matters twice over: observeProcessed() sees the real processed level so the A/B is genuinely
   // level-matched, and releasing the control returns to the processed sound instantly, because that path
   // never stopped running. When nothing is being held this costs one RMS over 512 floats per block and
   // cannot change a single output sample - observeProcessed() only updates an internal number.
   dry.observeProcessed(out,512);
   if(BypassCompare.active)dry.render(b.data,out,512);dialogueMix=dsp.dialogue.currentMix;reduction=dsp.reductionDb;levelerGain=dsp.dynamics.levelerGain;autoPreampDb=dsp.dynamics.autoPreampDb;detectorDb=dsp.dynamics.detectorDb;targetOutputDb=dsp.dynamics.outputRmsDb;referenceOutputDb=dsp.dynamics.referenceRmsDb;volumeGainDb=dsp.dynamics.volumeGainDb;targetErrorDb=dsp.dynamics.targetErrorDb;feedbackDb=dsp.dynamics.feedbackTrimDb;targetState=dsp.dynamics.targetState;if(!started){local.play();started=true;}
   int offset=0,length=512;while(offset<length&&running){int n=local.write(out,offset,length-offset,AudioTrack.WRITE_BLOCKING);if(n<0)throw new Exception("AudioTrack write failed "+n);offset+=n;}
   position=Math.min(duration>0?duration:Double.MAX_VALUE,b.start+b.frames/48000.0);empty.put(b);
  }
 }catch(InterruptedException ignored){}catch(Exception e){if(running)listener.failed("Audio output: "+e.getMessage());running=false;if(producer!=null)producer.interrupt();}finally{if(local!=null){try{local.pause();local.flush();}catch(Exception ignored){}local.release();}track=null;}}
}
