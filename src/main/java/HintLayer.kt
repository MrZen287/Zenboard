package vn.labansung

import android.graphics.*
import android.view.*
import kotlin.math.*

/**
 * Lớp vẽ mọi từ gợi ý phía trên bàn phím. Một từ là một vật thể duy nhất: trồi lên từ phím, trượt sang phím
 * khác khi gõ tiếp, dính theo ngón tay khi vuốt lên, bật nhẹ khi đủ ngưỡng chọn. Được chọn thì giao cho
 * [WordFlight] bay thẳng lên. Không nhận chạm và không bắt các phím vẽ lại.
 */
class HintLayer(private val board:ViewGroup):View(board.context){
 private val u=resources.displayMetrics.density
 /** Khung bàn phím mà lớp này phủ lên. */
 internal val home:ViewGroup get()=board
 var berry=false
 var split=false
 /** Phần mép trên của phím không vẽ gợi ý lên được, điểm ảnh. */
 var crown=0f
 private fun gap(key:KeyFace):View?{
  if(!split)return null
  val row=key.parent as? ViewGroup?:return null
  for(i in 1 until row.childCount-1){
   val v=row.getChildAt(i)
   if(v.tag=="splitGap")return v
  }
  return null
 }
 /** Trên vỏ kim loại, từ nhỏ hơn một chút và nằm sát thanh ngang để không đè lên chữ của phím. */
 private fun labelSize(h:Int)=min(16.875f*u,h*.30f)*(if(crown>0f).86f else 1f)
 var dark=resources.configuration.uiMode and 48==32
  set(value){field=value;invalidate()}
 /** Nơi nhận từ vừa được chọn để bay tiếp. */
 internal var flight:WordFlight?=null
 private class Tag(var word:String,var key:KeyFace){
  val x=Spring(0f);val y=Spring(0f)
  val show=Spring(0f);val lift=Spring(0f);val arm=Spring(0f)
  /** Khoảng còn lệch với ngón tay lúc vừa bắt được từ, tắt dần để từ không nhảy. */
  val offX=Spring(0f);val offY=Spring(0f)
  var minX=0f;var maxX=0f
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
 private val text=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
 private val rect=Rect()
 private val calm get()=if(berry)0xffd1cec4.toInt() else if(dark)0xffbbdeff.toInt() else 0xff144478.toInt()
 private val ready get()=if(berry)Color.WHITE else if(dark)0xff6cb6ff.toInt() else 0xff0a63e6.toInt()

 init{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  board.overlay.add(this);lively(this)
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
  val cx=row.left+key.left+key.width*(.5f+key.lean)
  var left=max(2*u,cx-57*u);var right=min(board.width-2*u,cx+57*u)
  gap(key)?.let{if(key.left<it.left)right=min(right,(row.left+it.left).toFloat()) else left=max(left,(row.left+it.right).toFloat())}
  for(k in keys)if(k!==key && k.parent===key.parent){
   val middle=(row.left+k.left+k.width/2f+cx)/2
   if(middle<cx)left=max(left,middle) else right=min(right,middle)
  }
  text.textSize=labelSize(key.height)
  return text.measureText(phrase)*.86f<=right-left-3*u
 }
 private fun place(jump:Boolean){
  for(t in tags){
   if(t.leaving || t.key.width==0 || t.key.parent==null || !t.key.isAttachedToWindow)continue
   rectOf(t.key)
   val space=t.key.tag=="Space"
   val size=if(space)minOf(16*u,rect.height()*.36f) else labelSize(rect.height())
   if(size!=t.size){t.size=size;t.sprite=null}
   val cx=rect.exactCenterX()+rect.width()*t.key.lean
   var left=max(2*u,cx-57*u);var right=min(board.width-2*u,cx+57*u)
   if(space){left=rect.left+10*u;right=rect.right-10*u}
   else for((k,_) in items){
    if(k===t.key || k.parent!==t.key.parent)continue
    val middle=(k.left+k.width/2f+(t.key.left+t.key.width/2f))/2+(t.key.parent as View).left
    if(middle<cx)left=max(left,middle+1.5f*u) else right=min(right,middle-1.5f*u)
   }
   t.minX=0f;t.maxX=board.width.toFloat()
   gap(t.key)?.let{
    val origin=rect.left-t.key.left
    if(t.key.left<it.left)t.maxX=(origin+it.left).toFloat() else t.minX=(origin+it.right).toFloat()
    right=min(right,t.maxX);left=max(left,t.minX)
   }
   t.room=max(1f,right-left)
   text.textSize=t.size
   val half=min(text.measureText(t.word),t.room)/2
   val first=t.homeY.isNaN()
   t.homeX=cx.coerceIn(left+half,max(left+half,right-half))
   t.homeY=if(space)rect.exactCenterY()+crown*.31f else if(crown>0f)rect.top+crown*.55f+t.size*.42f else rect.top+t.size/2+u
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
 fun release(key:View,accepted:Boolean,speed:Float){
  val t=of(key)?:return
  if(armedTag===t)armedTag=null
  if(accepted && animated() && !t.homeY.isNaN()){
   flight?.launch(picture(t),this,seat(t),t.y.x,scaleOf(t),toneOf(t),dark,opacity(t,t.show.x.coerceIn(0f,1f)),t.lift.x.coerceIn(0f,1f),speed)
   tags.remove(t)
  }
  t.held=false;t.progress=0f
  invalidate()
 }
 /** Nằm yên thì thu cho vừa chỗ trống, nhấc lên thì trở về đủ cỡ. */
 private fun scaleOf(t:Tag):Float{
  text.textSize=t.size
  val fit=min(1f,t.room/max(1f,text.measureText(t.word)))
  val lift=t.lift.x.coerceIn(0f,1f)
  val wanted=(fit+(1.27f-fit)*lift+.07f*t.arm.x)*(if(t.leaving)1f else .84f+.16f*t.show.x)*(1-.05f*focus.x*(1-lift))
  return if(split)min(wanted,max(1f,t.maxX-t.minX-4*u)/max(1f,text.measureText(t.word))) else wanted
 }
 /** Chỗ đứng ngang, giữ cho từ đang phóng to không tràn khỏi mép. */
 private fun seat(t:Tag):Float{
  val lift=t.lift.x.coerceIn(0f,1f)
  if(lift==0f && !split)return t.x.x
  text.textSize=t.size
  val half=(text.measureText(t.word)/2+8*u)*scaleOf(t)
  if(split){
   val mid=(t.minX+t.maxX)/2
   return t.x.x.coerceIn(min(t.minX+half,mid),max(t.maxX-half,mid))
  }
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
   t.arm.step(if(armedTag===t)1f else 0f,32f,dt)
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
 private fun opacity(t:Tag,show:Float)=show*(1-.6f*focus.x.coerceIn(0f,1f)*(1-t.lift.x.coerceIn(0f,1f)))
 private fun draw(c:Canvas,t:Tag,show:Float){
  val lift=t.lift.x.coerceIn(0f,1f)
  val alpha=opacity(t,show)
  if(alpha<=.01f)return
  val scale=scaleOf(t)
  c.save();c.translate(seat(t),t.y.x);c.scale(scale,scale)
  if(lift>0f){
   // Không có nền: chữ nổi lên nhờ viền màu bàn phím và bóng mềm, đủ ngưỡng thì đậm màu nhấn.
   picture(t).draw(c,toneOf(t),alpha,dark,min(1f,.5f+lift),lift)
  }else{
   text.textSize=t.size
   val g=if(dark)0 else 255
   if(shadow)text.setShadowLayer(if(berry)3*u else 2*u,0f,1f,Color.argb((254*alpha*alpha).toInt(),g,g,g)) else text.clearShadowLayer()
   text.color=calm;text.alpha=(255*alpha).toInt()
   c.drawText(t.word,0f,-(text.ascent()+text.descent())/2,text)
  }
  c.restore()
 }
}

/** A small cached overlay follows the original word. Only its transform and opacity change. */
class WordFlight(private val host:ViewGroup){
 private val u=host.resources.displayMetrics.density
 private val active=mutableSetOf<android.animation.ValueAnimator>()
 private val rect=Rect()
 fun clear(){active.toList().forEach{it.cancel()}}
 internal fun launch(sprite:Sprite,from:HintLayer,x:Float,y:Float,size:Float,tone:Int,dark:Boolean,opacity:Float,lift:Float,speed:Float){
  if(opacity<=0f || size<=0f || !host.isAttachedToWindow)return
  rect.setEmpty()
  host.offsetDescendantRectToMyCoords(from.home,rect)
  val cx=x+rect.left
  val cy=y+rect.top
  val halfW=ceil((sprite.wide*.5f+8*u)*size).toInt()
  val halfH=ceil((sprite.size+8*u)*size).toInt()
  val word=object:View(host.context){
   override fun onDraw(c:Canvas){
    c.save()
    c.translate(halfW.toFloat(),halfH.toFloat())
    c.scale(size,size)
    sprite.draw(c,tone,1f,dark,if(lift>0f)min(1f,.5f+lift) else 0f,lift)
    c.restore()
   }
  }
  lively(word)
  word.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  word.layout(0,0,2*halfW,2*halfH)
  word.translationX=cx-halfW
  word.translationY=cy-halfH
  word.alpha=opacity
  if(host.isHardwareAccelerated)word.setLayerType(View.LAYER_TYPE_HARDWARE,null)
  host.overlay.add(word)
  val boost=BerryRules.boost(speed)
  val flight=android.animation.ValueAnimator.ofFloat(0f,1f)
  active.add(flight)
  flight.duration=BerryRules.DURATION_MS.toLong()
  flight.interpolator=null
  flight.addUpdateListener{
   val t=it.animatedFraction
   val q=BerryRules.progress(t,boost)
   word.translationY=BerryRules.flightY(cy-halfH,u,q)
   word.alpha=BerryRules.flightAlpha(opacity,t)
   word.scaleX=BerryRules.scale(q)
   word.scaleY=word.scaleX
  }
  flight.addListener(object:android.animation.AnimatorListenerAdapter(){
   override fun onAnimationEnd(animation:android.animation.Animator){
    host.overlay.remove(word)
    active.remove(flight)
   }
  })
  flight.start()
 }
}
