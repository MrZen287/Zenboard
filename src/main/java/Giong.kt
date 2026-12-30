package vn.labansung

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.*
import android.os.*
import java.io.File
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Sửa chữ của bộ nghe trên máy cho hợp với việc gõ. Bộ nghe này tự đặt dấu câu và viết hoa. */
object Heard{
 private val said=Regex("[.,?!;:…]*\\s*(?<!\\p{L})(dấu (?:chấm hỏi|hỏi chấm|chấm than|chấm phẩy|ba chấm|hai chấm|chấm|phẩy)|xuống dòng|xuống hàng)(?!\\p{L})[.,?!;:…]*",RegexOption.IGNORE_CASE)
 /** Bỏ dấu ba chấm mà bộ nghe thêm khi đoán là câu còn dở, và dấu câu nó tự thêm quanh lời đọc "dấu phẩy". */
 fun tidy(s:String)=s.trim().removeSuffix("...").removeSuffix("…").trimEnd().replace(said){" "+it.groupValues[1]}.trim()
 /** Đang viết dở câu thì chữ đầu không viết hoa, trừ tên riêng nhiều chữ như Hà Nội và chữ viết tắt như TP. */
 fun midway(s:String):String{
  val w=s.split(' ',limit=3)
  if(w[0].drop(1).any{it.isUpperCase()} || w.size>1 && w[1].firstOrNull()?.isUpperCase()==true)return s
  return s.replaceFirstChar{it.lowercase()}
 }
 fun open(before:String)=before.trimEnd(' ').lastOrNull().let{it!=null && it !in ".?!…\n"}
}

/** Bộ nghe tiếng Việt chạy ngay trong bàn phím (tinyasr), không gửi âm thanh đi đâu. Mô hình chỉ nằm trong RAM khi đang dùng. */
object Giong{
 @JvmStatic private external fun load(asr:MappedByteBuffer,vad:MappedByteBuffer):Long
 @JvmStatic private external fun start(h:Long,low:Int):String
 @JvmStatic private external fun push(h:Long,pcm:FloatArray,n:Int):String
 @JvmStatic private external fun finish(h:Long):String
 @JvmStatic private external fun free(h:Long)
 const val RATE=16000
 private const val KEEP=60_000L
 private val library by lazy{runCatching{System.loadLibrary("zengiong")}.isSuccess}
 private val worker=Executors.newSingleThreadExecutor{Thread({Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY);it.run()},"giong")}
 private val main=Handler(Looper.getMainLooper())
 private var handle=0L // chỉ luồng worker được đụng vào
 private var users=0   // chỉ luồng chính
 private val drop=Runnable{worker.execute{if(handle!=0L){free(handle);handle=0L}}}
 fun has(c:Context)=library && runCatching{c.assets.openFd("vi.tzf").close()}.isSuccess
 private fun map(c:Context,name:String)=c.assets.openFd(name).use{f->FileInputStream(f.fileDescriptor).use{it.channel.map(FileChannel.MapMode.READ_ONLY,f.startOffset,f.length)}}

 /** Một lượt nói, từ lúc mở micro đến lúc dừng. Các hàm báo tin đều chạy trên luồng chính. */
 class Turn(private val c:Context,private val ready:()->Unit,private val part:(String)->Unit,private val done:(String)->Unit,private val level:(Float)->Unit,private val over:(String?)->Unit){
  private val sound=LinkedBlockingQueue<FloatArray>()
  private val none=FloatArray(0)
  @Volatile private var open=true
  @Volatile private var dead=false
  fun begin(){
   users++;main.removeCallbacks(drop)
   // Thu âm ngay trong lúc còn nạp mô hình, để không mất chữ đầu.
   Thread({
    val why=runCatching{record()}.exceptionOrNull()
    if(why!=null){android.util.Log.w("Zenboard","micro",why);open=false;main.post{if(!dead){dead=true;over("Không mở được micro. Chạm để thử lại")}}}
    sound.put(none)
   },"micro").start()
   worker.execute{
    val why=runCatching{listen()}.exceptionOrNull()
    if(why!=null)android.util.Log.w("Zenboard","giọng nói",why)
    open=false
    main.post{
     if(--users==0)main.postDelayed(drop,KEEP)
     if(!dead)over(if(why==null)null else "Bộ nghe trên máy gặp lỗi. Chạm để thử lại")
    }
   }
  }
  /** Ngừng thu, vẫn chép nốt phần đã nói. */
  fun end(){open=false}
  /** Đóng trang nói: bỏ phần chưa chép. */
  fun kill(){dead=true;open=false}
  private fun tell(f:()->Unit){main.post{if(!dead)f()}}
  private fun listen(){
   val began=SystemClock.elapsedRealtime()
   if(handle==0L)handle=load(map(c,"vi.tzf"),map(c,"silero_vad.onnx"))
   android.util.Log.d("Zenboard","Nạp bộ nghe: ${SystemClock.elapsedRealtime()-began} ms")
   start(handle,if(Runtime.getRuntime().availableProcessors()<8)1 else 0)
   var total=0L;var fresh=0L;var last="";var busy=0L
   while(!dead){
    val a=sound.poll(2,TimeUnit.SECONDS)?:continue
    var end=a===none;var x=a
    // Máy chậm hơn lời nói thì gộp các mẩu đang chờ, tối đa một giây mỗi lượt để chữ vẫn hiện dần.
    while(!end && x.size<RATE){val b=sound.poll()?:break;if(b===none)end=true else x+=b}
    val t=SystemClock.elapsedRealtimeNanos()
    if(x.isNotEmpty()){
     val got=push(handle,x,x.size);total+=x.size
     if(got.isNotEmpty() && got!=last){last=got;fresh=total;report(got)}
    }
    busy+=SystemClock.elapsedRealtimeNanos()-t
    if(end)break
    // Mở micro mà mãi không ai nói thì tự tắt.
    if(total-fresh>RATE*15L)open=false
   }
   val t=SystemClock.elapsedRealtimeNanos()
   val rest=finish(handle)
   if(!dead)report(rest)
   if(total>0)android.util.Log.d("Zenboard","Chép ${total*1000/RATE} ms tiếng hết ${busy/1000000} ms, chốt ${(SystemClock.elapsedRealtimeNanos()-t)/1000000} ms")
  }
  private fun report(s:String){
   // Câu vừa chốt và phần nói tiếp phải vào ô cùng một lượt, tách ra thì có lúc phần nói tiếp mất rồi mới hiện lại.
   val all=s.lines().filter{it.isNotEmpty() && (it[0]!='C' || it.length>1 && it.substring(1).isNotBlank())}
   if(all.isNotEmpty())tell{for(l in all)if(l[0]=='C')done(l.substring(1)) else part(l.substring(1))}
  }
  private fun hand(x:FloatArray){
   sound.put(x)
   var e=0f;for(v in x)e+=v*v
   val db=10*kotlin.math.log10(e/x.size+1e-9f)
   tell{level(((db+50)/35).coerceIn(0f,1f))}
  }
  @SuppressLint("MissingPermission") private fun record(){
   // Bản thử tự động đặt sẵn một tệp tiếng, vì máy ảo không có micro.
   val fake=File(c.filesDir,"thu.wav")
   if(c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE!=0 && fake.exists()){
    val b=fake.readBytes();tell(ready);var i=44
    while(open && i+3200<=b.size){hand(FloatArray(1600){j->((b[i+2*j].toInt() and 255) or (b[i+2*j+1].toInt() shl 8))/32768f});i+=3200;Thread.sleep(100)}
    while(open){hand(FloatArray(1600));Thread.sleep(100)}
    return
   }
   val size=maxOf(AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT),RATE)
   val mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,size*2)
   try{
    check(mic.state==AudioRecord.STATE_INITIALIZED){"micro chưa sẵn sàng"}
    mic.startRecording()
    check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING){"micro đang bận"}
    tell(ready)
    val b=ShortArray(1600)
    while(open){
     val n=mic.read(b,0,b.size)
     check(n>=0){"micro báo lỗi $n"}
     if(n>0)hand(FloatArray(n){b[it]/32768f})
    }
   }finally{runCatching{mic.stop()};mic.release()}
  }
 }
}
