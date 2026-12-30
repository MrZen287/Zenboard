package vn.labansung

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Thao tác người dùng vừa làm trên bàn phím thật. */
enum class Act{ERASE,RESTORE,DRAG,HINT,CURSOR,SYMBOLS,EMOJI,LETTERS,CLIPS,PASTE,CALL,MATH}

/** Một bước hướng dẫn: ngón tay mẫu đi từ phím theo [dx], [dy] (dp), người dùng làm đúng [act] mới qua bước. [text] là chữ có sẵn trong ô để làm thử. */
class Drill(val act:Act,val title:String,val note:String,val text:String,val dx:Float=0f,val dy:Float=0f)

object CoachPlan{
 /** Bản đã học hoặc đã bấm bỏ qua. Cài bản mới hơn thì hướng dẫn hiện lại một lần. */
 const val KEY="coach"
 /** Bản đang mời và số lần đã mời ở ứng dụng khác. */
 const val ASKED="coachAsked"
 const val MOST=3
 private var code=0
 fun version(ctx:Context):Int{
  if(code==0)code=runCatching{ctx.packageManager.getPackageInfo(ctx.packageName,0).longVersionCode.toInt()}.getOrDefault(1)
  return code
 }
 fun due(ctx:Context)=ctx.prefs().getInt(KEY,0)<version(ctx)
 const val STEP="coachStep"
 /** Chỉ ô gõ thử trong Cài đặt mang dấu này, nên hướng dẫn không bao giờ hiện hay gõ vào ứng dụng khác. */
 const val TAG="vn.labansung.coach"
 private const val LINE="Hôm nay trời đẹp quá "
 private val all=listOf(
  Drill(Act.ERASE,"Vuốt trái để xóa một từ","Đặt ngón tay lên phím chữ rồi kéo sang trái",LINE,-150f),
  Drill(Act.RESTORE,"Vuốt phải để lấy lại","Kéo sang phải, từ vừa xóa trở về",LINE,150f),
  Drill(Act.DRAG,"Kéo phím xóa sang trái","Kéo càng xa thì xóa càng nhiều từ",LINE,-130f),
  Drill(Act.HINT,"Vuốt lên để lấy gợi ý","Vuốt lên ở phím đang có từ phía trên","Hôm nay ",0f,-46f),
  Drill(Act.CURSOR,"Trượt trên phím cách","Con trỏ chạy theo ngón tay",LINE,-110f),
  Drill(Act.SYMBOLS,"Vuốt xuống để mở ký hiệu","Kéo một phím chữ xuống dưới","",0f,66f),
  Drill(Act.EMOJI,"Mở emoji","Vuốt hàng số sang trái","",-170f),
  Drill(Act.LETTERS,"Về lại bàn phím","Vuốt sang phải ở bất kỳ đâu","",170f),
  Drill(Act.CLIPS,"Gọi thanh dán","Vuốt lên từ hàng số, kéo xuống để ẩn","",0f,-60f),
  Drill(Act.PASTE,"Chạm để dán","Đoạn vừa sao chép nằm trên thanh này",""),
  Drill(Act.CALL,"Gọi điện, soạn mail từ thanh dán","Chạm nút tròn trước số hoặc email",""),
  Drill(Act.MATH,"Làm toán ngay khi gõ","Gõ số 4 rồi chạm kết quả vừa hiện ra","25*")
 )
 /** Chỉ dạy những gì đang bật. [swipe] là vuốt trên phím chữ, [hints] là gợi ý hiện trên phím, [bare] là bàn phím không có hàng số. */
 fun steps(swipe:Boolean,hints:Boolean,bare:Boolean,math:Boolean=true)=all.filter{
  when(it.act){Act.ERASE,Act.RESTORE,Act.SYMBOLS->swipe;Act.HINT->hints;Act.CLIPS->!bare;Act.MATH->math;else->true}
 }.map{if(it.act==Act.EMOJI && bare)Drill(it.act,it.title,if(swipe)"Vuốt sang trái từ phím dấu chấm" else "Vuốt hàng phím trên cùng sang trái",it.text,it.dx,it.dy) else if(it.act==Act.MATH && bare)Drill(it.act,it.title,"Chạm kết quả vừa hiện ra phía trên phím","25*4") else it}
}

/**
 * Hướng dẫn chạy ngay trên bàn phím thật: thẻ chữ nằm trên hàng phím, ngón tay mẫu vẽ trên lớp phủ không nhận chạm.
 * [spot] cho chỗ bắt đầu của ngón tay mẫu theo tọa độ của [stage], [enter] chuẩn bị ô nhập cho bước mới, [close] nhận true khi đã học hết.
 */
internal class Coach(private val stage:ViewGroup,private val dark:Boolean,private val steps:List<Drill>,start:Int,private val animate:Boolean,
 private val spot:(Drill)->PointF?,private val enter:(Drill)->Unit,private val moved:(Int)->Unit,private val close:(Boolean)->Unit){
 private val ctx=stage.context
 private val u=ctx.resources.displayMetrics.density
 private val accent=if(dark)0xff68e1ca.toInt() else 0xff006c64.toInt()
 private val paper=if(dark)0xff1d2b2d.toInt() else 0xffffffff.toInt()
 private val glad=if(dark)0xff17402c.toInt() else 0xffd6f3e1.toInt()
 private val ink=if(dark)0xfff2f3f7.toInt() else 0xff12151c.toInt()
 private val soft=if(dark)0xffb4bccb.toInt() else 0xff4f586a.toInt()
 var index=start.coerceIn(0,steps.lastIndex)
  private set
 val step get()=steps[index]
 private var passed=false
 private var over=false
 private var since=0L
 private var lost=0L
 private var won=0L
 private val last=PointF()
 private val tip=Fingertip(u,accent,dark)
 private val title=TextView(ctx).apply{textSize=17f;setTextColor(ink);typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
 private val note=TextView(ctx).apply{textSize=14f;setTextColor(soft);maxLines=2}
 private val dots=object:View(ctx){
  private val p=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onDraw(c:Canvas){
   val gap=4*u;val w=(width-gap*(steps.size-1))/steps.size
   for(i in steps.indices){
    p.color=accent;p.alpha=if(i<index || i==index && passed)255 else if(i==index)150 else 45
    c.drawRoundRect(i*(w+gap),0f,i*(w+gap)+w,height.toFloat(),height/2f,height/2f,p)
   }
  }
 }
 private val cross=object:View(ctx){
  private val p=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onDraw(c:Canvas)=drawClose(c,p,width/2f,height/2f,15*u,dark,if(isPressed)1f else 0f)
  override fun drawableStateChanged(){super.drawableStateChanged();invalidate()}
 }.apply{isClickable=true;contentDescription="Bỏ qua hẳn hướng dẫn";setOnClickListener{finish(false)}}
 /** Số thứ tự của bước, thành dấu ✓ khi làm đúng. */
 private val count=TextView(ctx).apply{
  textSize=17f;gravity=Gravity.CENTER;includeFontPadding=false;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);setTextColor(if(dark)0xff06201c.toInt() else -1)
  background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(Skin.blend(accent,-1,.28f),accent)).apply{cornerRadius=13*u}
  importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }
 /** Chữ của bước mới trượt nhẹ vào từ bên phải. */
 private fun enterCard(){
  if(!animate)return
  for((n,v) in listOf(count,title,note).withIndex()){
   v.animate().cancel();v.alpha=0f;v.translationX=18*u;v.scaleX=1f;v.scaleY=1f
   v.animate().alpha(1f).translationX(0f).setStartDelay(n*45L).setDuration(260).setInterpolator(Look.EASE).start()
  }
 }
 private val card=LinearLayout(ctx).apply{
  gravity=Gravity.CENTER_VERTICAL;setPadding((16*u).toInt(),(10*u).toInt(),(4*u).toInt(),(10*u).toInt())
  addView(count,LinearLayout.LayoutParams((38*u).toInt(),(38*u).toInt()).apply{marginEnd=(13*u).toInt()})
  addView(LinearLayout(ctx).apply{
   orientation=LinearLayout.VERTICAL
   addView(dots,LinearLayout.LayoutParams(-1,(4*u).toInt()).apply{bottomMargin=(8*u).toInt()})
   addView(title);addView(note)
  },LinearLayout.LayoutParams(0,-2,1f))
  addView(cross,LinearLayout.LayoutParams((48*u).toInt(),(48*u).toInt()).apply{marginStart=(6*u).toInt()})
 }
 /** Nằm giữa thanh dán và hàng phím, nên ứng dụng tự chừa chỗ và chạm được nút ×. */
 val view:View=FrameLayout(ctx).apply{
  isClickable=true
  addView(card,FrameLayout.LayoutParams(min(ctx.resources.displayMetrics.widthPixels-(16*u).toInt(),(560*u).toInt()),-1,Gravity.CENTER_HORIZONTAL).apply{topMargin=(6*u).toInt();bottomMargin=(6*u).toInt()})
 }
 val tall=(108*u).toInt()
 private val layer=object:View(ctx){
  private val p=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onDraw(c:Canvas){
   if(over)return
   val now=frameTime()
   if(passed){
    val q=(now-won)/9.5e8f
    if(animate && q<1f){tip.cheer(c,last.x,last.y,q);postInvalidateOnAnimation()}
    return
   }
   val t=(now-since)/1e6f
   if(t<0f){postInvalidateDelayed(60);return}
   val at=spot(step)
   if(at==null){
    // Bàn phím không có chỗ để làm thao tác này, chờ một lúc rồi bỏ qua bước.
    if(lost==0L)lost=now
    if(step.act!=Act.PASTE && now-lost>5_000_000_000L){lost=0L;passed=true;stage.post(advance)} else postInvalidateDelayed(200)
    return
   }
   lost=0L
   val dx=step.dx*u;val dy=step.dy*u
   // Đặt tay, đi, dừng, nhấc tay rồi nghỉ một nhịp. Máy tắt hiệu ứng thì đứng yên ở giữa đường.
   val k=if(animate)t%LOOP else 900f
   val show=GenieCurve.soft(k/220f)*(1f-GenieCurve.soft((k-1450f)/250f))
   if(show>.01f){
    val way=GenieCurve.soft((k-380f)/850f)
    val x=at.x+dx*way;val y=at.y+dy*way
    val still=dx==0f && dy==0f
    val dip=if(still)GenieCurve.soft((k-380f)/200f)*(1f-GenieCurve.soft((k-700f)/200f)) else 0f
    tip.draw(c,at.x,at.y,x,y,show,if(animate)(k-(if(still)480f else 200f))/420f else -1f,0f,if(still)20f-5f*dip else 17f)
    last.set(x,y)
   }
   if(animate)postInvalidateOnAnimation() else postInvalidateDelayed(400)
  }
 }.apply{importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
 private val resize=View.OnLayoutChangeListener{_,l,t,r,b,_,_,_,_->layer.layout(0,0,r-l,b-t)}
 private val advance=Runnable{if(index==steps.lastIndex)finish(true) else open(index+1)}
 private val prepare=Runnable{if(!over && !passed)enter(step)}
 init{
  layer.layout(0,0,stage.width,stage.height)
  stage.overlay.add(layer);stage.addOnLayoutChangeListener(resize)
  open(index)
 }
 private fun paint(color:Int){card.background=round(color,(18*u).toInt()).apply{setStroke(max(1,u.toInt()),accent and 0xffffff or 0x40000000)}}
 private fun open(i:Int){
  index=i;passed=false;moved(i)
  title.text=step.title;note.text=step.note;paint(paper);dots.invalidate()
  count.text="${i+1}";enterCard()
  view.contentDescription="Bước ${i+1} trên ${steps.size}. ${step.title}. ${step.note}"
  since=frameTime()+500_000_000L;lost=0L
  layer.invalidate()
  stage.post(prepare)
 }
 /** Người dùng đang chạm: giấu ngón tay mẫu, lát sau mới diễn lại. */
 fun touch(){since=frameTime()+1_600_000_000L;layer.invalidate()}
 /** Đã làm một thao tác. Đúng việc của bước này thì khen rồi sang bước sau. */
 fun did(a:Act):Boolean{
  if(over || passed || a!=step.act)return false
  passed=true;won=frameTime();if(last.x==0f && last.y==0f)last.set(stage.width/2f,stage.height*.6f)
  title.text=if(index==steps.lastIndex)"Xong rồi, chúc bạn gõ vui" else "Đúng rồi!"
  note.text=if(index==steps.lastIndex)"Xem lại trong Cài đặt, mục Trợ giúp" else "Còn ${steps.size-1-index} thao tác nữa"
  paint(glad);dots.invalidate();layer.invalidate();count.text="✓"
  if(animate){count.animate().cancel();count.alpha=1f;count.translationX=0f;count.scaleX=.6f;count.scaleY=.6f;count.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(420).setInterpolator(android.view.animation.OvershootInterpolator(3.2f)).start()}
  view.announceForAccessibility(title.text)
  stage.postDelayed(advance,if(index==steps.lastIndex)2200 else 1100)
  return true
 }
 /** Chữ trong ô không còn hợp với bước này nữa thì chuẩn bị lại. */
 fun again(){stage.removeCallbacks(prepare);stage.postDelayed(prepare,700)}
 private fun finish(all:Boolean){if(!over){drop();close(all)}}
 fun drop(){
  over=true
  stage.removeCallbacks(advance);stage.removeCallbacks(prepare)
  stage.removeOnLayoutChangeListener(resize);stage.overlay.remove(layer)
  (view.parent as? ViewGroup)?.removeView(view)
 }
 private companion object{const val LOOP=2300f}
}

/** Thẻ mời học sau khi cài bản mới, nằm trên hàng phím ở ứng dụng bất kỳ. Không gõ gì vào ô của ứng dụng. */
internal fun invite(ctx:Context,dark:Boolean,start:()->Unit,close:()->Unit):View{
 val u=ctx.resources.displayMetrics.density
 fun d(v:Int)=(v*u).toInt()
 val accent=if(dark)0xff68e1ca.toInt() else 0xff006c64.toInt()
 val card=LinearLayout(ctx).apply{
  gravity=Gravity.CENTER_VERTICAL;setPadding(d(16),d(8),d(4),d(8))
  background=round(if(dark)0xff1d2b2d.toInt() else -1,d(18)).apply{setStroke(max(1,u.toInt()),accent and 0xffffff or 0x40000000)}
  addView(LinearLayout(ctx).apply{
   orientation=LinearLayout.VERTICAL
   addView(TextView(ctx).apply{text="Zenboard có thao tác mới";textSize=16f;setTextColor(if(dark)0xfff2f3f7.toInt() else 0xff12151c.toInt());typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
   addView(TextView(ctx).apply{text="Tập ngay trên bàn phím, chừng một phút";textSize=13.5f;setTextColor(if(dark)0xffb4bccb.toInt() else 0xff4f586a.toInt());maxLines=2})
  },LinearLayout.LayoutParams(0,-2,1f))
  addView(TextView(ctx).apply{
   text="Tập thử";textSize=15f;gravity=Gravity.CENTER;setPadding(d(16),0,d(16),0);setTextColor(if(dark)0xff06201c.toInt() else -1)
   typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);background=round(accent,d(20));setOnClickListener{start()}
  },LinearLayout.LayoutParams(-2,d(40)).apply{marginStart=d(8)})
  addView(object:View(ctx){
   private val p=Paint(Paint.ANTI_ALIAS_FLAG)
   override fun onDraw(c:Canvas)=drawClose(c,p,width/2f,height/2f,15*u,dark,if(isPressed)1f else 0f)
   override fun drawableStateChanged(){super.drawableStateChanged();invalidate()}
  }.apply{isClickable=true;contentDescription="Không cần hướng dẫn";setOnClickListener{close()}},LinearLayout.LayoutParams(d(48),d(48)))
 }
 return FrameLayout(ctx).apply{
  isClickable=true
  addView(card,FrameLayout.LayoutParams(min(ctx.resources.displayMetrics.widthPixels-d(16),d(560)),-2,Gravity.CENTER).apply{topMargin=d(6);bottomMargin=d(6)})
 }
}
