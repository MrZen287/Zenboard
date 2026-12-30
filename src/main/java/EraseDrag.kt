package vn.labansung

import android.animation.*
import android.graphics.*
import android.os.Build
import android.view.*
import android.view.inputmethod.*
import kotlin.math.*

/** The editor owns the highlighted range. Never replace a different selection. */
internal class EraseDrag private constructor(
 val conn:InputConnection,private val text:String,private val origin:Int,private val suffix:String
){
 var size=0
  private set
 var invalid=false
  private set
 val selected get()=text.takeLast(size)
 /** Chỗ con trỏ sẽ đứng khi phần chọn đã bị xóa. */
 val landing get()=origin-size
 /** Đúng là vùng đang chọn để xóa, không phải thông tin cũ của bước trước. */
 fun covers(start:Int,end:Int)=size>0 && start==origin-size && end==origin
 private fun matches():Boolean{
  if(Build.VERSION.SDK_INT>=31){
   val pos=conn.getSurroundingText(32,24,0)
   if(pos!=null && pos.offset>=0){
    val start=pos.offset+pos.selectionStart
    val end=pos.offset+pos.selectionEnd
    if(start!=origin-size || end!=origin)return false
    return pos.text.toString()==text.takeLast(size+32)+suffix
   }
  }
  val left=text.dropLast(size).takeLast(32)
  if(size>0 && conn.getSelectedText(0)?.toString()!=selected)return false
  if(size==0 && !conn.getSelectedText(0).isNullOrEmpty())return false
  if(conn.getTextBeforeCursor(32,0)?.toString()!=left || conn.getTextAfterCursor(24,0)?.toString()!=suffix)return false
  return true
 }
 fun move(count:Int):Boolean{
  if(invalid)return false
  val n=InputPolicy.eraseLength(text,count)
  if(n==size)return true
  if(n==1024 || !matches() || !conn.setSelection(origin-n,origin)){invalid=true;return false}
  size=n
  invalid=!matches()
  return !invalid
 }
 fun cancel(){
  if(size>0 && matches())conn.setSelection(origin,origin)
 }
 fun commit():Boolean{
  if(invalid || size==0 || selected.isBlank() || !matches())return false
  return conn.commitText("",1)
 }
 /** Chữ hai bên con trỏ sau khi xóa, tính từ phần đã đọc nên không phải hỏi lại ứng dụng. */
 fun around():Pair<String,String>?{
  val left=text.dropLast(size)
  return if(left.length<48 && text.length>=1024)null else left.takeLast(48) to suffix
 }
 companion object{
  fun begin(conn:InputConnection,caret:Int):EraseDrag?{
   if(!conn.getSelectedText(0).isNullOrEmpty())return null
   val s=if(Build.VERSION.SDK_INT>=31)conn.getSurroundingText(1024,24,0) else null
   if(s!=null && s.selectionStart!=s.selectionEnd)return null
   val origin=if(s!=null && s.offset>=0)s.offset+s.selectionStart else
    conn.getExtractedText(ExtractedTextRequest().apply{hintMaxChars=1100},0)?.let{
     if(it.selectionStart!=it.selectionEnd)return null
     it.startOffset+it.selectionStart
    }?:caret
   val text=s?.let{it.text.subSequence(0,it.selectionStart).toString()}?:conn.getTextBeforeCursor(1024,0)?.toString()?:return null
   if(origin<text.length || text.isEmpty())return null
   val suffix=conn.getTextAfterCursor(24,0)?.toString()?:return null
   if(!conn.finishComposingText())return null
   return EraseDrag(conn,text,origin,suffix)
  }
 }
}

/** Nhịp lấy lại từ: con trỏ chạy dọc theo từ, tới đâu chữ hiện tới đó. */
object RevealCurve{
 /** Số bậc nhạt dần ngay sau con trỏ, để nét chữ hiện ra êm chứ không bị cắt thẳng. */
 const val STEPS=8
 /** Phần đã hiện, 0 là chưa có gì và 1 là cả từ. [pos] chạy từ [far] về [near]. */
 fun shown(pos:Float,near:Float,far:Float)=((far-pos)/(far-near)).coerceIn(0f,1f)
 /** Quãng chạy nốt sau khi nhấc tay: đi ngay rồi chậm dần về cuối. */
 fun glide(t:Float):Float{val r=1f-t.coerceIn(0f,1f);return 1f-r*r}
 /** Số giây để chạy nốt [left] phần còn lại, cả từ là 0,45 giây. */
 fun time(left:Float)=.15f+.3f*left.coerceIn(0f,1f)
 /** Lớp vẽ đè lên chữ đứng sau con trỏ trên cùng dòng thì không dùng được. */
 fun clear(text:String,right:String)='\n' !in text && (right.isEmpty() || right[0]=='\n')
 /** Độ rõ của lớp vẽ sau [t] giây kể từ lúc chữ thật vào ô: chờ ứng dụng vẽ xong rồi mới nhạt đi. */
 fun leave(t:Float)=(1f-(t-.025f)/.06f).coerceIn(0f,1f)
 /** Độ rõ của bậc thứ [i] tính từ con trỏ ngược vào phần chữ đã hiện. */
 fun soft(i:Int)=(i+.5f)/STEPS
}

/**
 * Hiệu ứng tan bụi không nhận chạm. Không giữ chữ, ảnh chụp hay pixel của ô nhập sau khi xong.
 * Lớp vẽ mở sẵn trong suốt từ lúc bắt đầu kéo và hạt được dựng trước theo phần đang chọn,
 * nên khi thả tay chữ tan ngay ở khung kế tiếp, không phải chờ mở cửa sổ.
 * [cursor] là con trỏ trên màn hình lúc bắt đầu kéo, tức mép phải của phần sẽ xóa.
 */
internal class EraseDust(private val host:ViewGroup,private val cursor:RectF,private var baseline:Float,private val dark:Boolean,
 private val finger:Boolean=false):View(host.context){
 private val d=resources.displayMetrics.density
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private var popup:android.widget.PopupWindow?=null
 private var opened=false
 private var word=""
 /** Mép trái thật của phần chọn do ứng dụng báo, và cỡ chữ suy ra từ đó để chữ tan trùng khít chữ đang hiện. */
 private var edge=-1f
 private var scale=.72f
 private var offsetX=0f;private var offsetY=0f
 private var ink:Bitmap?=null
 private var melt:Melt?=null
 private val source=RectF()
 private var playing=false
 private var ready=false
 private val start=Runnable{begin()}
 private val speed=animScale()
 private var pos=0f
 private var goal=0f
 private var last=0L
 /** Đang theo ngón tay: tiến hay lùi đều được, chưa tự chạy. */
 private var held=finger
 private var gather:(()->Unit)?=null
 /** Lấy lại từ: con trỏ chạy và chữ hiện theo, không dùng hạt. */
 private var reveal=false
 /** Đã trả chữ thật cho ứng dụng, chỉ còn chờ nó hiện ra rồi mới cất lớp vẽ để chữ không chớp. */
 private var settled=false
 /** Chỗ con trỏ thật sẽ đứng khi chữ đã vào ô, -1 là không biết. */
 var landing=-1
 private var from=0f
 private var ran=-1f
 private val expire=Runnable{close()}
 /** Số giây từ lúc chữ thật vào ô, âm là chưa vào. */
 private var leaving=-1f
 /** Mở lớp trong suốt. Bàn phím chỉ phủ phần dưới màn hình nên cần một cửa sổ con cho hạt bay ở ô nhập. */
 fun open():Boolean{
  val loc=IntArray(2);host.getLocationOnScreen(loc)
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  if(cursor.top<loc[1]){
   val y=maxOf(0,(cursor.top-110*d).toInt())
   val h=(cursor.bottom-y+12*d).toInt().coerceAtLeast(1)
   val child=android.widget.PopupWindow(this,host.width.coerceAtLeast(1),h,false).apply{
    isTouchable=false;isClippingEnabled=false;setIsLaidOutInScreen(true)
    isAttachedInDecor=false;animationStyle=0
   }
   if(runCatching{child.showAtLocation(host,Gravity.TOP or Gravity.LEFT,loc[0],y)}.isFailure)return false
   popup=child
   offsetX=-loc[0].toFloat();offsetY=-y.toFloat()
  }else{
   offsetX=-loc[0].toFloat();offsetY=-loc[1].toFloat()
   layout(0,0,host.width,host.height)
   host.overlay.add(this)
  }
  cursor.offset(offsetX,offsetY);baseline+=offsetY
  opened=true
  return true
 }
 /** Dựng hạt cho phần đang chọn. Chỉ vẽ lại phần chữ đã xác nhận xóa, không đọc pixel của ô nhập. */
 fun arm(text:String,left:Float=-1f){
  if(ready || text==word && (left<0f || left+offsetX==edge))return
  word=text;edge=if(left<0f)-1f else left+offsetX;ink?.eraseColor(Color.TRANSPARENT);ink=null;melt=null
  val line=text.substringAfterLast('\n')
  if(line.isBlank())return
  val h=cursor.height().toInt().coerceIn(1,512)
  paint.textSize=h.toFloat()
  val full=paint.measureText(line)
  if(edge>=0f && '\n' !in text && full>0f){
   // Phần chọn vắt qua hai dòng thì tỷ lệ này vô lý, khi đó giữ cỡ chữ đã biết.
   val f=(cursor.left-edge)/full
   if(f in .4f..1.1f)scale=f
  }
  paint.textSize=h*scale
  source.set(maxOf(0f,cursor.left-paint.measureText(line)),cursor.top,cursor.left,cursor.bottom)
  val w=source.width().toInt().coerceIn(1,4096)
  paint.color=if(dark)Color.WHITE else 0xff243447.toInt();paint.alpha=255
  val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  Canvas(b).drawText(line,w-paint.measureText(line),baseline-cursor.top,paint)
  ink=b;if(!reveal)melt=Melt(b,0f,d,duration=1.9f,accent=if(dark)0xff8fb8ff.toInt() else 0xff4f86f7.toInt(),sand=true,front=if(finger).32f else 0f)
 }
 /**
  * Chờ ứng dụng xóa chữ thật rồi mới cho chữ tan hiện ra. Hiện sớm hơn thì hai lớp chữ chồng nhau và trông đậm lên.
  * Ứng dụng không báo lại thì tự bắt đầu sau một nhịp ngắn.
  */
 fun play(text:String){
  arm(text)
  if(!opened || melt==null){close();return}
  ready=true
  host.postDelayed(start,120)
 }
 /** Đang chờ hoặc đang tan, tức chữ thật đã bị xóa. */
 val live get()=ready && opened
 fun begin(){
  host.removeCallbacks(start)
  val m=melt
  if(!opened || !ready || playing || m==null && !reveal)return
  playing=true
  // Chữ thật vừa mất thì bụi đã bắt đầu rã, không để hiện lại nguyên chữ.
  if(pos==0f)pos=START
  last=0L;invalidate()
 }
 /** Ngón tay đã kéo tới đâu, từ 0 tới 1. */
 fun scrub(way:Float){goal=START+(HALF-START)*way.coerceIn(0f,1f);invalidate()}
 /** Mở sẵn với con trỏ ở đầu từ, kéo tới đâu chữ hiện tới đó. */
 fun reverse(text:String,left:Float):Boolean{
  reveal=true
  arm(text,left)
  if(!opened || ink==null){close();return false}
  ready=true;pos=HALF;goal=HALF;begin();return true
 }
 /** Nhấc tay: tan nốt. */
 fun release(){held=false;ran=-1f;invalidate()}
 /** Hiện nốt cả từ rồi gọi [done]. */
 fun collect(done:()->Unit){
  held=false;gather=done;ran=-1f
  begin();invalidate()
 }
 /** Có chữ mới gõ vào: phần còn nguyên nét phải bong ra ngay để không che chữ đó. */
 fun hurry(){if(gather!=null || settled || reveal)close() else if(ready){held=false;begin();melt?.letGo()}}
 /** Gọi ngay trước khi đưa chữ thật vào ô: hiện đủ cả từ và giữ nguyên tới khi chữ thật hiện ra. */
 fun full(){
  if(!opened || !reveal)return
  settled=true;gather=null;pos=START;invalidate()
  host.removeCallbacks(expire);host.postDelayed(expire,220)
 }
 /**
  * Ứng dụng báo con trỏ thật đã ở [at], tức chữ thật đã vào ô nhưng còn một hai khung nữa mới vẽ ra.
  * Lớp vẽ mờ đi trong lúc đó, nên không có khung nào trống chữ hay đậm lên đột ngột.
  */
 fun landed(at:Int){if(settled && leaving<0f && (landing<0 || at==landing)){leaving=0f;last=0L;invalidate()}}
 private fun close(){
  host.removeCallbacks(start);host.removeCallbacks(expire)
  if(!opened)return
  opened=false
  popup?.dismiss()?:host.overlay.remove(this)
  popup=null;melt=null;word="";ink?.eraseColor(Color.TRANSPARENT);ink=null
 }
 fun cancel()=close()
 override fun onDraw(c:Canvas){
  if(!playing || settled && !reveal)return
  if(reveal){drawReveal(c);return}
  val m=melt?:return
  // Đồng hồ chạy theo khung thật sự hiện ra, khung chậm không làm mất đoạn đầu.
  val now=frameTime()
  val dt=if(last==0L)0f else frameStep(last,now)
  last=now
  val done=gather
  when{
   done!=null->{pos-=dt*2.4f/speed;if(pos<=START){gather=null;post{done();close()}}}
   held->pos+=(goal-pos)*(1f-kotlin.math.exp(-dt*30f))
   else->pos+=dt/(m.duration*speed)
  }
  if(pos>=1f){post{close()};return}
  val t=pos.coerceIn(0f,1f)
  c.save();c.translate(source.left,source.top)
  m.draw(c,t*m.duration)
  c.restore()
  if(!held || kotlin.math.abs(goal-pos)>.0005f)postInvalidateOnAnimation() else last=0L
 }
 private fun drawReveal(c:Canvas){
  val b=ink?:return
  val now=frameTime()
  val dt=if(last==0L)0f else frameStep(last,now)
  last=now
  val done=gather
  when{
   settled->{
    pos=START
    if(leaving>=0f){leaving+=dt;if(RevealCurve.leave(leaving)<=0f){post{close()};return}}
   }
   !held->{
    // Nhấc tay: chạy nốt tới cuối từ, hoặc lùi về chỗ cũ rồi cất.
    val to=if(done!=null)START else HALF
    if(ran<0f){ran=0f;from=pos}else ran+=dt/speed
    val t=ran/RevealCurve.time(kotlin.math.abs(to-from)/(HALF-START))
    pos=from+(to-from)*RevealCurve.glide(t)
    if(t>=1f){
     if(done==null){post{close()};return}
     settled=true;gather=null;post{done()}
    }
   }
   else->pos=goal // Khi còn giữ tay, hiển thị đúng vị trí vừa kéo, kể cả lúc kéo ngược.
  }
  val w=b.width.toFloat();val h=b.height.toFloat()
  val x=w*RevealCurve.shown(pos,START,HALF)
  // Sát con trỏ thì nhạt dần, gần hết từ thì phần nhạt thu lại để cả từ rõ hẳn.
  val fog=minOf(10*d,x,w-x)
  c.save();c.translate(source.right-w,source.top)
  paint.shader=null;paint.color=Color.BLACK
  fun part(from:Float,to:Float,alpha:Float){
   if(to<=from)return
   c.save();c.clipRect(from,0f,to,h);paint.alpha=(255*alpha).toInt();c.drawBitmap(b,0f,0f,paint);c.restore()
  }
  part(0f,x-fog,if(settled && leaving>=0f)RevealCurve.leave(leaving) else 1f)
  if(fog>0f)for(i in 0 until RevealCurve.STEPS)part(x-fog*(i+1)/RevealCurve.STEPS,x-fog*i/RevealCurve.STEPS,RevealCurve.soft(i))
  if(!settled){
   paint.color=if(dark)0xff8fb8ff.toInt() else 0xff4f86f7.toInt()
   c.drawRoundRect(x-d,0f,x+d,h,d,d,paint)
  }
  c.restore()
  if(settled){if(leaving>=0f)postInvalidateOnAnimation();return}
  if(!held || kotlin.math.abs(goal-pos)>.0005f)postInvalidateOnAnimation() else last=0L
 }
 companion object{
  private const val START=.045f
  private const val HALF=.6f
 }
}
