package vn.labansung

import android.graphics.*
import android.view.*
import kotlin.math.*

/** Phần tính toán của dòng sáng từ micro, không đụng tới màn hình. */
object FlowCurve{
 const val BEAM=0;const val STROKE=1;const val OFF=2
 val names=arrayOf("Dòng sáng","Nét sáng","Tắt")
 /** Số giây từ lúc hiệu ứng bắt đầu tới lúc chữ thật vào ô. */
 const val LAND=.3f
 /** Số giây một giọt bay. */
 const val FLY=.24f
 /** Giọt cuối rời micro sau giọt đầu chừng này, để cả đàn nối nhau thành một dòng. */
 const val TRAIL=.1f
 /** Nét sáng: mỗi nhịp viết thêm vài chữ cái, cả lượt không quá chừng này nhịp. */
 const val BEAT=24L
 const val BEATS=14
 /** Vệt sau ngòi tắt dần trong chừng này giây. */
 const val TRACE=.34f
 /** Phần của [shown] còn lại sau khi câu [said] ở đầu nó được chốt, đếm theo từ. */
 fun after(shown:String,said:String)=words(shown).drop(words(said).size).joinToString(" ")
 /** Từ vị trí nào của [now] thì viết dần, khi trong ô đang là [shown]. Phần nghe lại và sửa thì vào ngay một lượt. */
 fun from(shown:String,now:String):Int{
  if(now.startsWith(shown))return shown.length
  var left=words(shown).size;var i=0
  while(i<now.length && left>0){
   while(i<now.length && now[i].isWhitespace())i++
   while(i<now.length && !now[i].isWhitespace())i++
   left--
  }
  return i
 }
 /** Cỡ chữ thật so với chiều cao con trỏ, suy từ quãng con trỏ đã đi; số vô lý thì giữ cỡ cũ. */
 fun fit(old:Float,moved:Float,full:Float):Float{val f=if(full>0f)moved/full else 0f;return if(f in .4f..1.1f)f else old}
 /** Số giây quầng sáng ở chữ mới tắt dần. */
 const val GLOW=.36f
 /** Các từ mọc thêm ở cuối [now] so với [old]. Từ được nghe lại và sửa thì không tính. */
 fun fresh(old:String,now:String):List<String>{
  val a=words(old);val b=words(now)
  return if(b.size>a.size)b.drop(a.size) else emptyList()
 }
 private fun words(s:String)=s.split(' ','\n').filter{it.isNotEmpty()}
 /**
  * Chỗ từng từ sẽ nằm, tính từ con trỏ ở [x] trên dòng cao [tall] có mép trên [top]. [gap] là bề rộng dấu cách, [glued] là
  * con trỏ đang dính ngay sau một chữ. Trả về bộ ba (trái, trên, rộng) cho mỗi từ.
  */
 fun spots(widths:List<Float>,x:Float,top:Float,tall:Float,gap:Float,left:Float,right:Float,wrap:Boolean,glued:Boolean):List<Triple<Float,Float,Float>>{
  var at=if(glued)x+gap else x;var y=top
  return widths.map{w->
   if(at+w>right){if(wrap){if(at>left){at=left;y+=tall}} else at=max(left,right-w)}
   Triple(at,y,w).also{at+=w+gap}
  }
 }
 /** Quãng đường của giọt sau thời gian [u] từ 0 tới 1: rời micro nhẹ, giữa đường nhanh, tới nơi thì hãm lại. */
 fun way(u:Float):Float{val v=u.coerceIn(0f,1f);return v*v*(3f-2f*v)}
 /** Điểm trên đường cong bậc hai qua điểm uốn [b]. */
 fun bend(a:Float,b:Float,c:Float,e:Float)=(1-e)*(1-e)*a+2*(1-e)*e*b+e*e*c
}

/**
 * Ánh sáng quanh chữ hiện ra khi nói, chữ luôn là chữ thật của ứng dụng. Dòng sáng: giọt bay từ micro rồi nở quầng ở chữ.
 * Nét sáng: ngòi sáng chạy theo con trỏ thật trong lúc bàn phím viết dần từng chữ cái. Không nhận chạm, tự đóng khi hết việc.
 */
internal class VoiceFlow(private val host:ViewGroup,dark:Boolean):View(host.context){
 private class Drop(val fx:Float,val fy:Float,val bx:Float,val by:Float,val tx:Float,val ty:Float,val wait:Float,val warm:Boolean)
 private class Bloom(val box:RectF,val wait:Float)
 private class Wave(val drops:List<Drop>,val blooms:List<Bloom>,var land:(()->Unit)?){
  var t=0f
  /** Chỗ đoán sai xa chữ thật: thôi nở quầng, khỏi sáng ở chỗ trống. */
  var lost=false
 }
 private class Trace(val x:Float,val y:Float,val tall:Float){var age=0f}
 private val d=resources.displayMetrics.density
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val cool=halo(if(dark)0xff8fb8ff.toInt() else 0xff2f6bff.toInt())
 private val warm=halo(if(dark)0xffc3a6ff.toInt() else 0xff8a4dff.toInt())
 private val white=halo(Color.WHITE)
 private val spot=RectF()
 private val traces=ArrayList<Trace>()
 /** Chỗ ngòi sáng đang tới, là con trỏ thật. Rỗng là không viết. */
 private var nib:RectF?=null
 private var nibX=0f
 private var nibIdle=0f
 private val waves=ArrayList<Wave>()
 private var popup:android.widget.PopupWindow?=null
 private var last=0L
 private var dx=0f;private var dy=0f;private var top=0
 private val speed=animScale()
 private fun halo(color:Int)=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).also{
  val c=color and 0xffffff
  Canvas(it).drawCircle(32f,32f,32f,Paint(Paint.ANTI_ALIAS_FLAG).apply{
   shader=RadialGradient(32f,32f,32f,intArrayOf(color,c or 0x8c000000.toInt(),c),floatArrayOf(0f,.25f,1f),Shader.TileMode.CLAMP)
  })
 }
 private fun open(y:Int,bottom:Int):Boolean{
  if(popup!=null && y>=top)return true
  close();importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  val at=IntArray(2);host.getLocationOnScreen(at)
  val child=android.widget.PopupWindow(this,host.width.coerceAtLeast(1),(bottom-y).coerceAtLeast(1),false).apply{
   isTouchable=false;isClippingEnabled=false;setIsLaidOutInScreen(true);isAttachedInDecor=false;animationStyle=0
  }
  if(runCatching{child.showAtLocation(host,Gravity.TOP or Gravity.LEFT,at[0],y)}.isFailure)return false
  popup=child;top=y;dx=-at[0].toFloat();dy=-y.toFloat();last=0L;lively(this)
  return true
 }
 /** Thả giọt từ [from] tới các [boxes], tọa độ màn hình. [land] chạy đúng một lần khi giọt đầu tới nơi. */
 fun launch(from:PointF,boxes:List<RectF>,land:()->Unit):Boolean{
  if(boxes.isEmpty() || !open(max(0f,boxes.minOf{it.top}-90*d).toInt(),(from.y+40*d).toInt()))return false
  val drops=ArrayList<Drop>()
  val counts=boxes.map{b->(b.width()/(9*d)).toInt().coerceIn(1,if(boxes.size>3)3 else 6)};val all=counts.sum();var nth=0
  boxes.forEachIndexed{i,b->
   // Nói nhanh thì nhiều từ ra cùng lúc, giữ tổng số giọt vừa phải.
   val n=counts[i]
   for(k in 0 until n){
    val x=b.left+b.width()*(k+.5f)/n;val y=b.centerY()
    val sway=((i*7+k*5)%9-4)*13*d
    drops+=Drop(from.x,from.y,from.x+(x-from.x)*.25f+sway,from.y+(y-from.y)*.72f,x,y,FlowCurve.TRAIL*nth++/max(1,all-1),(i+k)%2==1)
   }
  }
  waves+=Wave(drops,boxes.mapIndexed{i,b->Bloom(RectF(b),.04f+.07f*i/boxes.size)},land)
  invalidate();return true
 }
 /** Con trỏ thật vừa tới [caret] trong lúc viết: ngòi sáng chạy theo, sang dòng mới thì nhảy thẳng xuống. */
 fun write(caret:RectF){
  val at=IntArray(2);host.getLocationOnScreen(at)
  if(!open(max(0f,caret.top-90*d).toInt(),at[1]+host.height))return
  val old=nib
  if(old==null || abs(old.top-caret.top)>caret.height()*.5f || caret.left<nibX-caret.height()*.3f){traces.clear();nibX=caret.left}
  nib=RectF(caret);nibIdle=0f;invalidate()
 }
 /** Chữ vừa bị sửa hay rút lại: xóa vệt cũ, khỏi sáng ở chỗ trống. */
 fun rub(){traces.clear();nib=null}
 /** Vẽ ngòi và vệt phía sau. Trả về true khi còn việc. */
 private fun stroke(c:Canvas,dt:Float):Boolean{
  nib?.let{n->
   val was=nibX;nibX+=(n.left-nibX)*(1-exp(-dt*60));nibIdle+=dt
   val tall=n.height();var x=was
   // Rải vệt đều theo quãng đường, khung hình thưa cũng không đứt.
   while(x<nibX-tall*.12f){x+=tall*.12f;traces+=Trace(x,n.centerY(),tall)}
   if(traces.isEmpty() || nibX>was+.5f)traces+=Trace(nibX,n.centerY(),tall)
  }
  while(traces.size>160)traces.removeAt(0)
  val it=traces.iterator()
  while(it.hasNext()){
   val t=it.next();t.age+=dt;val q=t.age/FlowCurve.TRACE
   if(q>=1f){it.remove();continue}
   glow(c,if(q>.4f)warm else cool,t.x,t.y,t.tall*.42f,t.tall*.6f,.2f*(1-q)*(1-q))
  }
  nib?.let{n->
   val h=n.height();val a=(1f-(nibIdle-.09f)/.14f).coerceIn(0f,1f)
   glow(c,cool,nibX,n.centerY(),h*.62f,h*.78f,.6f*a);glow(c,white,nibX,n.centerY(),h*.12f,h*.62f,a)
   if(a<=0f)nib=null
  }
  return nib!=null || traces.isNotEmpty()
 }
 /** Chữ thật đã vào ô và con trỏ đứng ngay sau nó ở [caret]: dời quầng của dòng cuối về đúng chỗ. */
 fun align(caret:RectF){
  val w=waves.lastOrNull{it.land==null}?:return
  val end=w.blooms.lastOrNull()?.box?:return
  val at=end.top;val by=caret.top-at;val bx=caret.left-end.right;val tall=caret.height()
  if(abs(by)<.5f && abs(bx)<.5f)return
  if(abs(by)>tall*1.5f || abs(bx)>tall*3){w.lost=true;return}
  for(b in w.blooms)if(b.box.top==at)b.box.offset(bx,by)
 }
 fun close(){popup?.dismiss();popup=null}
 fun cancel(){waves.clear();traces.clear();nib=null;close()}
 private fun glow(c:Canvas,b:Bitmap,x:Float,y:Float,rx:Float,ry:Float,a:Float){
  if(a<=0f)return
  paint.alpha=(255*a.coerceAtMost(1f)).toInt();spot.set(x-rx,y-ry,x+rx,y+ry);c.drawBitmap(b,null,spot,paint)
 }
 override fun onDraw(c:Canvas){
  val now=frameTime();val dt=if(last==0L)0f else ((now-last)/1e9f).coerceIn(0f,.1f);last=now
  c.save();c.translate(dx,dy)
  val writing=stroke(c,dt/speed)
  val it=waves.iterator()
  while(it.hasNext()){
   val w=it.next();w.t+=dt/speed
   if(w.t>=FlowCurve.LAND)w.land?.let{f->w.land=null;post{f()}}
   for(p in w.drops){
    val u=(w.t-p.wait)/FlowCurve.FLY
    if(u<=0f || u>=1f)continue
    for(k in 6 downTo 0){
     val v=u-k*.045f;if(v<=0f)continue
     val e=FlowCurve.way(v);val r=(8.5f-3.5f*v)*(1-k*.09f)*d
     glow(c,if(p.warm)warm else cool,FlowCurve.bend(p.fx,p.bx,p.tx,e),FlowCurve.bend(p.fy,p.by,p.ty,e),r,r,(.85f-k*.12f)*min(1f,u*5))
    }
    val e=FlowCurve.way(u);glow(c,white,FlowCurve.bend(p.fx,p.bx,p.tx,e),FlowCurve.bend(p.fy,p.by,p.ty,e),4.2f*d,4.2f*d,1f)
   }
   var busy=w.land!=null || w.drops.any{p->w.t<p.wait+FlowCurve.FLY}
   if(!w.lost)for(b in w.blooms){
    val q=(w.t-FlowCurve.LAND-b.wait)/FlowCurve.GLOW
    if(q<1f)busy=true
    if(q<=0f || q>=1f)continue
    val fade=(1-q)*(1-q);val grow=1-(1-q)*(1-q)
    glow(c,cool,b.box.centerX(),b.box.centerY(),b.box.width()*(.55f+.25f*grow)+8*d,b.box.height()*(.6f+.3f*grow),.55f*fade)
    glow(c,warm,b.box.left+b.box.width()*grow,b.box.centerY(),b.box.height()*.55f,b.box.height()*.55f,.5f*fade)
   }
   if(!busy)it.remove()
  }
  c.restore()
  if(waves.isEmpty() && !writing)post{if(waves.isEmpty() && traces.isEmpty() && nib==null)close()} else postInvalidateOnAnimation()
 }
}
