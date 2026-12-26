package vn.labansung

import android.graphics.*
import android.view.*
import kotlin.math.*

/**
 * Lớp vẽ mọi từ gợi ý phía trên bàn phím. Một từ là một vật thể duy nhất: trồi lên từ phím, trượt sang phím
 * khác khi gõ tiếp, dính theo ngón tay khi vuốt lên, bật nhẹ khi đủ ngưỡng chọn. Được chọn thì giao cho
 * [WordFlight] bay tới chữ đang gõ. Không nhận chạm và không bắt các phím vẽ lại.
 */
class HintLayer(private val board:ViewGroup):View(board.context){
 private val u=resources.displayMetrics.density
 /** Khung bàn phím mà lớp này phủ lên. */
 internal val home:ViewGroup get()=board
 var dark=resources.configuration.uiMode and 48==32
  set(value){field=value;invalidate()}
 /** Nơi nhận từ vừa được chọn để bay tiếp. */
 internal var flight:WordFlight?=null
 private class Tag(var word:String,var key:KeyFace){
  val x=Spring(0f);val y=Spring(0f)
  val show=Spring(0f);val lift=Spring(0f);val arm=Spring(0f)
  /** Khoảng còn lệch với ngón tay lúc vừa bắt được từ, tắt dần để từ không nhảy. */
  val offX=Spring(0f);val offY=Spring(0f)
  var homeX=0f;var homeY=0f;var room=0f;var size=0f
  var wait=0f
  var held=false;var leaving=false
  var dx=0f;var rise=0f;var progress=0f
  var sprite:Sprite?=null
 }
 private val tags=mutableListOf<Tag>()
 private var items=listOf<Pair<KeyFace,String>>()
 private var last=0L
 var shadow=false
 private var moving=true
 private var lastShow=0L
 private var armedTag:Tag?=null
 /** Các từ khác lùi lại khi một từ đang được kéo. */
 private val focus=Spring(0f)
 private val text=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT_BOLD}
 private val rect=Rect()
 private val calm get()=if(dark)0xffbbdeff.toInt() else 0xff144478.toInt()
 private val ready get()=if(dark)0xff6cb6ff.toInt() else 0xff0a63e6.toInt()

 init{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  board.overlay.add(this)
  board.addOnLayoutChangeListener{_,l,t,r,b,_,_,_,_->
   layout(0,0,r-l,b-t)
   place(true)
   wake()
  }
 }
 private fun wake(){postInvalidateOnAnimation()}
 private fun animated()=moving && android.animation.ValueAnimator.areAnimatorsEnabled()

 /** Xóa hết khi dựng lại bàn phím. */
 fun clear(motion:Boolean){moving=motion;tags.clear();items=emptyList();armedTag=null;focus.jump(0f);wake()}

 /** Đặt các gợi ý mới, theo thứ tự ưu tiên. Từ đã có trên màn hình được giữ và trượt tới phím mới. */
 fun show(next:List<Pair<KeyFace,String>>){
  if(next==items && tags.none{it.held || it.leaving})return
  items=next
  val now=android.os.SystemClock.uptimeMillis()
  val hurry=now-lastShow<130
  lastShow=now
  val free=tags.filter{!it.leaving}.toMutableList()
  next.forEachIndexed{i,(key,word)->
   val same=free.firstOrNull{it.key===key && it.word==word}?:free.firstOrNull{it.word.equals(word,true) && !it.held && near(it.key,key)}
   if(same!=null){free.remove(same);same.key=key;if(same.word!=word){same.word=word;same.sprite=null}}
   else tags.add(Tag(word,key).apply{wait=if(hurry)0f else i*.014f;homeY=Float.NaN})
  }
  for(t in free){t.leaving=true;t.held=false;if(armedTag===t)armedTag=null}
  place(false)
  if(!animated()){tags.removeAll{it.leaving};tags.forEach{it.show.jump(1f);it.x.jump(it.homeX);it.y.jump(it.homeY)}}
  wake()
 }
 /** Hai phím đủ gần để từ trượt sang. Xa hơn thì trượt sẽ cắt ngang các từ khác, nên tan ra rồi hiện lại. */
 private fun near(a:KeyFace,b:KeyFace):Boolean{
  if(a===b)return true
  if(a.parent==null || b.parent==null || a.width==0)return false
  fun middle(v:View)=(v.parent as View).left+v.left+v.width/2f
  return abs(middle(a)-middle(b))<max(3.2f*min(a.width,b.width),board.width*.3f)
 }
 private fun rectOf(v:View){v.getDrawingRect(rect);board.offsetDescendantRectToMyCoords(v,rect)}
 /** Cụm [phrase] nằm vừa chỗ trống trên phím mà không phải thu quá nhỏ. [keys] là các phím cùng có gợi ý. */
 fun fits(key:KeyFace,phrase:String,keys:Collection<KeyFace>):Boolean{
  if(key.width==0 || key.parent==null || !key.isAttachedToWindow)return false
  val row=key.parent as View
  val cx=row.left+key.left+key.width/2f
  var left=max(2*u,cx-57*u);var right=min(board.width-2*u,cx+57*u)
  for(k in keys)if(k!==key && k.parent===key.parent){
   val middle=(row.left+k.left+k.width/2f+cx)/2
   if(middle<cx)left=max(left,middle) else right=min(right,middle)
  }
  text.textSize=min(15*u,key.height*.3f)
  return text.measureText(phrase)*.86f<=right-left-3*u
 }
 private fun place(jump:Boolean){
  for(t in tags){
   if(t.leaving || t.key.width==0 || t.key.parent==null || !t.key.isAttachedToWindow)continue
   rectOf(t.key)
   val space=t.key.tag=="Space"
   val size=if(space)minOf(16*u,rect.height()*.36f) else minOf(15*u,rect.height()*.3f)
   if(size!=t.size){t.size=size;t.sprite=null}
   val cx=rect.exactCenterX()
   var left=max(2*u,cx-57*u);var right=min(board.width-2*u,cx+57*u)
   if(space){left=rect.left+10*u;right=rect.right-10*u}
   else for((k,_) in items){
    if(k===t.key || k.parent!==t.key.parent)continue
    val middle=(k.left+k.width/2f+(t.key.left+t.key.width/2f))/2+(t.key.parent as View).left
    if(middle<cx)left=max(left,middle+1.5f*u) else right=min(right,middle-1.5f*u)
   }
   t.room=max(1f,right-left)
   text.textSize=t.size
   val half=min(text.measureText(t.word),t.room)/2
   val first=t.homeY.isNaN()
   t.homeX=cx.coerceIn(left+half,max(left+half,right-half))
   t.homeY=if(space)rect.exactCenterY() else rect.top+t.size/2+u
   if(first){t.x.jump(t.homeX);t.y.jump(t.homeY+7*u)}
   else if(jump && !t.held){t.x.jump(t.homeX);t.y.jump(t.homeY)}
  }
 }
 private fun of(key:View)=tags.firstOrNull{it.key===key && !it.leaving}
 private fun picture(t:Tag)=t.sprite?:Sprite(t.word,t.size,u).also{t.sprite=it}
 /** Ngón tay vừa nhích lên trên phím có gợi ý: dựng sẵn hình của từ, trước khi từ bắt đầu bay theo. */
 fun touch(key:View){if(animated())of(key)?.let{if(!it.homeY.isNaN())picture(it)}}
 private fun reach(rise:Float)=if(rise<80*u)rise else 80*u+(rise-80*u)*.4f
 private fun goalX(t:Tag)=t.homeX+t.dx*.6f
 /** Cao hơn đầu ngón tay một chút để luôn nhìn thấy từ. Không vượt khỏi mép trên bàn phím. */
 private fun goalY(t:Tag)=max(t.size+2*u,t.homeY-reach(t.rise)-14*u*t.progress)
 /** Ngón tay kéo từ trên phím. */
 fun drag(key:View,flick:Flick){
  if(!animated())return
  val t=of(key)?:return
  if(t.homeY.isNaN())return
  if(flick.held){
   t.dx=flick.dx;t.rise=flick.rise;t.progress=flick.progress
   if(!t.held){t.held=true;t.offX.jump(t.x.x-goalX(t));t.offY.jump(t.y.x-goalY(t))}
  }else if(t.held){t.held=false;t.progress=0f}
  armedTag=if(flick.armed)t else if(armedTag===t)null else armedTag
  wake()
 }
 private fun toneOf(t:Tag)=Skin.blend(calm,ready,(.45f*t.progress+.55f*t.arm.x).coerceIn(0f,1f))
 fun release(key:View,accepted:Boolean){
  val t=of(key)?:return
  if(armedTag===t)armedTag=null
  if(accepted && animated() && !t.homeY.isNaN()){
   flight?.launch(picture(t),this,seat(t),t.y.x,scaleOf(t),toneOf(t),ready,dark)
   tags.remove(t)
  }
  t.held=false;t.progress=0f
  wake()
 }
 /** Nằm yên thì thu cho vừa chỗ trống, nhấc lên thì trở về đủ cỡ. */
 private fun scaleOf(t:Tag):Float{
  text.textSize=t.size
  val fit=min(1f,t.room/max(1f,text.measureText(t.word)))
  val lift=t.lift.x.coerceIn(0f,1f)
  return (fit+(1.45f-fit)*lift+.2f*t.arm.x)*(if(t.leaving)1f else .84f+.16f*t.show.x)*(1-.05f*focus.x*(1-lift))
 }
 /** Chỗ đứng ngang, giữ cho từ đang phóng to không tràn khỏi mép. */
 private fun seat(t:Tag):Float{
  val lift=t.lift.x.coerceIn(0f,1f)
  if(lift==0f)return t.x.x
  text.textSize=t.size
  val half=(text.measureText(t.word)/2+8*u)*scaleOf(t)
  return t.x.x.coerceIn(min(half,width/2f),max(width-half,width/2f))*lift+t.x.x*(1-lift)
 }
 override fun onDraw(c:Canvas){
  val now=frameTime()
  val dt=frameStep(last,now)
  last=now
  if(!animated()){for(t in tags)if(!t.homeY.isNaN())draw(c,t,1f);last=0L;return}
  var busy=false
  val grip=tags.any{it.held}
  focus.step(if(grip)1f else 0f,20f,dt)
  if(focus.x!=(if(grip)1f else 0f))busy=true
  val each=tags.iterator()
  while(each.hasNext()){
   val t=each.next()
   if(t.homeY.isNaN())continue
   if(t.wait>0f){t.wait-=dt;busy=true;continue}
   t.show.step(if(t.leaving)0f else 1f,if(t.leaving)48f else 30f,dt)
   t.lift.step(if(t.held)min(1f,.35f+t.progress) else 0f,if(t.held)34f else 22f,dt)
   t.arm.bounce(if(armedTag===t)1f else 0f,if(armedTag===t)30f else 26f,if(armedTag===t).5f else .9f,dt)
   if(t.held){
    // Dính thẳng vào ngón tay, chỉ phần lệch ban đầu là tắt dần, nên không có độ trễ.
    t.offX.step(0f,32f,dt,.3f);t.offY.step(0f,32f,dt,.3f)
    val x=goalX(t)+t.offX.x;val y=goalY(t)+t.offY.x
    if(dt>0f){t.x.v=((x-t.x.x)/dt).coerceIn(-2200*u,2200*u);t.y.v=((y-t.y.x)/dt).coerceIn(-2200*u,2200*u)}
    t.x.x=x;t.y.x=y
    if(t.offX.x!=0f || t.offY.x!=0f)busy=true
   }else{
    t.x.step(t.homeX,24f,dt,.3f)
    if(t.leaving)t.y.step(t.homeY-4*u,24f,dt,.3f) else t.y.bounce(t.homeY,24f,.8f,dt,.3f)
    if(t.x.x!=t.homeX || !t.leaving && t.y.x!=t.homeY)busy=true
   }
   if(t.leaving && t.show.x<.06f){each.remove();continue}
   draw(c,t,t.show.x.coerceIn(0f,1f))
   if(t.leaving || t.show.x!=1f || t.lift.v!=0f || t.arm.x!=(if(armedTag===t)1f else 0f) || t.lift.x!=0f && !t.held)busy=true
  }
  if(busy)wake() else last=0L
 }
 private fun draw(c:Canvas,t:Tag,show:Float){
  val lift=t.lift.x.coerceIn(0f,1f)
  val alpha=show*(1-.6f*focus.x*(1-lift))
  if(alpha<=.01f)return
  val scale=scaleOf(t)
  c.save();c.translate(seat(t),t.y.x);c.scale(scale,scale)
  if(lift>0f){
   // Không có nền: chữ nổi lên nhờ viền màu bàn phím và bóng mềm, đủ ngưỡng thì đậm màu nhấn.
   picture(t).draw(c,toneOf(t),alpha,dark,min(1f,.5f+lift),lift)
  }else{
   text.textSize=t.size
   val g=if(dark)0 else 255
   if(shadow)text.setShadowLayer(2*u,0f,1f,Color.argb((254*alpha*alpha).toInt(),g,g,g)) else text.clearShadowLayer()
   text.color=calm;text.alpha=(255*alpha).toInt()
   c.drawText(t.word,0f,-(text.ascent()+text.descent())/2,text)
  }
  c.restore()
 }
}

/**
 * Từ vừa được chọn bay từ phím tới con trỏ trong ô nhập. Vẽ trên cả vùng trong suốt phía trên bàn phím nên
 * không bị cắt ở mép. Ứng dụng báo được chỗ con trỏ thì từ đáp đúng chỗ đó, không thì bay lên và tan.
 */
class WordFlight(private val host:ViewGroup):View(host.context){
 private class Go(val sprite:Sprite,val x:Float,val y:Float,val size:Float,val from:Int,val to:Int,val dark:Boolean){
  val start=frameTime()
  val tx=Spring(0f);val ty=Spring(0f);val ts=Spring(1f)
  var gx=0f;var gy=0f;var gs=1f
  var landed=false
 }
 private val u=resources.displayMetrics.density
 private val list=ArrayList<Go>(3)
 private var last=0L
 private val rect=Rect()
 private val spot=IntArray(2)
 init{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  host.overlay.add(this)
  host.addOnLayoutChangeListener{_,l,t,r,b,_,_,_,_->layout(0,0,r-l,b-t)}
 }
 fun clear(){if(list.isNotEmpty()){list.clear();invalidate()};last=0L}
 /** [x], [y] là tâm của từ, tính trong khung bàn phím [from]. */
 internal fun launch(sprite:Sprite,from:HintLayer,x:Float,y:Float,size:Float,tone:Int,ready:Int,dark:Boolean){
  val home=from.home
  rect.set(0,0,0,0)
  host.offsetDescendantRectToMyCoords(home,rect)
  if(list.size>=3)list.removeAt(0)
  list.add(Go(sprite,x+rect.left,y+rect.top,size,tone,ready,dark).apply{
   gx=this.x+(host.width/2f-this.x)*.12f;gy=min(this.y-70*u,rect.top-34*u);gs=1.05f
   tx.jump(gx);ty.jump(gy);ts.jump(gs)
  })
  postInvalidateOnAnimation()
 }
 val busy get()=list.isNotEmpty()
 /** Con trỏ vừa được báo: [x] ngang, [top] tới [bottom] dọc, tính theo màn hình. */
 fun aim(x:Float,top:Float,bottom:Float){
  val g=list.lastOrNull()?:return
  if(g.landed || (frameTime()-g.start)/1e9f>LENGTH*.5f)return
  host.getLocationOnScreen(spot)
  val line=(bottom-top).coerceIn(10*u,60*u)
  g.gs=(line*.76f/g.sprite.size).coerceIn(.6f,1.7f)
  // Con trỏ đã nằm sau từ và một dấu cách.
  g.gx=x-spot[0]-(g.sprite.wide/2+g.sprite.size*.28f)*g.gs
  g.gy=(top+bottom)/2-spot[1]
  g.landed=true
  // Ở quá mép trên của cửa sổ thì chỉ bay về hướng đó.
  if(g.gy<8*u){
   val k=((g.y-8*u)/max(1f,g.y-g.gy)).coerceIn(0f,1f)
   g.gx=g.x+(g.gx-g.x)*k;g.gy=8*u;g.gs=g.size+(g.gs-g.size)*k
  }
  postInvalidateOnAnimation()
 }
 private fun soft(x:Float)=x*x*(3-2*x)
 override fun onDraw(c:Canvas){
  if(list.isEmpty()){last=0L;return}
  val now=frameTime()
  val dt=frameStep(last,now)
  last=now
  val each=list.iterator()
  while(each.hasNext()){
   val g=each.next()
   val t=(now-g.start)/1e9f/LENGTH
   if(t>=1f){each.remove();continue}
   g.tx.step(g.gx,34f,dt,.3f);g.ty.step(g.gy,34f,dt,.3f);g.ts.step(g.gs,34f,dt)
   // Hai bóng mờ theo sau tạo vệt bay.
   for(n in 2 downTo 0){
    val q=t-n*.075f
    if(q>0f || n==0)word(c,g,max(0f,q),when(n){0->1f;1->.2f;else->.09f},n==0)
   }
  }
  if(list.isNotEmpty())postInvalidateOnAnimation() else last=0L
 }
 private fun word(c:Canvas,g:Go,t:Float,weight:Float,solid:Boolean){
  val q=1-(1-t).pow(2.6f)
  // Rời phím theo chiều thẳng đứng rồi mới lượn về phía con trỏ.
  val bx=g.x;val by=min(g.y-26*u,(g.y+g.ty.x)/2)
  val x=(1-q)*(1-q)*g.x+2*(1-q)*q*bx+q*q*g.tx.x
  val y=(1-q)*(1-q)*g.y+2*(1-q)*q*by+q*q*g.ty.x
  val s=g.size+(g.ts.x-g.size)*soft(q)
  val out=1-soft(((t-.55f)/.45f).coerceIn(0f,1f))
  val alpha=out*weight*(if(solid)1f else soft((t*5).coerceIn(0f,1f)))
  c.save();c.translate(x,y);c.scale(s,s)
  g.sprite.draw(c,Skin.blend(g.from,g.to,min(1f,t*6)),alpha,g.dark,if(solid)1-soft(q) else 0f,if(solid)(1-q)*.8f else 0f)
  c.restore()
 }
 private companion object{const val LENGTH=.34f}
}
