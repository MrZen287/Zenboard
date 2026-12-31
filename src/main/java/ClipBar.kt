package vn.labansung

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

/** Một nội dung trên thanh dán. [label] là chữ hiện trên viên thuốc, [text] là thứ được dán. */
class Clip(val text:String,val label:String,val kind:Kind,val time:Long){
 /** WORD là từ gợi ý khi đang gõ, ICON là emoji hợp với từ vừa gõ, TONE là nút thêm dấu cả câu, ADDRESS là địa chỉ đã học; không phải nội dung đã sao chép. */
 enum class Kind{TEXT,CODE,LINK,PHONE,EMAIL,WORD,ICON,TONE,ADDRESS}
 val hint get()=kind>=Kind.WORD
 /** Có nút bên trái chữ: gọi số này hoặc soạn thư tới địa chỉ này. */
 val acts get()=kind==Kind.PHONE || kind==Kind.EMAIL
}

/**
 * Thanh dán nằm trong vùng trong suốt phía trên bàn phím: trượt lên từ sau hàng phím, mỗi nội dung là một viên thuốc
 * tự co kéo, kéo ngang để xem thêm. Bấm nút đóng thì chữ tan thành bụi rồi thanh mới trượt xuống.
 *
 * Cửa sổ bàn phím giữ nguyên chiều cao nên không phải dựng lại từng khung hình; [resize] báo khi ứng dụng cần
 * chừa hoặc trả lại chỗ cho thanh.
 */
class ClipBar(ctx:Context,private val paste:(Clip)->Boolean,private val remove:(Clip)->Unit,private val translate:()->Unit,private val tuck:()->Unit,private val act:(Clip)->Unit,
 private val canTranslate:()->Boolean,private val resize:()->Unit,private val whole:()->Unit):View(ctx){
 private val u=resources.displayMetrics.density
 private val tall=46*u
 private val sky=112*u
 private val pillTop=6*u
 private val pillH=34*u
 private val gap=6*u
 /** Đang bày các đoạn đã sao chép, không phải từ gợi ý. */
 val clipping get()=open && !words
 /** Ngón tay đang kéo cả thanh xuống. */
 private var tug=false
 init{lively(this)}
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
 private val sink=Spring(0f)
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
 val space get()=if(open || sliding)tall.toInt() else 0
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
 private fun hue(k:Clip.Kind)=when(k){Clip.Kind.CODE->0xffe5712c.toInt();Clip.Kind.LINK->0xff0c8fd6.toInt();Clip.Kind.PHONE->0xff17a05a.toInt();Clip.Kind.EMAIL->0xff2f6bff.toInt();else->inkColor}
 private val big=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=21*u}
 private fun paintOf(c:Clip)=if(c.kind==Clip.Kind.CODE)bold else if(c.kind==Clip.Kind.ICON)big else ink
 private fun animated()=motion && isAttachedToWindow && android.animation.ValueAnimator.areAnimatorsEnabled()
 /** Mép trái của phần kéo ngang được. Bên trái nó là biểu tượng bộ nhớ tạm đứng yên. */
 private val head get()=sideL+(if(words || !canTranslate())0f else 42*u)
 private val viewW get()=width-head-sideR-tail

 fun style(night:Boolean,color:Int,effects:Boolean,l:Int,r:Int){
  dark=night;barColor=color;motion=effects;sideL=l.toFloat();sideR=r.toFloat();arrange();invalidate()
 }
 override fun onMeasure(w:Int,h:Int)=setMeasuredDimension(MeasureSpec.getSize(w),(sky+tall).toInt())
 override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int){arrange();if(!animated())rest()}

 /** Hiện các nội dung theo thứ tự mới nhất trước. Danh sách rỗng thì trượt xuống. */
 fun show(clips:List<Clip>,typing:Boolean=false,forced:Boolean=false){
  if(clips.isEmpty() && !typing && !forced){hide();return}
  if(typing && open && words && pills.filter{!it.gone}.map{it.clip.text to it.clip.time}==clips.map{it.text to it.time})return
  if(words!=typing){words=typing;held=null;target=null}
  val was=open || rise.x>.02f
  if(!open){
   open=true;sliding=false
   if(!was){pills.clear();scroll=0f;speed=0f}
   resize()
  }
  val fresh=pills.firstOrNull{!it.gone}?.clip?.text!=clips.firstOrNull()?.text
  val old=pills.filter{!it.gone}
  val live=clips.map{c->
   old.firstOrNull{it.clip.text==c.text}?.also{it.clip=c}?:Pill(c,ceil(paintOf(c).measureText(c.label))+23*u+(if(c.kind==Clip.Kind.TEXT || c.hint)0f else if(c.acts)25*u else 21*u)).also{
    it.x.jump(head+7*u);it.w.jump(pillH)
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
 fun drop(){if(open || sliding){open=false;settle()}}
 private fun settle(){
  open=false;sliding=false;tug=false;rise.jump(0f);pills.clear();scroll=0f;speed=0f;last=0L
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
   // Hạ dần mức trần cho tới khi vừa chỗ: viên dài nhường trước, mã xác thực và số điện thoại luôn đủ số.
   fun cap(i:Int,m:Float)=if(front[i].clip.kind==Clip.Kind.CODE || front[i].clip.kind==Clip.Kind.PHONE)want[i] else min(want[i],m)
   var lo=0f;var hi=want.max()
   repeat(20){val m=(lo+hi)/2;var s=0f;for(i in want.indices)s+=cap(i,m);if(s>room)hi=m else lo=m}
   lo=max(lo,82*u)
   for(i in want.indices)want[i]=cap(i,lo)
   top=max(100*u,lo)
  }else if(front.size>1){
   val more=min(18*u,(room-want.sum())/front.size)
   for(i in want.indices)want[i]+=more
  }else want[0]=min(want[0],view)
  var x=head+7*u
  all.forEachIndexed{i,p->
   p.tw=when{i<4->want[i];p===h->min(p.natural,view-60*u);p.clip.kind==Clip.Kind.CODE->p.natural;else->min(p.natural,top)}
   p.tx=x;x+=p.tw+gap
  }
  far=max(0f,x-gap+9*u-(head+viewW))
 }

 // ----- Vẽ -----
 override fun onDraw(c:Canvas){
  if(!open && !sliding)return
  val now=frameTime()
  val dt=frameStep(last,now)
  last=now
  val busy=step(dt)
  val base=sky+tall*(1-rise.x)
  fill.color=barColor;c.drawRect(0f,base,width.toFloat(),height.toFloat(),fill)
  strip(c,base)
  if(!words)button(c,base)
  if(!words)board(c,base)
  if(sliding && rise.x==0f)post{if(sliding && !open)settle()}
  if(busy || sliding)wake() else if(open)last=0L
 }
 private fun step(dt:Float):Boolean{
  var busy=false
  fun go(s:Spring,to:Float,speed:Float){if(s.x!=to || s.v!=0f){s.step(to,speed,dt);if(s.x!=to || s.v!=0f)busy=true}}
  if(!tug)go(rise,if(open)1f else 0f,if(open)19f else 17f)
  go(cross,if(pressX)1f else 0f,22f)
  go(sink,if(pressB)1f else 0f,22f)
  val each=pills.iterator()
  while(each.hasNext()){
   val p=each.next()
   if(p.gone){
    if(p.clip.hint)go(p.show,0f,45f) else{go(p.show,0f,24f);go(p.y,-46*u,20f)}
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
  val r=head+viewW
  // Chỉ cần lớp vẽ phụ để làm mờ mép khi có viên chạm tới mép. Bình thường thì vẽ thẳng cho nhẹ.
  if(scroll<=u && pills.all{it.x.x-scroll+max(20*u,it.w.x)<=r-16*u}){
   c.save();c.clipRect(head,base,r,base+tall);for(p in pills)pill(c,p,base);c.restore();return
  }
  val save=c.saveLayer(head,base,r,base+tall,null)
  for(p in pills)pill(c,p,base)
  // Mờ dần ở mép còn nội dung.
  edge(c,r-16*u,r,base,false)
  if(scroll>u)edge(c,head,head+16*u,base,true)
  c.restoreToCount(save)
 }
 private fun edge(c:Canvas,a:Float,b:Float,base:Float,flip:Boolean){
  move.setScale(if(flip)a-b else b-a,1f);move.postTranslate(if(flip)b else a,0f)
  fade.setLocalMatrix(move);mask.shader=fade
  c.drawRect(a,base,b,base+tall,mask)
 }
 private fun pill(c:Canvas,p:Pill,base:Float){
  val x=p.x.x-scroll;val w=max(20*u,p.w.x)
  if(x>head+viewW || x+w<head)return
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
  if(p.clip.acts){
   val down=if(p===target && acting)1f else 0f
   fill.color=hue(p.clip.kind);fill.alpha=(255*a*(1f-.25f*down)).toInt()
   c.drawCircle(17*u,pillH/2,(13f-down)*u,fill)
   icon(c,p.clip.kind,9.5f*u,pillH/2-7.5f*u,a,-1);tx=36*u
  }else if(p.clip.kind!=Clip.Kind.TEXT && !p.clip.hint && (!cut || p.clip.kind==Clip.Kind.CODE)){
   icon(c,p.clip.kind,tx,pillH/2-7.5f*u,a);tx+=21*u
  }
  val t=paintOf(p.clip)
  if(p.clip.kind==Clip.Kind.ICON)tx=max(0f,(w-t.measureText(p.clip.label))/2)
  // Từ sửa lỗi đứng đầu và có màu nhấn.
  t.color=if(p.clip.hint && p.clip.time==1L)accent else inkColor;t.alpha=(255*a).toInt()
  if(cut){
   val s=LinearGradient(w-30*u,0f,w-7*u,0f,inkColor,inkColor and 0xffffff,Shader.TileMode.CLAMP);t.shader=s
  }
  c.drawText(p.clip.label,tx,pillH/2-(t.ascent()+t.descent())/2,t)
  t.shader=null
  c.restore()
 }
 private fun icon(c:Canvas,k:Clip.Kind,x:Float,y:Float,a:Float,color:Int=hue(k)){
  c.save();c.translate(x,y);c.scale(15*u/24,15*u/24)
  line.strokeWidth=2.1f;line.color=color;line.alpha=(255*a).toInt()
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
   Clip.Kind.EMAIL->{
    c.drawRoundRect(3f,5f,21f,19f,2.5f,2.5f,line)
    shape.moveTo(4f,7f);shape.lineTo(12f,13f);shape.lineTo(20f,7f)
   }
   else->{
    shape.moveTo(6f,3f);shape.lineTo(9f,3f);shape.lineTo(11f,8f);shape.lineTo(8.5f,9.5f);shape.cubicTo(9.7f,12.3f,11.7f,14.3f,14.5f,15.5f)
    shape.lineTo(16f,13f);shape.lineTo(21f,15f);shape.lineTo(21f,18f);shape.cubicTo(21f,19.7f,19.7f,21f,18f,21f)
    shape.cubicTo(9.7f,20.5f,3.5f,14.3f,3f,6f);shape.cubicTo(3f,4.3f,4.3f,3f,6f,3f)
   }
  }
  c.drawPath(shape,line);c.restore()
 }
 /** Biểu tượng bộ nhớ tạm ở mép phải, không trôi theo các viên. Chạm thì mở bảng đầy đủ. */
 private fun board(c:Canvas,base:Float){
  val x=width-sideR-tail/2;val y=base+tall/2;val k=u*(1f-.1f*sink.x)
  if(sink.x>.01f){fill.color=inkColor;fill.alpha=(24*sink.x).toInt();c.drawCircle(x,y,17*u,fill)}
  c.save();c.translate(x-10*k,y-10*k);c.scale(20*k/24,20*k/24)
  line.strokeWidth=1.8f;line.color=inkColor
  shape.reset();shape.moveTo(8f,5f);shape.lineTo(7.5f,5f);shape.quadTo(5.5f,5f,5.5f,7f);shape.lineTo(5.5f,18.5f);shape.quadTo(5.5f,20.5f,7.5f,20.5f)
  shape.lineTo(16.5f,20.5f);shape.quadTo(18.5f,20.5f,18.5f,18.5f);shape.lineTo(18.5f,7f);shape.quadTo(18.5f,5f,16.5f,5f);shape.lineTo(16f,5f)
  shape.addRoundRect(8f,3f,16f,7.2f,1.4f,1.4f,Path.Direction.CW)
  shape.moveTo(9f,12f);shape.lineTo(15f,12f);shape.moveTo(9f,16f);shape.lineTo(13f,16f)
  c.drawPath(shape,line);c.restore()
 }
 private fun button(c:Canvas,base:Float){
  if(!canTranslate())return
  val x=sideL+22*u;val y=base+tall/2;val k=.82f*u*(1f-.1f*cross.x)
  c.save();c.translate(x-12*k,y-12*k);c.scale(k,k)
  line.strokeWidth=1.65f;line.color=if(pressX)accent else inkColor
  shape.reset();shape.moveTo(2f,5f);shape.lineTo(15f,5f);shape.moveTo(8f,2f);shape.lineTo(8f,5f)
  shape.moveTo(12f,5f);shape.quadTo(10f,12f,3f,16f);shape.moveTo(5f,8f);shape.quadTo(7f,12f,11f,15f)
  shape.moveTo(12f,21f);shape.lineTo(17f,9f);shape.lineTo(22f,21f);shape.moveTo(14f,17f);shape.lineTo(20f,17f)
  c.drawPath(shape,line);c.restore()
 }
 /** Chỗ của viên [clip] trên màn hình và hình của nó, để hiệu ứng thần đèn hút đi. */
 fun spot(clip:Clip):RectF?{
  val p=pills.firstOrNull{it.clip===clip && !it.gone}?:return null
  if(!animated())return null
  val at=IntArray(2);getLocationOnScreen(at)
  val x=at[0]+p.x.x-scroll;val y=at[1]+sky+pillTop
  return RectF(x,y,x+max(20*u,p.w.x),y+pillH)
 }
 fun picture(clip:Clip):Bitmap?{
  val p=pills.firstOrNull{it.clip===clip}?:return null
  p.size.jump(1f);p.y.jump(0f)
  val w=max(20*u,p.w.x)
  return runCatching{Bitmap.createBitmap(ceil(w).toInt(),ceil(pillH).toInt(),Bitmap.Config.ARGB_8888).also{b->
   val c=Canvas(b)
   // Nền đặc hơi ngả màu nhấn để hình nổi trên ô nhập trắng lẫn tối.
   fill.color=if(dark)0xff31486e.toInt() else 0xff9dbcff.toInt()
   c.drawRoundRect(0f,0f,w,pillH,pillH/2,pillH/2,fill)
   c.translate(-(p.x.x-scroll),-pillTop);pill(c,p,0f)
  }}.getOrNull()
 }
 // ----- Chạm -----
 private var target:Pill?=null
 private var pressX=false
 private var pressB=false
 /** Đang chạm vào nút gọi hoặc soạn thư ở đầu viên. */
 private var acting=false
 private var panning=false
 private var mode=0
 private var x0=0f
 private var y0=0f
 private var from=0f
 private var tracker:VelocityTracker?=null
 private val longPress=Runnable{
  target?.let{held=it;it.press=false;mode=3;arrange();wake()}
 }
 /** [x] nằm trên nút tròn ở đầu viên. */
 private fun onIcon(p:Pill,x:Float)=p.clip.acts && x-(p.x.x-scroll) in 0f..32*u
 @android.annotation.SuppressLint("ClickableViewAccessibility")
 override fun onTouchEvent(e:MotionEvent):Boolean{
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{
    if(!open || e.y<sky)return false
    x0=e.x;y0=e.y;mode=0;speed=0f;tracker=VelocityTracker.obtain().also{it.addMovement(e)}
    if(!words && canTranslate() && e.x>=sideL && e.x<head){pressX=true;wake();return true}
    if(!words && e.x>width-sideR-tail && e.x<=width-sideR){pressB=true;wake();return true}
    from=scroll;panning=true
    target=pills.firstOrNull{!it.gone && e.x>=it.x.x-scroll-gap/2 && e.x<it.x.x-scroll+it.w.x+gap/2}?.also{it.press=true;it.drag=true}
    acting=target?.let{onIcon(it,e.x)}==true
    if(!words)postDelayed(longPress,hold);wake()
   }
   MotionEvent.ACTION_MOVE->{
    tracker?.addMovement(e)
    if(pressX || pressB)return true
    val dx=e.x-x0;val dy=e.y-y0
    if(mode==0){
     if(abs(dx)>8*u && abs(dx)>abs(dy)){mode=1;target?.press=false;x0=e.x;removeCallbacks(longPress)}
     else if(dy< -9*u && target!=null && !words){mode=2;removeCallbacks(longPress)}
     else if(dy>9*u && dy>abs(dx) && !words){mode=4;tug=true;y0+=9*u;target?.press=false;removeCallbacks(longPress)}
    }
    if(mode==1){val s=from-(e.x-x0);scroll=if(s<0)s*.35f else if(s>far)far+(s-far)*.35f else s;wake()}
    else if(mode==2){target?.y?.jump(min(0f,dy));wake()}
    else if(mode==4){rise.jump((1f-(e.y-y0)/tall).coerceIn(0f,1f));wake()}
   }
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
    val done=e.actionMasked==MotionEvent.ACTION_UP
    removeCallbacks(longPress)
    if(pressX || pressB){
     val translation=pressX
     pressX=false;pressB=false;wake();tracker?.recycle();tracker=null
     if(done && e.y-y0>18*u)tuck()
     else if(done && e.y>sky-12*u && (if(translation)e.x<head+8*u else e.x>width-sideR-tail-8*u)){
      performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
      if(translation)translate() else whole()
     }
     return true
    }
    val p=target
    target=null;panning=false
    if(tug){
     tug=false
     val v=tracker?.run{computeCurrentVelocity(1000);yVelocity}?:0f
     if(done && (rise.x<.65f || v>260*u)){rise.v=min(0f,-v/tall);tuck()}
    }
    if(mode==1)tracker?.let{it.computeCurrentVelocity(1000);speed=-it.xVelocity}
    tracker?.recycle();tracker=null
    if(p!=null){
     p.press=false;p.drag=false
     // Vuốt nhanh có thể không kịp báo điểm giữa đường, nên xét cả chỗ nhấc tay.
     val lift=e.y-y0
     if(done && !words && mode==0 && lift< -9*u && -lift>abs(e.x-x0))mode=2
     if(done && mode==2 && min(p.y.x,lift)< -18*u){p.gone=true;arrange();remove(p.clip)}
     // Lướt nhanh không phải là bấm: gọi điện là gọi ngay nên phải nhấc tay đúng trên nút.
     else if(done && mode==0 && !words && max(abs(lift),abs(e.x-x0))>9*u){if(lift>abs(e.x-x0))tuck()}
     else if(done && mode==0 && !p.gone && acting){if(held==null && onIcon(p,e.x))act(p.clip)}
     else if(done && mode==0 && !p.gone && paste(p.clip)){p.size.v=3.2f}
    }
    acting=false
    if(held!=null){held=null;arrange()}
    wake()
   }
  }
  return true
 }
}
