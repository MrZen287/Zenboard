package vn.labansung

import android.graphics.*
import android.view.animation.AnimationUtils
import kotlin.math.*

/** Mốc thời gian của khung hình đang vẽ, tính bằng nano giây. Mọi hiệu ứng dùng chung mốc này nên bước đi đều ở 60, 90 và 120 Hz. */
internal fun frameTime()=AnimationUtils.currentAnimationTimeMillis()*1_000_000L
/** Số giây từ khung hình [last] tới [now]. Khung đầu tiên coi như một nhịp 120 Hz. */
internal fun frameStep(last:Long,now:Long)=if(last==0L)1/120f else ((now-last)/1e9f).coerceIn(0f,.034f)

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

/**
 * Hình của một từ, vẽ sẵn một lần khi bắt đầu vuốt. Phóng to, đổi màu, làm mờ đều chỉ là dán lại ảnh này,
 * không phải dựng nét chữ và bóng mới cho từng khung hình.
 */
internal class Sprite(word:String,val size:Float,private val u:Float){
 private val pad=9*u
 val wide:Float
 val tall=size*1.5f
 private val ink:Bitmap
 private val edge:Bitmap
 private val shade:Bitmap
 private val box=RectF()
 private val brush=Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
 init{
  val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);textSize=size*DETAIL;textAlign=Paint.Align.CENTER}
  wide=p.measureText(word)/DETAIL
  val w=ceil((wide+2*pad)*DETAIL).toInt().coerceIn(1,2400);val h=ceil((tall+2*pad)*DETAIL).toInt().coerceAtLeast(1)
  val y=h/2f-(p.ascent()+p.descent())/2
  fun layer(k:Int)=Bitmap.createBitmap(max(1,w/k),max(1,h/k),Bitmap.Config.ALPHA_8).also{b->val c=Canvas(b);c.scale(1f/k,1f/k);c.drawText(word,w/2f,y,p)}
  ink=layer(1)
  p.style=Paint.Style.STROKE;p.strokeJoin=Paint.Join.ROUND;p.strokeWidth=5*u*DETAIL
  edge=layer(1)
  // Bóng vốn mờ nên vẽ ở cỡ một phần ba.
  p.maskFilter=BlurMaskFilter(4.5f*u*DETAIL,BlurMaskFilter.Blur.NORMAL)
  shade=layer(3)
  box.set(-w/2f/DETAIL,-h/2f/DETAIL,w/2f/DETAIL,h/2f/DETAIL)
 }
 /** Vẽ quanh gốc tọa độ. [rim] và [drop] là độ rõ của viền và bóng, từ 0 tới 1. */
 fun draw(c:Canvas,color:Int,alpha:Float,dark:Boolean,rim:Float,drop:Float){
  if(alpha<=.004f)return
  if(drop>0f){
   brush.color=Color.BLACK;brush.alpha=((if(dark)170 else 80)*alpha*drop).toInt()
   c.save();c.translate(0f,3*u*drop);c.drawBitmap(shade,null,box,brush);c.restore()
  }
  if(rim>0f){brush.color=if(dark)0xff101012.toInt() else 0xfff7f8fb.toInt();brush.alpha=(255*alpha*rim).toInt();c.drawBitmap(edge,null,box,brush)}
  brush.color=color;brush.alpha=(255*alpha).toInt();c.drawBitmap(ink,null,box,brush)
 }
 private companion object{const val DETAIL=1.6f}
}
