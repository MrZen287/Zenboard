package vn.labansung

import android.animation.ValueAnimator
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Dùng cùng nét và tỷ lệ cho nút đóng ở mọi độ phân giải. */
internal fun drawClose(c:Canvas,p:Paint,x:Float,y:Float,r:Float,dark:Boolean,down:Float=0f,remaining:Float?=null){
 val old=p.color
 val style=p.style
 val width=p.strokeWidth
 val cap=p.strokeCap
 val a=r*(1-.09f*down)
 p.style=Paint.Style.FILL
 p.color=if(dark)0xff304043.toInt() else 0xffe0eeec.toInt()
 c.drawCircle(x,y,a,p)
 p.style=Paint.Style.STROKE
 p.strokeCap=Paint.Cap.ROUND
 if(remaining!=null){
  p.strokeWidth=.085f*r
  p.color=if(dark)0xff6edaca.toInt() else 0xff408e84.toInt()
  c.drawArc(x-a,y-a,x+a,y+a,-90f,360f*remaining.coerceIn(0f,1f),false,p)
 }
 p.color=if(dark)0xffd4fff6.toInt() else 0xff235c57.toInt()
 p.strokeWidth=.137f*r
 val s=a*.32f
 c.save();c.rotate(16f*down,x,y)
 c.drawLine(x-s,y-s,x+s,y+s,p);c.drawLine(x-s,y+s,x+s,y-s,p)
 c.restore()
 p.color=old;p.style=style;p.strokeWidth=width;p.strokeCap=cap
}

/**
 * Tan thành bụi: chia hình thành hàng nghìn hạt nhỏ, quét từ phải sang trái. Mỗi hạt bong ra trễ một chút,
 * bay lên và dạt sang trái theo gió, lắc nhẹ, nhỏ dần, ngả sang màu nhấn rồi mờ hẳn. Vài hạt sáng lấp lánh.
 * Mọi mảng tính sẵn lúc tạo, không cấp phát trong từng khung.
 */
internal class Melt(private val image:Bitmap,private val top:Float,private val u:Float,private val left:Float=0f,
 val duration:Float=1.45f,private val accent:Int=0xff73daca.toInt(),private val lift:Float=1f){
 val start=frameTime()
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val clip=RectF()
 private val src=Rect()
 private val dst=RectF()
 private val step:Int
 private val n:Int
 private val px:FloatArray;private val py:FloatArray;private val col:IntArray
 private val delay:FloatArray;private val life:FloatArray
 private val wx:FloatArray;private val wy:FloatArray;private val freq:FloatArray;private val phase:FloatArray
 private val spark:BooleanArray
 /** Phần quét chiếm bao nhiêu thời gian, tính theo tỷ lệ. */
 private val sweep=.42f
 init{
  val w=image.width;val h=image.height
  var s=maxOf(2,(.8f*u).roundToInt())
  while((w/s)*(h/s)>16000)s++
  step=s
  val cols=(w+s-1)/s;val rows=(h+s-1)/s
  val keep=ArrayList<Int>(cols*rows)
  val colors=IntArray(cols*rows)
  val pixels=IntArray(w*h);image.getPixels(pixels,0,w,0,0,w,h)
  for(r in 0 until rows)for(c in 0 until cols){
   // Lấy điểm đậm nhất trong vài điểm của ô để chữ mảnh vẫn ra hạt.
   var best=0;var a=0
   val x0=c*s;val y0=r*s
   for(dy in intArrayOf(0,s/2,s-1))for(dx in intArrayOf(0,s/2,s-1)){
    val x=min(w-1,x0+dx);val y=min(h-1,y0+dy)
    val p=pixels[y*w+x];val pa=p ushr 24
    if(pa>a){a=pa;best=p}
   }
   if(a<28)continue
   colors[r*cols+c]=best;keep.add(r*cols+c)
  }
  n=keep.size
  px=FloatArray(n);py=FloatArray(n);col=IntArray(n);delay=FloatArray(n);life=FloatArray(n)
  wx=FloatArray(n);wy=FloatArray(n);freq=FloatArray(n);phase=FloatArray(n);spark=BooleanArray(n)
  val rnd=kotlin.random.Random(w*31+h)
  for(i in 0 until n){
   val k=keep[i];val c=k%cols;val r=k/cols
   px[i]=(c*s).toFloat();py[i]=(r*s).toFloat();col[i]=colors[k]
   delay[i]=(1f-(c+.5f)/cols)*sweep+rnd.nextFloat()*.1f+(r.toFloat()/rows)*.04f
   life[i]=.42f+rnd.nextFloat()*.4f
   wx[i]=(14f+rnd.nextFloat()*58f)*u
   wy[i]=(12f+rnd.nextFloat()*64f)*u*lift
   freq[i]=4f+rnd.nextFloat()*7f
   phase[i]=rnd.nextFloat()*6.283f
   spark[i]=rnd.nextFloat()<.07f
  }
 }
 /** Vẽ khung ở giây thứ [seconds]. Trả về false khi đã tan hết. */
 fun draw(c:Canvas,seconds:Float):Boolean{
  val t=seconds/duration
  if(t>=1f)return false
  // Phần chưa bị quét tới vẫn là hình gốc, nét chữ giữ nguyên độ mịn.
  val edge=image.width*(1f-(t/sweep).coerceIn(0f,1f))
  if(edge>0f){
   c.save();clip.set(left,top,left+edge,top+image.height);c.clipRect(clip)
   paint.alpha=255;c.drawBitmap(image,left,top,paint);c.restore()
  }
  val ar=Color.red(accent);val ag=Color.green(accent);val ab=Color.blue(accent)
  var alive=edge>0f
  for(i in 0 until n){
   val x0=left+px[i];val y0=top+py[i]
   if(x0-left<edge)continue
   val p=col[i]
   val q=((t-delay[i])/life[i])
   if(q>=1f)continue
   alive=true
   // Hạt chưa bong và vừa bong vẫn vẽ bằng chính mảnh hình gốc để nét chữ không bị vỡ thành ô vuông.
   val sx=px[i].toInt();val sy=py[i].toInt()
   src.set(sx,sy,min(image.width,sx+step),min(image.height,sy+step))
   if(q<=0f){paint.alpha=255;dst.set(x0,y0,x0+src.width(),y0+src.height());c.drawBitmap(image,src,dst,paint);continue}
   // Bong ra chậm rồi nhanh dần, như bị gió cuốn.
   val e=q*q*(3f-2f*q)
   val drift=q*(.35f+.65f*q)
   val sway=sin(phase[i]+q*freq[i])*3.2f*u*q
   val x=x0-wx[i]*drift+sway
   val y=y0-wy[i]*e-sway*.4f
   val m=(q*.75f).coerceAtMost(.75f)
   val fade=(1f-q).let{it*it*(1.6f-.6f*it)}
   val baseA=(p ushr 24)
   if(spark[i]){
    paint.color=accent;paint.alpha=(150*fade*(if(q<.5f)q*2f else 1f)).toInt()
    c.drawCircle(x+step*.5f,y+step*.5f,step*(1.6f-q),paint)
    paint.alpha=(255*fade).toInt()
    c.drawCircle(x+step*.5f,y+step*.5f,step*(.55f-.3f*q),paint)
   }else if(q<.22f){
    paint.alpha=(255*fade).toInt()
    val sz=1f-.7f*q
    dst.set(x,y,x+src.width()*sz,y+src.height()*sz);c.drawBitmap(image,src,dst,paint)
   }else{
    val r=(Color.red(p)+(ar-Color.red(p))*m).toInt()
    val g=(Color.green(p)+(ag-Color.green(p))*m).toInt()
    val b=(Color.blue(p)+(ab-Color.blue(p))*m).toInt()
    paint.color=Color.argb((baseA*fade).toInt(),r,g,b)
    val sz=step*(1f-.7f*q)
    c.drawRect(x,y,x+sz,y+sz,paint)
   }
  }
  return alive
 }
}

internal class CloseEffect(private val host:ViewGroup){
 private var ghost:View?=null
 fun clear(){ghost?.let{host.removeView(it)};ghost=null}
 fun play(row:View,enabled:Boolean,backgroundColor:Int){
  clear()
  if(!enabled || !ValueAnimator.areAnimatorsEnabled() || row.width<1 || row.height<1 || !row.isShown)return
  val image=Bitmap.createBitmap(row.width,row.height,Bitmap.Config.ARGB_8888)
  row.draw(Canvas(image))
  // Lớp này chỉ cao bằng hàng phím: hạt dạt ngang nhiều hơn bay lên để không bị cắt ở mép trên.
  val melt=Melt(image,0f,row.resources.displayMetrics.density,duration=1.2f,lift=.3f)
  val layer=object:View(host.context){
   override fun onDraw(c:Canvas){
    val elapsed=(frameTime()-melt.start)/1e9f
    val fade=((melt.duration*.5f-elapsed)/.2f).coerceIn(0f,1f)
    c.drawColor((backgroundColor and 0xffffff) or ((Color.alpha(backgroundColor)*fade).toInt() shl 24))
    if(melt.draw(c,elapsed))postInvalidateOnAnimation()
    else post{if(ghost===this)clear()}
   }
  }
  layer.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  ghost=layer
  host.addView(layer,FrameLayout.LayoutParams(-1,row.height,Gravity.BOTTOM))
 }
}
