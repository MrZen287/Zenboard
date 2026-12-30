package vn.labansung

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.VelocityTracker
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * Khung bàn phím có hai trang: phím chữ và emoji. Trang emoji là một tấm phủ trượt theo ngón tay từ mép phải,
 * trang phím chữ lùi chậm hơn ở dưới và mờ dần. Vuốt ngược lại thì đi đúng đường cũ.
 *
 * [start] cho biết cú chạm này có được lật trang không, [accepts] cho biết hướng vuốt có hợp lệ không,
 * [flip] dựng trang mới (true là emoji).
 */
class SwipeRoot(ctx:Context,private val start:(Float,Float)->Boolean,private val accepts:(Boolean)->Boolean,
 private val flip:(Boolean)->Unit):LinearLayout(ctx){
 var motion=true
 var berryFloor=false
 var ground=0
 /** Vuốt ngang bao nhiêu dp thì bắt đầu lật trang. */
 var reach=18
 /** Ảnh nền, vẽ thay cho màu [ground] dưới trang emoji khi đang lật. */
 var paper:android.graphics.drawable.Drawable?=null
 private var x=0f
 private var y=0f
 private var dx=0f
 private var armed=false
 private var taken=false
 private var speed:VelocityTracker?=null

 private var shot:Bitmap?=null
 private val open=Spring(0f)
 private var goal=0f
 private var grip=false
 private var live=false
 private var toEmoji=false
 private var undo=false
 private var last=0L
 private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
 private val edge=GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT,intArrayOf(0x38000000,0))

 private fun animated()=motion && width>0 && height>0 && android.animation.ValueAnimator.areAnimatorsEnabled()
 /** Bỏ hiệu ứng đang chạy, giữ nguyên nội dung đang có. */
 fun drop(){shot=null;live=false;undo=false;grip=false;last=0L}

 private fun begin(left:Boolean):Boolean{
  drop()
  if(!animated()){flip(left);return false}
  val picture=capture()
  flip(left)
  if(picture==null)return false
  shot=picture;toEmoji=left;live=true
  open.jump(if(left)0f else 1f);goal=if(left)1f else 0f
  invalidate()
  return true
 }
 /** Chụp trang đang có. Nhờ GPU vẽ để cú lật không khựng ở khung hình đầu, máy không làm được thì vẽ bằng CPU. */
 private fun capture():Bitmap?=runCatching{
  val tape=Picture()
  draw(tape.beginRecording(width,height));tape.endRecording()
  Bitmap.createBitmap(tape,width,height,Bitmap.Config.HARDWARE)
 }.getOrNull()?:runCatching{Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also{draw(Canvas(it))}}.getOrNull()
 /** Lật trang bằng nút bấm. */
 fun turn(left:Boolean){if(begin(left)){grip=false;postInvalidateOnAnimation()}}

 private fun follow(){
  if(!live || !grip)return
  val from=if(toEmoji)0f else 1f
  open.jump((from-dx/width).coerceIn(0f,1f))
  invalidate()
 }
 private fun settle(v:Float,cancel:Boolean){
  if(!live){grip=false;return}
  grip=false
  val way=if(toEmoji)-1 else 1
  val far=dx*way>minOf(width*.22f,context.dp(80).toFloat())
  val quick=v*way>context.dp(260)
  val back=v*way< -context.dp(260)
  undo=cancel || back || !far && !quick
  val end=if(undo)!toEmoji else toEmoji
  goal=if(end)1f else 0f
  open.v=-v/width
  last=0L
  postInvalidateOnAnimation()
 }
 private fun finish(){
  if(!live)return
  val revert=undo
  drop()
  if(revert)flip(!toEmoji)
  invalidate()
 }
 override fun dispatchDraw(c:Canvas){
  if(berryFloor && paddingBottom>0){
   paint.color=android.graphics.Color.BLACK
   c.drawRect(0f,(height-paddingBottom).toFloat(),width.toFloat(),height.toFloat(),paint)
  }
  val s=shot
  if(s==null){super.dispatchDraw(c);return}
  if(!grip){
   val now=frameTime()
   val dt=frameStep(last,now)
   last=now
   open.step(goal,19f,dt)
   if(abs(open.x-goal)*width<1f){open.jump(goal);post{if(live && !grip && open.x==goal)finish()}}
   else postInvalidateOnAnimation()
  }
  val q=open.x.coerceIn(0f,1f)
  val w=width.toFloat();val h=height.toFloat()
  fun page(emoji:Boolean){
   if(emoji==toEmoji)super.dispatchDraw(c) else c.drawBitmap(s,0f,h-s.height,paint)
  }
  c.save();c.translate(-.26f*w*q,0f);page(false);c.restore()
  paint.color=ground;paint.alpha=(205*q).toInt()
  c.drawRect(0f,0f,w,h,paint)
  paint.alpha=255
  val left=(1-q)*w
  c.save();c.translate(left,0f)
  if(q>0f && q<1f){val e=context.dp(16);edge.setBounds(-e,0,0,height);edge.alpha=(255*minOf(1f,4*(1-q))).toInt();edge.draw(c)}
  paper?.draw(c)?:c.drawRect(0f,0f,w,h,paint)
  page(true)
  c.restore()
 }

 private fun check(e:MotionEvent):Boolean{
  if(!armed || taken || e.pointerCount>1)return false
  val move=e.x-x
  if(abs(move)<context.dp(reach) || abs(move)<1.8f*abs(e.y-y) || !accepts(move<0))return false
  taken=true
  // Tính từ chỗ bắt được cú vuốt để trang không nhảy.
  x+=if(move<0)-context.dp(reach) else context.dp(reach)
  dx=e.x-x
  val left=move<0
  // Đổi trang sau khi cú chạm hiện tại được phân phối xong.
  post{grip=true;if(begin(left)){grip=true;follow()}}
  return true
 }
 private fun track(e:MotionEvent){
  if(e.actionMasked==MotionEvent.ACTION_DOWN){speed?.recycle();speed=VelocityTracker.obtain()}
  speed?.addMovement(e)
 }
 override fun dispatchTouchEvent(e:MotionEvent):Boolean{
  // Chạm tiếp khi trang còn đang trượt: cho trang về đích ngay để không mất phím.
  if(e.actionMasked==MotionEvent.ACTION_DOWN && live)finish()
  track(e)
  val used=super.dispatchTouchEvent(e)
  val end=e.actionMasked
  if(end==MotionEvent.ACTION_UP || end==MotionEvent.ACTION_CANCEL){
   if(taken){
    if(end==MotionEvent.ACTION_UP)dx=e.x-x
    val v=speed?.run{computeCurrentVelocity(1000);xVelocity}?:0f
    post{settle(v,end==MotionEvent.ACTION_CANCEL)}
   }
   speed?.recycle();speed=null;armed=false;taken=false
  }
  return used
 }
 override fun onInterceptTouchEvent(e:MotionEvent):Boolean{
  if(e.actionMasked==MotionEvent.ACTION_DOWN){x=e.x;y=e.y;taken=false;armed=start(x,y);return false}
  if(e.actionMasked==MotionEvent.ACTION_MOVE)return check(e)
  return false
 }
 // Nhận tiếp khi đã bắt được cú vuốt, hoặc khi chạm vào khoảng trống giữa hai nửa bàn phím.
 override fun onTouchEvent(e:MotionEvent):Boolean{
  if(e.actionMasked==MotionEvent.ACTION_MOVE){if(taken){dx=e.x-x;follow()} else check(e)}
  return armed || taken
 }
}
