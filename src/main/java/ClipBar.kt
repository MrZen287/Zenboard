package vn.labansung

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

/** Một nội dung trên thanh dán. [label] là chữ hiện trên viên thuốc, [text] là thứ được dán. */
class Clip(val text:String,val label:String,val kind:Kind,val time:Long){
 /** WORD là từ gợi ý khi đang gõ, không phải nội dung đã sao chép. */
 enum class Kind{TEXT,CODE,LINK,PHONE,WORD}
}

/**
 * Thanh dán nằm trong vùng trong suốt phía trên bàn phím: trượt lên từ sau hàng phím, mỗi nội dung là một viên thuốc
 * tự co kéo, kéo ngang để xem thêm. Bấm nút đóng thì chữ tan thành bụi rồi thanh mới trượt xuống.
 *
 * Cửa sổ bàn phím giữ nguyên chiều cao nên không phải dựng lại từng khung hình; [resize] báo khi ứng dụng cần
 * chừa hoặc trả lại chỗ cho thanh.
 */
class ClipBar(ctx:Context,private val paste:(Clip)->Boolean,private val remove:(Clip)->Unit,private val close:()->Unit,
 private val left:()->Float,private val resize:()->Unit):View(ctx){
 private val u=resources.displayMetrics.density
 private val tall=46*u
 private val sky=112*u
 private val pillTop=6*u
 private val pillH=34*u
 private val gap=6*u
 /** Đang hiện từ gợi ý: không có nút đóng, không tự ẩn. */
 private var words=false
 private val tail get()=if(words)8*u else 48*u
 private val hold=280L

 private class Pill(var clip:Clip,val natural:Float){
  val x=Spring(0f);val y=Spring(0f);val w=Spring(0f);val show=Spring(0f);val size=Spring(.7f)
  var tx=0f;var tw=0f
  var gone=false;var press=false;var drag=false
 }
 private val pills=mutableListOf<Pill>()
 private val rise=Spring(0f)
 private val cross=Spring(0f)
 private var dark=false
 private var motion=true
 private var sideL=0f
 private var sideR=0f
 private var scroll=0f
 private var speed=0f
 private var far=0f
 private var held:Pill?=null
 private var last=0L
 var open=false
  private set
 /** Phần chiều cao ứng dụng phải chừa cho thanh. */
 val space get()=if(open || dust!=null || sliding)tall.toInt() else 0
 private var sliding=false

 private val fill=Paint(Paint.ANTI_ALIAS_FLAG)
 private val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=15*u;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
 private val bold=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=15*u;typeface=Typeface.create("sans-serif",Typeface.BOLD);letterSpacing=.05f}
 private val mask=Paint().apply{xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_IN)}
 private val fade=LinearGradient(0f,0f,1f,0f,Color.BLACK,0,Shader.TileMode.CLAMP)
 private val move=Matrix()
 private val box=RectF()
 private val shape=Path()

 private val inkColor get()=if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 private var barColor=0
 private val accent get()=if(dark)0xff7daaff.toInt() else 0xff2f6bff.toInt()
 private fun hue(k:Clip.Kind)=when(k){Clip.Kind.CODE->0xffe5712c.toInt();Clip.Kind.LINK->0xff0c8fd6.toInt();Clip.Kind.PHONE->0xff17a05a.toInt();else->inkColor}
 private fun paintOf(c:Clip)=if(c.kind==Clip.Kind.CODE)bold else ink
 private fun animated()=motion && isAttachedToWindow && android.animation.ValueAnimator.areAnimatorsEnabled()
 private val viewW get()=width-sideL-sideR-tail

 fun style(night:Boolean,color:Int,effects:Boolean,l:Int,r:Int){
  dark=night;barColor=color;motion=effects;sideL=l.toFloat();sideR=r.toFloat();arrange();invalidate()
 }
 override fun onMeasure(w:Int,h:Int)=setMeasuredDimension(MeasureSpec.getSize(w),(sky+tall).toInt())
 override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int){arrange();if(!animated())rest()}

 /** Hiện các nội dung theo thứ tự mới nhất trước. Danh sách rỗng thì trượt xuống. */
 fun show(clips:List<Clip>,typing:Boolean=false){
  if(clips.isEmpty() && !typing){hide();return}
  if(typing && open && words && pills.filter{!it.gone}.map{it.clip.text to it.clip.time}==clips.map{it.text to it.time})return
  if(words!=typing){words=typing;held=null;target=null}
  if(dust!=null){dust=null}
  val was=open || rise.x>.02f
  if(!open){
   open=true;sliding=false
   if(!was){pills.clear();scroll=0f;speed=0f}
   resize()
  }
  val fresh=pills.firstOrNull{!it.gone}?.clip?.text!=clips.firstOrNull()?.text
  val old=pills.filter{!it.gone}
  val live=clips.map{c->
   old.firstOrNull{it.clip.text==c.text}?.also{it.clip=c}?:Pill(c,ceil(paintOf(c).measureText(c.label))+23*u+(if(c.kind==Clip.Kind.TEXT || c.kind==Clip.Kind.WORD)0f else 21*u)).also{
    it.x.jump(sideL+7*u);it.w.jump(pillH)
    // Từ gợi ý đổi theo từng phím nên hiện ngay đúng chỗ, chỉ rõ dần.
    if(typing){it.size.jump(1f);it.w.jump(-1f)}
    if(!was){it.show.jump(1f);it.size.jump(1f);it.w.jump(-1f)}
   }
  }
  for(p in old)if(p !in live)p.gone=true
  val leaving=pills.filter{it.gone}
  pills.clear();pills.addAll(live);pills.addAll(leaving)
  if(fresh){scroll=0f;speed=0f}
  arrange()
  // Thanh mới trượt lên thì các viên đã nằm sẵn đúng chỗ.
  for(p in live)if(p.w.x<0f){p.x.jump(p.tx);p.w.jump(p.tw)}
  if(!animated()){rise.jump(1f);rest()}
  wake()
 }
 /** Trượt xuống, không tan bụi. */
 fun hide(){
  if(!open)return
  open=false;held=null
  if(!animated()){settle();return}
  sliding=true;wake()
 }
 /** Mất ngay, dùng khi đổi ô nhập hoặc bàn phím đóng. */
 fun drop(){if(open || sliding || dust!=null){open=false;settle()}}
 private fun settle(){
  open=false;sliding=false;dust=null;rise.jump(0f);pills.clear();scroll=0f;speed=0f;last=0L
  invalidate();resize()
 }
 private fun rest(){for(p in pills){p.x.jump(p.tx);p.w.jump(p.tw);p.show.jump(1f);p.size.jump(1f)}}
 private fun wake(){postInvalidateOnAnimation()}

 private fun arrange(){
  val all=pills.filter{!it.gone}
  if(all.isEmpty() || width==0)return
  val view=viewW-16*u
  val front=all.take(4)
  val room=view-gap*(front.size-1)-(if(all.size>4)20*u else 0f)
  val want=front.map{it.natural}.toFloatArray()
  val h=held
  var top=170*u
  if(h!=null && h in front && front.size>1){
   val small=min(52*u,room/front.size)
   val big=min(h.natural,room-small*(front.size-1))
   for(i in want.indices)want[i]=if(front[i]===h)big else min(want[i],max(small,(room-big)/(front.size-1)))
  }else if(want.sum()>room){
   // Hạ dần mức trần cho tới khi vừa chỗ: viên dài nhường trước, mã xác thực luôn đủ số.
   fun cap(i:Int,m:Float)=if(front[i].clip.kind==Clip.Kind.CODE)want[i] else min(want[i],m)
   var lo=0f;var hi=want.max()
   repeat(20){val m=(lo+hi)/2;var s=0f;for(i in want.indices)s+=cap(i,m);if(s>room)hi=m else lo=m}
   lo=max(lo,82*u)
   for(i in want.indices)want[i]=cap(i,lo)
   top=max(100*u,lo)
  }else if(front.size>1){
   val more=min(18*u,(room-want.sum())/front.size)
   for(i in want.indices)want[i]+=more
  }else want[0]=min(want[0],view)
  var x=sideL+7*u
  all.forEachIndexed{i,p->
   p.tw=when{i<4->want[i];p===h->min(p.natural,view-60*u);p.clip.kind==Clip.Kind.CODE->p.natural;else->min(p.natural,top)}
   p.tx=x;x+=p.tw+gap
  }
  far=max(0f,x-gap+9*u-(sideL+viewW))
 }

 // ----- Vẽ -----
 override fun onDraw(c:Canvas){
  if(!open && !sliding && dust==null)return
  val now=frameTime()
  val dt=frameStep(last,now)
  last=now
  val busy=step(dt)
  val base=sky+tall*(1-rise.x)
  fill.color=barColor;c.drawRect(0f,base,width.toFloat(),height.toFloat(),fill)
  if(dust==null)strip(c,base)
  if(!words)button(c,base)
  dust?.let{d->
   val t=(now-d.start)/1e9f
   val alive=d.draw(c,t)
   if(t>.74f && !sliding){sliding=true}
   if(!alive && rise.x<.01f){post{if(dust===d && !open)settle()}}
   else wake()
  }
  if(sliding && dust==null && rise.x==0f)post{if(sliding && !open)settle()}
  if(busy || sliding)wake() else if(open){last=0L;if(!words)postInvalidateDelayed(250)}
 }
 private fun step(dt:Float):Boolean{
  var busy=false
  fun go(s:Spring,to:Float,speed:Float){if(s.x!=to || s.v!=0f){s.step(to,speed,dt);if(s.x!=to || s.v!=0f)busy=true}}
  go(rise,if(open || dust!=null && !sliding)1f else 0f,if(open)19f else 17f)
  go(cross,if(pressX)1f else 0f,22f)
  val each=pills.iterator()
  while(each.hasNext()){
   val p=each.next()
   if(p.gone){
    if(p.clip.kind==Clip.Kind.WORD)go(p.show,0f,45f) else{go(p.show,0f,24f);go(p.y,-46*u,20f)}
    if(p.show.x<.02f)each.remove()
   }else{
    bounce(p.w,p.tw,dt).let{if(it)busy=true};bounce(p.x,p.tx,dt).let{if(it)busy=true}
    if(!p.drag)go(p.y,0f,20f)
    go(p.show,1f,20f);go(p.size,if(p.press).94f else 1f,24f)
   }
  }
  if(!panning){
   val goal=scroll.coerceIn(0f,far)
   if(goal!=scroll){
    val s=Spring(scroll);s.v=speed;s.step(goal,16f,dt);scroll=s.x;speed=s.v
    if(abs(scroll-goal)<.4f){scroll=goal;speed=0f}
    busy=true
   }else if(abs(speed)>8*u){scroll+=speed*dt;speed*=exp(-3.4f*dt);busy=true}
   else speed=0f
  }
  return busy
 }
 /** Lò xo hơi nảy để viên thuốc co kéo có độ đàn hồi. */
 private fun bounce(s:Spring,to:Float,dt:Float):Boolean{
  if(s.x==to && s.v==0f)return false
  val f=17f;val z=.74f
  repeat(4){val h=dt/4;s.v+=(-f*f*(s.x-to)-2*z*f*s.v)*h;s.x+=s.v*h}
  if(abs(s.x-to)<.3f && abs(s.v)<6f)s.jump(to)
  return s.x!=to
 }
 private fun strip(c:Canvas,base:Float){
  val r=sideL+viewW
  val save=c.saveLayer(sideL,base,r,base+tall,null)
  for(p in pills)pill(c,p,base)
  // Mờ dần ở mép còn nội dung.
  edge(c,r-16*u,r,base,false)
  if(scroll>u)edge(c,sideL,sideL+16*u,base,true)
  c.restoreToCount(save)
 }
 private fun edge(c:Canvas,a:Float,b:Float,base:Float,flip:Boolean){
  move.setScale(if(flip)a-b else b-a,1f);move.postTranslate(if(flip)b else a,0f)
  fade.setLocalMatrix(move);mask.shader=fade
  c.drawRect(a,base,b,base+tall,mask)
 }
 private fun pill(c:Canvas,p:Pill,base:Float){
  val x=p.x.x-scroll;val w=max(20*u,p.w.x)
  if(x>sideL+viewW || x+w<sideL)return
  val a=p.show.x.coerceIn(0f,1f)
  c.save()
  c.translate(x+w/2,base+pillTop+pillH/2+p.y.x);c.scale(p.size.x,p.size.x)
  c.translate(-w/2,-pillH/2)
  box.set(0f,0f,w,pillH)
  fill.color=if(dark)0x1effffff else 0xa3ffffff.toInt();fill.alpha=(fill.alpha*a).toInt()
  if(!dark)fill.setShadowLayer(2.5f*u,0f,u,Color.argb((34*a).toInt(),20,30,60))
  c.drawRoundRect(box,pillH/2,pillH/2,fill);fill.clearShadowLayer()
  line.strokeWidth=max(1f,.8f*u);line.color=if(dark)0x24ffffff else 0xf0ffffff.toInt();line.alpha=(line.alpha*a).toInt()
  box.inset(.4f*u,.4f*u);c.drawRoundRect(box,pillH/2,pillH/2,line)
  val cut=w<p.natural-2*u
  var tx=11*u
  c.clipRect(0f,0f,w-4*u,pillH)
  if(p.clip.kind!=Clip.Kind.TEXT && p.clip.kind!=Clip.Kind.WORD && (!cut || p.clip.kind==Clip.Kind.CODE)){
   icon(c,p.clip.kind,tx,pillH/2-7.5f*u,a);tx+=21*u
  }
  val t=paintOf(p.clip)
  // Từ sửa lỗi đứng đầu và có màu nhấn.
  t.color=if(p.clip.kind==Clip.Kind.WORD && p.clip.time==1L)accent else inkColor;t.alpha=(255*a).toInt()
  if(cut){
   val s=LinearGradient(w-30*u,0f,w-7*u,0f,inkColor,inkColor and 0xffffff,Shader.TileMode.CLAMP);t.shader=s
  }
  c.drawText(p.clip.label,tx,pillH/2-(t.ascent()+t.descent())/2,t)
  t.shader=null
  c.restore()
 }
 private fun icon(c:Canvas,k:Clip.Kind,x:Float,y:Float,a:Float){
  c.save();c.translate(x,y);c.scale(15*u/24,15*u/24)
  line.strokeWidth=2.1f;line.color=hue(k);line.alpha=(255*a).toInt()
  shape.reset()
  when(k){
   Clip.Kind.CODE->{c.drawCircle(8f,15f,4f,line);shape.moveTo(11f,12f);shape.lineTo(19f,4f);shape.moveTo(16f,7f);shape.lineTo(19f,10f)}
   Clip.Kind.LINK->{
    c.save();c.rotate(-45f,12f,12f)
    shape.moveTo(10f,8f);shape.lineTo(6f,8f);shape.cubicTo(.8f,8f,.8f,16f,6f,16f);shape.lineTo(10f,16f)
    shape.moveTo(14f,8f);shape.lineTo(18f,8f);shape.cubicTo(23.2f,8f,23.2f,16f,18f,16f);shape.lineTo(14f,16f)
    shape.moveTo(8f,12f);shape.lineTo(16f,12f)
    c.drawPath(shape,line);c.restore();shape.reset()
   }
   else->{
    shape.moveTo(6f,3f);shape.lineTo(9f,3f);shape.lineTo(11f,8f);shape.lineTo(8.5f,9.5f);shape.cubicTo(9.7f,12.3f,11.7f,14.3f,14.5f,15.5f)
    shape.lineTo(16f,13f);shape.lineTo(21f,15f);shape.lineTo(21f,18f);shape.cubicTo(21f,19.7f,19.7f,21f,18f,21f)
    shape.cubicTo(9.7f,20.5f,3.5f,14.3f,3f,6f);shape.cubicTo(3f,4.3f,4.3f,3f,6f,3f)
   }
  }
  c.drawPath(shape,line);c.restore()
 }
 private fun button(c:Canvas,base:Float){
  val x=width-sideR-tail/2-u;val y=base+tall/2;val r=15*u*(1-.08f*cross.x)
  fill.color=if(dark)0x1affffff else 0x99ffffff.toInt();c.drawCircle(x,y,r,fill)
  line.strokeWidth=1.6f*u;line.color=if(dark)0x24ffffff else 0x21141e3c;c.drawCircle(x,y,r,line)
  line.color=accent
  box.set(x-r,y-r,x+r,y+r);c.drawArc(box,-90f,360*left().coerceIn(0f,1f),false,line)
  c.save();c.rotate(90*cross.x,x,y)
  val s=4.4f*u;line.strokeWidth=1.9f*u;line.color=inkColor
  c.drawLine(x-s,y-s,x+s,y+s,line);c.drawLine(x+s,y-s,x-s,y+s,line)
  c.restore()
 }

 // ----- Tan thành bụi -----
 private inner class Dust(source:Bitmap,private val top:Float){
  val start=frameTime()
  private val w=source.width;private val h=source.height
  private val cell=max(2,(u*1.05f).roundToInt())
  private val pixels=IntArray(w*h).also{source.getPixels(it,0,w,0,0,w,h)}
  private val rest=source
  private val blank=IntArray(cell*cell)
  private val palette=intArrayOf(inkColor,-1,0xffe5712c.toInt(),0xff0c8fd6.toInt(),0xff17a05a.toInt())
  private val n:Int
  private val px:FloatArray;private val py:FloatArray;private val wait:FloatArray;private val life:FloatArray
  private val vx:FloatArray;private val vy:FloatArray;private val turn:FloatArray;private val alpha:FloatArray
  private val tone:ByteArray;private val away:BooleanArray
  private val slot:ByteArray
  private val at=FloatArray(2);private val points:FloatArray
  private val count=IntArray(palette.size*8+1)
  private val dot=Paint().apply{strokeCap=Paint.Cap.SQUARE}
  private val rx:FloatArray;private val ry:FloatArray
  init{
   val found=ArrayList<Int>(8000)
   for(y in 0 until h-cell step cell)for(x in 0 until w-cell step cell){
    // Lấy điểm đậm nhất trong ô để nét chữ không bị mất.
    var best=y*w+x
    for(j in 0 until cell)for(i in 0 until cell){val k=(y+j)*w+x+i;if(weight(pixels[k])>weight(pixels[best]))best=k}
    if(pixels[best] ushr 24>16)found.add(best)
   }
   n=found.size
   px=FloatArray(n);py=FloatArray(n);wait=FloatArray(n);life=FloatArray(n);vx=FloatArray(n);vy=FloatArray(n);turn=FloatArray(n);alpha=FloatArray(n)
   tone=ByteArray(n);away=BooleanArray(n);slot=ByteArray(n);points=FloatArray(n*2);rx=FloatArray(n);ry=FloatArray(n)
   val r=java.util.Random()
   for(i in 0 until n){
    val k=found[i];val x=k%w;val y=k/w;val color=pixels[k]
    px[i]=(x/cell*cell).toFloat();py[i]=(y/cell*cell).toFloat()
    wait[i]=x.toFloat()/w*.42f+r.nextFloat()*.16f;life[i]=.5f+r.nextFloat()*.55f
    vx[i]=(14+r.nextFloat()*46)*u;vy[i]=-(18+r.nextFloat()*74)*u;turn[i]=r.nextFloat()*6.3f
    alpha[i]=(color ushr 24)/255f
    var near=0;var gapTo=Int.MAX_VALUE
    for(t in palette.indices){val d=abs((color shr 16 and 255)-(palette[t] shr 16 and 255))+abs((color shr 8 and 255)-(palette[t] shr 8 and 255))+abs((color and 255)-(palette[t] and 255));if(d<gapTo){gapTo=d;near=t}}
    tone[i]=near.toByte()
   }
  }
  private fun weight(c:Int):Int{
   // Trên nền sáng chữ tối nặng hơn nền viên thuốc, trên nền tối thì chỉ cần độ đậm.
   val a=c ushr 24
   return if(dark)a else a*(1024-((c shr 16 and 255)+(c shr 8 and 255)+(c and 255)))
  }
  fun draw(c:Canvas,t:Float):Boolean{
   var alive=0;var erased=false
   count.fill(0)
   for(i in 0 until n){
    slot[i]=-1
    val q=(t-wait[i])/life[i]
    if(q<=0f){alive++;continue}
    if(!away[i]){away[i]=true;erased=true;val x=px[i].toInt();val y=py[i].toInt();for(j in 0 until cell)java.util.Arrays.fill(pixels,(y+j)*w+x,(y+j)*w+x+cell,0)}
    if(q>=1f)continue
    alive++
    val s=q*life[i];val e=q*q
    rx[i]=px[i]+vx[i]*s*(.3f+q)+sin(turn[i]+py[i]*.02f+s*5)*9*u*e
    ry[i]=top+py[i]+vy[i]*s*(.25f+q)+cos(turn[i]+px[i]*.018f+s*4)*7*u*e
    val a=alpha[i]*(1-q).pow(1.3f)
    val level=(a*8).toInt().coerceIn(0,7)
    slot[i]=(tone[i]*8+level).toByte();count[slot[i]+1]++
   }
   if(erased)rest.setPixels(pixels,0,w,0,0,w,h)
   if(t<.62f)c.drawBitmap(rest,0f,top,null)
   for(i in 1 until count.size)count[i]+=count[i-1]
   val pos=count.copyOf()
   for(i in 0 until n){val k=slot[i].toInt();if(k<0)continue;val o=pos[k]++*2;points[o]=rx[i]+cell/2f;points[o+1]=ry[i]+cell/2f}
   dot.strokeWidth=cell*.92f
   for(k in 0 until count.size-1){
    val size=count[k+1]-count[k];if(size==0)continue
    dot.color=palette[k/8];dot.alpha=(255*(k%8+.6f)/8).toInt()
    c.drawPoints(points,count[k]*2,size*2,dot)
   }
   return alive>0
  }
 }
 private var dust:Dust?=null
 private fun vanish(){
  if(!open || words)return
  if(!animated() || width==0){open=false;settle();close();return}
  held=null
  val picture=runCatching{Bitmap.createBitmap(width,tall.toInt(),Bitmap.Config.ARGB_8888).also{b->
   val c=Canvas(b)
   c.clipRect(sideL,0f,sideL+viewW,tall)
   for(p in pills)if(!p.gone){p.x.jump(p.tx);p.w.jump(p.tw);p.size.jump(1f);p.y.jump(0f);pill(c,p,0f)}
  }}.getOrNull()
  open=false
  if(picture==null){sliding=true}else dust=Dust(picture,sky)
  pills.clear();scroll=0f;speed=0f
  wake();close()
 }

 // ----- Chạm -----
 private var target:Pill?=null
 private var pressX=false
 private var panning=false
 private var mode=0
 private var x0=0f
 private var y0=0f
 private var from=0f
 private var tracker:VelocityTracker?=null
 private val longPress=Runnable{
  target?.let{held=it;it.press=false;mode=3;arrange();wake()}
 }
 @android.annotation.SuppressLint("ClickableViewAccessibility")
 override fun onTouchEvent(e:MotionEvent):Boolean{
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{
    if(!open || e.y<sky)return false
    x0=e.x;y0=e.y;mode=0;speed=0f;tracker=VelocityTracker.obtain().also{it.addMovement(e)}
    if(!words && e.x>width-sideR-tail){pressX=true;wake();return true}
    from=scroll;panning=true
    target=pills.firstOrNull{!it.gone && e.x>=it.x.x-scroll-gap/2 && e.x<it.x.x-scroll+it.w.x+gap/2}?.also{it.press=true;it.drag=true}
    if(!words)postDelayed(longPress,hold);wake()
   }
   MotionEvent.ACTION_MOVE->{
    tracker?.addMovement(e)
    if(pressX)return true
    val dx=e.x-x0;val dy=e.y-y0
    if(mode==0){
     if(abs(dx)>8*u && abs(dx)>abs(dy)){mode=1;target?.press=false;x0=e.x;removeCallbacks(longPress)}
     else if(dy< -9*u && target!=null && !words){mode=2;removeCallbacks(longPress)}
    }
    if(mode==1){val s=from-(e.x-x0);scroll=if(s<0)s*.35f else if(s>far)far+(s-far)*.35f else s;wake()}
    else if(mode==2){target?.y?.jump(min(0f,dy));wake()}
   }
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
    val done=e.actionMasked==MotionEvent.ACTION_UP
    removeCallbacks(longPress)
    if(pressX){pressX=false;wake();if(done && e.x>width-sideR-tail-8*u && e.y>sky-12*u){performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);vanish()}}
    val p=target
    target=null;panning=false
    if(mode==1)tracker?.let{it.computeCurrentVelocity(1000);speed=-it.xVelocity}
    tracker?.recycle();tracker=null
    if(p!=null){
     p.press=false;p.drag=false
     // Vuốt nhanh có thể không kịp báo điểm giữa đường, nên xét cả chỗ nhấc tay.
     val lift=e.y-y0
     if(done && !words && mode==0 && lift< -9*u && -lift>abs(e.x-x0))mode=2
     if(done && mode==2 && min(p.y.x,lift)< -18*u){p.gone=true;arrange();remove(p.clip)}
     else if(done && mode==0 && !p.gone && paste(p.clip)){p.size.v=3.2f}
    }
    if(held!=null){held=null;arrange()}
    wake()
   }
  }
  return true
 }
}
