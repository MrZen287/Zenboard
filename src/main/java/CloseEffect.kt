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

/** Nhịp chuyển động của bụi. Hạt đầu tiên phải rời chỗ ngay ở khung đầu, không có quãng đứng yên. */
object MeltCurve{
 /** Phần quét chiếm bao nhiêu thời gian, tính theo tỷ lệ. */
 const val SWEEP=.42f
 /** Một hai từ thì quét rất nhanh để cả từ tan gần như cùng lúc, nét rộng [dp] mới quét hết tốc độ thường. */
 fun sweep(dp:Float)=((dp-40f)/560f).coerceIn(.02f,SWEEP)
 /** [pos] là 0 ở mép phải của nét và 1 ở mép trái. [jitter] trong khoảng 0 đến 1. */
 fun delay(pos:Float,jitter:Float,sweep:Float=SWEEP)=pos*sweep+jitter*jitter*jitter*.1f
 /** Quãng bay lên. Có sẵn vận tốc lúc bong ra rồi mới nhanh dần. */
 fun rise(q:Float)=q*(.55f+.45f*q)
 /** Quãng dạt ngang theo gió. */
 fun drift(q:Float)=q*(.7f+.3f*q)
}

/**
 * Tan thành bụi: chia hình thành hàng nghìn hạt nhỏ, quét từ mép phải của nét chữ sang trái. Hạt bay ngay từ
 * khung đầu tiên: bay lên và dạt sang trái theo gió, lắc nhẹ, nhỏ dần, ngả sang màu nhấn rồi mờ hẳn. Vài hạt sáng lấp lánh.
 * Mọi mảng tính sẵn lúc tạo. Hạt được gom thành từng mẻ tam giác nên mỗi khung chỉ có vài lệnh vẽ.
 */
internal class Melt(private val image:Bitmap,private val top:Float,private val u:Float,private val left:Float=0f,
 val duration:Float=1.45f,private val accent:Int=0xff73daca.toInt(),private val lift:Float=1f,private val sand:Boolean=false,front:Float=0f){
 private var start=0L
 /** Số giây kể từ khung vẽ đầu tiên, để lúc dựng hạt không ăn mất đoạn đầu. */
 fun elapsed(now:Long):Float{if(start==0L)start=now;return (now-start)/1e9f}
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val piece=Paint(Paint.FILTER_BITMAP_FLAG).apply{shader=BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)}
 private val grain=Paint().apply{color=Color.WHITE}
 private val step:Int
 private val n:Int
 private val px:FloatArray;private val py:FloatArray;private val col:IntArray
 private val delay:FloatArray;private val life:FloatArray
 private val wx:FloatArray;private val wy:FloatArray;private val freq:FloatArray;private val phase:FloatArray
 private val spark:BooleanArray
 /** Mép trái và phải của phần có nét, để vệt quét không chạy qua chỗ trống. */
 private val from:Float;private val to:Float
 private val sweep:Float
 // Mẻ mảnh hình gốc và mẻ hạt màu, mỗi hạt bốn đỉnh.
 private val pv=FloatArray(BATCH*8);private val pt=FloatArray(BATCH*8);private val pc=IntArray(BATCH*4)
 private val gv=FloatArray(BATCH*8);private val gc=IntArray(BATCH*4)
 private var pieces=0;private var grains=0
 init{
  val w=image.width;val h=image.height
  var s=maxOf(2,(.8f*u).roundToInt())
  while((w/s)*(h/s)>16000)s++
  step=s
  val cols=(w+s-1)/s;val rows=(h+s-1)/s
  val keep=IntArray(cols*rows)
  val colors=IntArray(cols*rows)
  val pixels=IntArray(w*h);image.getPixels(pixels,0,w,0,0,w,h)
  var count=0;var first=cols;var last=-1
  for(r in 0 until rows)for(c in 0 until cols){
   // Lấy điểm đậm nhất trong vài điểm của ô để chữ mảnh vẫn ra hạt.
   var best=0;var a=0
   val x0=c*s;val y0=r*s
   for(j in 0..2)for(k in 0..2){
    val x=min(w-1,x0+k*(s-1)/2);val y=min(h-1,y0+j*(s-1)/2)
    val p=pixels[y*w+x];val pa=p ushr 24
    if(pa>a){a=pa;best=p}
   }
   if(a<28)continue
   colors[r*cols+c]=best;keep[count++]=r*cols+c
   if(c<first)first=c
   if(c>last)last=c
  }
  n=count
  from=(first*s).toFloat().coerceAtMost(w.toFloat());to=((last+1)*s).toFloat().coerceIn(0f,w.toFloat())
  sweep=if(front>0f)front else MeltCurve.sweep((to-from)/u)
  px=FloatArray(n);py=FloatArray(n);col=IntArray(n);delay=FloatArray(n);life=FloatArray(n)
  wx=FloatArray(n);wy=FloatArray(n);freq=FloatArray(n);phase=FloatArray(n);spark=BooleanArray(n)
  val rnd=kotlin.random.Random(w*31+h)
  val wide=maxOf(1,last+1-first).toFloat()
  val glow=min(.07f,700f/maxOf(1,n))
  for(i in 0 until n){
   val k=keep[i];val c=k%cols;val r=k/cols
   px[i]=(c*s).toFloat();py[i]=(r*s).toFloat();col[i]=colors[k]
   delay[i]=MeltCurve.delay((last-c)/wide,rnd.nextFloat(),sweep)
   life[i]=.42f+rnd.nextFloat()*.4f
   wx[i]=(14f+rnd.nextFloat()*58f)*u
   wy[i]=(12f+rnd.nextFloat()*64f)*u*lift
   freq[i]=4f+rnd.nextFloat()*7f
   phase[i]=rnd.nextFloat()*6.283f
   spark[i]=rnd.nextFloat()<glow
  }
 }
 private fun quad(v:FloatArray,at:Int,x:Float,y:Float,w:Float,h:Float){
  val o=at*8
  v[o]=x;v[o+1]=y;v[o+2]=x+w;v[o+3]=y;v[o+4]=x+w;v[o+5]=y+h;v[o+6]=x;v[o+7]=y+h
 }
 private fun flushPieces(c:Canvas){
  if(pieces>0)c.drawVertices(Canvas.VertexMode.TRIANGLES,pieces*8,pv,0,pt,0,pc,0,CORNERS,0,pieces*6,piece)
  pieces=0
 }
 private fun flushGrains(c:Canvas){
  if(grains>0)c.drawVertices(Canvas.VertexMode.TRIANGLES,grains*8,gv,0,null,0,gc,0,CORNERS,0,grains*6,grain)
  grains=0
 }
 private var last=0f
 private var loose=false
 private var dim=1f
 /** Cho mọi hạt còn dính rời đi ngay từ khung này và nhạt bớt, dùng khi phía dưới có chữ mới. */
 fun letGo(){
  if(loose)return
  loose=true
  for(i in 0 until n)delay[i]=min(delay[i],last+i%7*.006f)
 }
 /** Vẽ khung ở giây thứ [seconds]. Trả về false khi đã tan hết. */
 fun draw(c:Canvas,seconds:Float):Boolean{
  val t=seconds/duration
  if(t>=1f || n==0)return false
  // Phần chưa bị quét tới vẫn là hình gốc, nét chữ giữ nguyên độ mịn.
  last=t
  if(loose)dim=max(.45f,dim-.06f)
  // Kiểu cát: cả chữ rã thành hạt tại chỗ ngay từ khung đầu, không có nét nguyên vẹn nào hiện lại sau khi chữ thật mất.
  val edge=if(t>=sweep || loose || sand)0f else from+(to-from)*(1f-t/sweep)
  if(edge>0f){
   c.save();c.clipRect(left,top,left+edge,top+image.height)
   paint.alpha=255;c.drawBitmap(image,left,top,paint);c.restore()
  }
  val ar=Color.red(accent);val ag=Color.green(accent);val ab=Color.blue(accent)
  var alive=edge>0f
  for(i in 0 until n){
   if(px[i]<edge)continue
   val q=(t-delay[i])/life[i]
   if(q>=1f)continue
   alive=true
   val x0=left+px[i];val y0=top+py[i]
   val sw=min(image.width-px[i],step.toFloat());val sh=min(image.height-py[i],step.toFloat())
   // Rời đi ngay rồi nhanh dần, như bị gió cuốn.
   val f=q.coerceAtLeast(0f)
   val sway=sin(phase[i]+f*freq[i])*3.2f*u*f
   val x=x0-wx[i]*MeltCurve.drift(f)+sway
   val y=y0-wy[i]*MeltCurve.rise(f)-sway*.4f
   val fade=(1f-f).let{it*it*(1.6f-.6f*it)}.coerceAtMost(1f)*dim
   if(f>0f && spark[i]){
    paint.color=accent;paint.alpha=(150*fade*(if(f<.5f)f*2f else 1f)).toInt()
    c.drawCircle(x+step*.5f,y+step*.5f,step*(1.6f-f),paint)
    paint.alpha=(255*fade).toInt()
    c.drawCircle(x+step*.5f,y+step*.5f,step*(.55f-.3f*f),paint)
   }else if(f<.22f){
    // Hạt chưa bong và vừa bong vẫn là chính mảnh hình gốc để nét chữ không bị vỡ thành ô vuông.
    val z=if(sand)max(.86f-min(t*6f,.16f)-.4f*f,.4f) else 1f-.7f*f
    val m=if(sand)(1f-z)*.5f else 0f
    quad(pv,pieces,x+sw*m,y+sh*m,sw*z,sh*z);quad(pt,pieces,px[i],py[i],sw,sh)
    java.util.Arrays.fill(pc,pieces*4,pieces*4+4,((255*fade).toInt() shl 24) or 0xffffff)
    if(++pieces==BATCH)flushPieces(c)
   }else{
    val p=col[i];val m=(f*.75f).coerceAtMost(.75f)
    val r=(Color.red(p)+(ar-Color.red(p))*m).toInt()
    val g=(Color.green(p)+(ag-Color.green(p))*m).toInt()
    val b=(Color.blue(p)+(ab-Color.blue(p))*m).toInt()
    val z=step*(1f-.7f*f)
    quad(gv,grains,x,y,z,z)
    java.util.Arrays.fill(gc,grains*4,grains*4+4,Color.argb(((p ushr 24)*fade).toInt(),r,g,b))
    if(++grains==BATCH)flushGrains(c)
   }
  }
  flushPieces(c);flushGrains(c)
  return alive
 }
 private companion object{
  const val BATCH=2048
  val CORNERS=ShortArray(BATCH*6).also{for(i in 0 until BATCH){val o=i*6;val v=i*4
   it[o]=v.toShort();it[o+1]=(v+1).toShort();it[o+2]=(v+2).toShort();it[o+3]=v.toShort();it[o+4]=(v+2).toShort();it[o+5]=(v+3).toShort()}}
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
    val elapsed=melt.elapsed(frameTime())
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
