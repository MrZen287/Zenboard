package vn.labansung

import android.graphics.*
import android.view.animation.AnimationUtils
import kotlin.math.*

/** Mốc thời gian của khung hình đang vẽ, tính bằng nano giây. Mọi hiệu ứng dùng chung mốc này nên bước đi đều ở 60, 90 và 120 Hz. */
internal fun frameTime()=AnimationUtils.currentAnimationTimeMillis()*1_000_000L
/** Số giây từ khung hình [last] tới [now]. Khung đầu tiên coi như một nhịp 120 Hz. */
internal fun frameStep(last:Long,now:Long)=if(last==0L)1/120f else ((now-last)/1e9f).coerceIn(0f,.034f)

/** Hiệu ứng ngắn cần đủ nhịp của màn 120 Hz, Android 15 trở lên hay hạ xuống 60 khi thấy phần chuyển động nhỏ. */
internal fun lively(vararg views:android.view.View?){
 if(android.os.Build.VERSION.SDK_INT>=35)for(v in views)v?.requestedFrameRate=android.view.View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
}
/** Tốc độ hiệu ứng của máy, 1 là bình thường. */
internal fun pace()=if(android.os.Build.VERSION.SDK_INT>=33)android.animation.ValueAnimator.getDurationScale().coerceIn(.25f,20f) else 1f

/** Lò xo tắt dần tới hạn: đổi đích giữa chừng vẫn liền mạch, không giật. */
internal class Spring(var x:Float){
 var v=0f
 fun jump(to:Float){x=to;v=0f}
 /** [rest] là khoảng cách coi như đã tới nơi: để nhỏ cho độ mờ, cỡ một phần ba điểm ảnh cho vị trí. */
 fun step(to:Float,speed:Float,dt:Float,rest:Float=.002f){
  val d=x-to
  val k=(v+speed*d)*dt
  val e=exp(-speed*dt)
  x=to+(d+k)*e;v=(v-speed*k)*e
  if(abs(x-to)<rest && abs(v)<rest*10)jump(to)
 }
 /** Lò xo có nảy, [damp] dưới 1 thì vọt quá đích rồi lùi lại. Tính đúng nghiệm nên không phụ thuộc tốc độ khung hình. */
 fun bounce(to:Float,speed:Float,damp:Float,dt:Float,rest:Float=.002f){
  val d=x-to
  val w=speed*sqrt(1-damp*damp)
  val e=exp(-damp*speed*dt);val c=cos(w*dt);val s=sin(w*dt)
  val b=(v+damp*speed*d)/w
  x=to+e*(d*c+b*s)
  v=e*((b*w-damp*speed*d)*c-(d*w+damp*speed*b)*s)
  if(abs(x-to)<rest && abs(v)<rest*10)jump(to)
 }
}

/**
 * Cú vuốt lên để lấy từ gợi ý. Hình vẽ, tiếng rung và việc chọn từ cùng hỏi một chỗ này, nên từ đã sáng lên
 * thì nhấc tay chắc chắn được chọn, và ngược lại. [u] là số điểm ảnh của một dp.
 */
class Flick(private val u:Float){
 var dx=0f
  private set
 var rise=0f
  private set
 /** Đang kéo từ lên. Có độ trễ hai chiều để đường vuốt hơi chéo không làm từ nhảy qua nhảy lại. */
 var held=false
  private set
 /** Nhấc tay lúc này là chọn. */
 var armed=false
  private set
 /** Đã đi được bao nhiêu phần tới ngưỡng chọn, từ 0 tới 1. */
 val progress get()=if(held)(rise/(ARM*u)).coerceIn(0f,1f) else 0f
 private var x0=0f
 private var y0=0f
 private var t0=0L
 private val ys=FloatArray(SIZE)
 private val ts=LongArray(SIZE)
 private var n=0

 fun start(x:Float,y:Float,time:Long){x0=x;y0=y;t0=time;dx=0f;rise=0f;held=false;armed=false;n=0;keep(y,time)}
 private fun keep(y:Float,time:Long){
  if(n>0 && ts[(n-1)%SIZE]==time)n--
  ys[n%SIZE]=y;ts[n%SIZE]=time;n++
 }
 /** Trả về 1 khi vừa vượt ngưỡng chọn, -1 khi vừa lùi khỏi ngưỡng, 0 nếu không đổi. */
 fun move(x:Float,y:Float,time:Long):Int{
  keep(y,time)
  dx=x-x0;rise=y0-y
  val side=abs(dx)
  held=if(held)rise>2*u && side<=rise*1.7f+10*u else rise>5*u && rise>side
  val was=armed
  armed=held && rise>(if(was)DROP else ARM)*u
  return if(armed==was)0 else if(armed)1 else -1
 }
 /** Tốc độ đi lên trong khoảng 60 ms cuối, dp mỗi ms. */
 val speed:Float get(){
  if(n<2)return 0f
  val end=(n-1)%SIZE
  var k=n-1
  while(k>0 && n-k<SIZE && ts[end]-ts[(k-1)%SIZE]<=60)k--
  // Máy gửi thưa: hai điểm cuối cách nhau quá 60 ms thì vẫn dùng chúng.
  if(k==n-1)k--
  val dt=ts[end]-ts[k%SIZE]
  return if(dt<=0)0f else (ys[k%SIZE]-ys[end])/u/dt
 }
 /** Có chọn từ không khi nhấc tay. Búng nhanh thì không cần đi hết quãng. */
 fun picks()=armed || held && rise>QUICK*u && speed>.45f
 companion object{
  const val ARM=20f;const val DROP=13f;const val QUICK=11f
  private const val SIZE=16
 }
}

/** Vẽ chữ trực tiếp để không cấp phát bitmap và làm mờ CPU lúc bắt đầu kéo. */
internal class Sprite(private val word:String,val size:Float,private val u:Float){
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{
  typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
  textSize=size;textAlign=Paint.Align.CENTER
 }
 val wide=ink.measureText(word)
 private val baseline=-(ink.ascent()+ink.descent())*.5f
 private val edge=Paint(ink).apply{style=Paint.Style.STROKE;strokeJoin=Paint.Join.ROUND;strokeWidth=2.2f*u}
 fun draw(c:Canvas,color:Int,alpha:Float,dark:Boolean,rim:Float,drop:Float){
  if(alpha<=.004f)return
  val a=alpha.coerceIn(0f,1f)
  if(rim>0f){
   edge.color=if(dark)0xff101012.toInt() else 0xfff7f8fb.toInt()
   edge.alpha=(220*a*rim).toInt()
   c.drawText(word,0f,baseline,edge)
  }
  ink.color=color;ink.alpha=(255*a).toInt()
  if(drop>.03f)ink.setShadowLayer(2*u,0f,u,Color.argb((100*a*drop).toInt(),0,0,0)) else ink.clearShadowLayer()
  c.drawText(word,0f,baseline,ink)
 }
}
