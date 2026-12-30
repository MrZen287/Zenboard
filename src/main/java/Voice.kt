package vn.labansung

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.speech.*
import android.view.*
import android.widget.*

/** Đổi các dấu câu đọc thành lời sang ký hiệu. Chỉ nhận khi nói rõ "dấu ...", vì "chấm" và "phẩy" cũng là từ thường. */
object Spoken{
 private val marks=listOf("dấu chấm hỏi" to "?","dấu hỏi chấm" to "?","dấu chấm than" to "!","dấu chấm phẩy" to ";","dấu ba chấm" to "…","dấu hai chấm" to ":","dấu chấm" to ".","dấu phẩy" to ",")
  .map{Regex("\\s*(?<!\\p{L})"+it.first+"(?!\\p{L})",RegexOption.IGNORE_CASE) to it.second}
 private val line=Regex("\\s*(?<!\\p{L})(?:xuống dòng|xuống hàng)(?!\\p{L})\\s*",RegexOption.IGNORE_CASE)
 private val after=Regex("([.?!…]\\s+|\\n)(\\p{Ll})")
 fun clean(said:String,capital:Boolean):String{
  var s=said.trim()
  for((r,m) in marks)s=s.replace(r,Regex.escapeReplacement(m))
  s=s.replace(line,"\n").replace(after){it.groupValues[1]+it.groupValues[2].uppercase()}
  return if(capital)s.replaceFirstChar{it.uppercase()} else s
 }
}

/** Màn hình trong suốt chỉ để xin quyền micro, vì bàn phím không tự hỏi quyền được. */
class AskMic:Activity(){
 override fun onCreate(b:Bundle?){super.onCreate(b);if(b==null)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),1)}
 override fun onRequestPermissionsResult(code:Int,names:Array<out String>,got:IntArray){
  val ok=got.firstOrNull()==PackageManager.PERMISSION_GRANTED
  Toast.makeText(this,if(ok)"Xong, chạm micro lần nữa để nói" else "Chưa có quyền micro nên chưa nói được",Toast.LENGTH_SHORT).show()
  finish()
 }
}

/**
 * Trang nói để gõ, thay chỗ các phím. Dùng bộ nghe trong Zenboard ([Giong]) hoặc bộ nhận giọng nói có sẵn trên máy.
 * [part] nhận chữ tạm trong lúc nói, [done] nhận chữ cuối của mỗi câu.
 */
class VoicePanel(ctx:Context,private val dark:Boolean,private val motion:Boolean,private val part:(String)->Unit,private val done:(String)->Unit,
 private val midway:()->Boolean,private val space:()->Unit,private val erase:()->Unit,private val close:()->Unit):LinearLayout(ctx),RecognitionListener{
 companion object{
  fun allowed(c:Context)=c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
  fun available(c:Context)=SpeechRecognizer.isRecognitionAvailable(c)
 }
 private val ink=if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 private var ear:SpeechRecognizer?=null
 private var turn:Giong.Turn?=null
 private var opening=false
 private val store=context.getSharedPreferences("prefs",0)
 private val inner=Giong.has(context)
 private val outer=available(context)
 private var own=inner && (store.getBoolean("voiceLocal",true) || !outer)
 private var live=false
 private var quiet=0
 private val note=TextView(ctx).apply{gravity=Gravity.CENTER;textSize=15f;setTextColor(ink);alpha=.8f}
 private val orb=Orb()
 private inner class Orb:View(context){
  private val u=resources.displayMetrics.density
  private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
  private val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=2.4f*u;strokeCap=Paint.Cap.ROUND;color=Color.WHITE}
  var goal=0f
  private var level=0f
  init{contentDescription="Bắt đầu hoặc dừng nói"}
  override fun onDraw(c:Canvas){
   level+=(goal-level)*.22f
   val x=width/2f;val y=height/2f;val r=31*u
   val beat=if(live && motion).5f+.5f*kotlin.math.sin(android.os.SystemClock.uptimeMillis()/420f) else 0f
   if(live)for(i in 2 downTo 1){
    paint.shader=null;paint.color=0xff4b7dff.toInt();paint.alpha=if(i==2)34 else 62
    c.drawCircle(x,y,minOf(r+(4+4*beat)*u*i+16*u*i*level,height/2f),paint)
   }
   paint.alpha=255
   paint.shader=if(live)LinearGradient(x-r,y-r,x+r,y+r,0xff2f86ff.toInt(),0xff7a5cff.toInt(),Shader.TileMode.CLAMP) else LinearGradient(x,y-r,x,y+r,0xff8a90a0.toInt(),0xff737988.toInt(),Shader.TileMode.CLAMP)
   c.drawCircle(x,y,r,paint)
   paint.shader=null;paint.color=Color.WHITE
   c.drawRoundRect(x-5*u,y-14*u,x+5*u,y+3*u,5*u,5*u,paint)
   c.drawArc(x-10*u,y-11*u,x+10*u,y+8*u,15f,150f,false,line)
   c.drawLine(x,y+8*u,x,y+13*u,line);c.drawLine(x-5*u,y+13*u,x+5*u,y+13*u,line)
   if(live && motion)postInvalidateOnAnimation()
  }
 }
 private val which=TextView(ctx).apply{
  gravity=Gravity.CENTER;textSize=13f;setTextColor(ink);setPadding(ctx.dp(14),0,ctx.dp(14),0)
  background=round(if(dark)0x24ffffff else 0x14000000,ctx.dp(14))
  if(outer)setOnClickListener{
   halt();own=!own;store.edit().putBoolean("voiceLocal",own).apply();name();listen()
  }
 }
 private fun name(){which.text=(if(own)"Zenboard nghe, không cần mạng" else "Điện thoại nghe")+(if(outer)"  ⇄" else "")}
 init{
  orientation=VERTICAL;gravity=Gravity.CENTER
  if(inner){name();addView(which,LayoutParams(-2,ctx.dp(30)).apply{topMargin=ctx.dp(8)})}
  addView(note,LayoutParams(-1,0,1f))
  addView(orb,LayoutParams(-1,0,2.6f))
  orb.setOnClickListener{if(live)stop() else listen()}
  addView(TextView(ctx).apply{gravity=Gravity.CENTER;textSize=12.5f;setTextColor(ink);alpha=.55f;text="Nói \"dấu phẩy\", \"dấu chấm\", \"xuống dòng\" để thêm dấu câu"},LayoutParams(-1,-2))
  val row=LinearLayout(ctx)
  fun button(s:String,name:String,w:Float,f:()->Unit)=row.addView(TextView(ctx).apply{
   text=s;contentDescription=name;gravity=Gravity.CENTER;textSize=16f;setTextColor(ink);background=round(if(dark)0x24ffffff else 0x14000000,ctx.dp(14));setOnClickListener{f()}
  },LayoutParams(0,ctx.dp(42),w).apply{setMargins(ctx.dp(5),ctx.dp(8),ctx.dp(5),ctx.dp(4))})
  button("ABC","Về bàn phím",1.2f){close()}
  button("Dấu cách","Dấu cách",2.6f){space()}
  button("⌫","Xóa",1.2f){erase()}
  addView(row,LayoutParams(-1,-2))
  say("Chạm micro để nói")
 }
 private fun say(s:String){note.text=s}
 /** Tâm micro trên màn hình, nơi dòng sáng bắt đầu. */
 fun source():PointF{val at=IntArray(2);orb.getLocationOnScreen(at);return PointF(at[0]+orb.width/2f,at[1]+orb.height/2f)}
 override fun onAttachedToWindow(){super.onAttachedToWindow();listen()}
 override fun onDetachedFromWindow(){halt();super.onDetachedFromWindow()}
 /** Dừng hẳn, bỏ phần chưa chép. Chữ tạm đang hiện thì giữ lại. */
 private fun halt(){live=false;orb.goal=0f;turn?.kill();turn=null;ear?.destroy();ear=null;done("")}
 private fun hearOwn(){
  live=true;opening=midway();say("Đang mở micro…");orb.invalidate()
  fun fit(s:String)=Heard.tidy(s).let{if(opening)Heard.midway(it) else it}
  turn=Giong.Turn(context.applicationContext,{if(live)say("Đang nghe, bạn nói đi")},{part(fit(it))},
   {val s=fit(it);if(s.isNotEmpty()){done(s);opening=false}},{orb.goal=it;if(!motion)orb.invalidate()}){why->
   turn=null;done("")
   if(live || why!=null)say(why?:"Không nghe thấy gì nữa. Chạm micro để nói tiếp") else say("Đã dừng. Chạm micro để nói tiếp")
   live=false;orb.goal=0f;orb.invalidate()
  }.also{it.begin()}
 }
 private fun listen(){
  if(own){if(turn==null)hearOwn();return}
  val e=ear?:runCatching{SpeechRecognizer.createSpeechRecognizer(context)}.getOrNull()?.also{it.setRecognitionListener(this);ear=it}
  if(e==null){say("Máy không có bộ nhận giọng nói");return}
  live=true;say("Đang mở micro…");orb.invalidate()
  runCatching{e.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"vi-VN").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
   .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,context.packageName))}.onFailure{live=false;say("Không mở được bộ nhận giọng nói")}
 }
 private fun stop(){
  turn?.let{live=false;orb.goal=0f;orb.invalidate();it.end();say("Đang chép nốt…");return}
  live=false;orb.goal=0f;orb.invalidate();ear?.stopListening();say("Đã dừng. Chạm micro để nói tiếp")}
 private fun heard(b:Bundle?)=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
 override fun onReadyForSpeech(p:Bundle?){if(live)say("Đang nghe, bạn nói đi")}
 override fun onBeginningOfSpeech(){}
 override fun onRmsChanged(v:Float){orb.goal=((v+2)/12).coerceIn(0f,1f);if(!motion)orb.invalidate()}
 override fun onBufferReceived(b:ByteArray?){}
 override fun onEndOfSpeech(){orb.goal=0f}
 override fun onPartialResults(b:Bundle?){val s=heard(b);if(s.isNotEmpty() && isAttachedToWindow)part(s)}
 override fun onResults(b:Bundle?){
  if(!isAttachedToWindow)return
  done(heard(b));quiet=0
  // Nói câu tiếp theo mà không phải chạm lại.
  if(live)post{if(live && isAttachedToWindow)listen()}
 }
 override fun onEvent(t:Int,b:Bundle?){}
 override fun onError(code:Int){
  if(!isAttachedToWindow)return
  done("");orb.goal=0f
  if(!live)return
  val silent=code==SpeechRecognizer.ERROR_NO_MATCH || code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT
  if(silent && quiet++<1){postDelayed({if(live && isAttachedToWindow)listen()},150);return}
  live=false;quiet=0;orb.invalidate()
  say(when(code){
   SpeechRecognizer.ERROR_NO_MATCH,SpeechRecognizer.ERROR_SPEECH_TIMEOUT->"Không nghe thấy gì. Chạm micro để nói lại"
   SpeechRecognizer.ERROR_NETWORK,SpeechRecognizer.ERROR_NETWORK_TIMEOUT,SpeechRecognizer.ERROR_SERVER->"Bộ nhận giọng nói của máy cần mạng. Chạm để thử lại"
   SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS->"Chưa có quyền micro"
   12,13->"Máy chưa có gói tiếng Việt cho giọng nói"
   else->"Micro đang bận. Chạm để thử lại"
  })
 }
}
