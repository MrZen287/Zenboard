package vn.labansung

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.abs

/**
 * Lớp phủ khi chỉnh cỡ bàn phím: kéo mép trên để cao thấp, kéo thân phím để nâng hạ, kéo các mép dọc để dời hai bên.
 * Lớp này chỉ vẽ và báo ngón tay đang kéo gì. Đổi cỡ thật nằm ở [Board].
 */
class Resizer(ctx:Context,dark:Boolean,private val host:Host):FrameLayout(ctx){
 interface Host{
  /** Khung các phím trong tọa độ lớp phủ. */
  fun area(out:RectF):Boolean
  /** Hoành độ các mép dọc kéo được: không có, hai hoặc bốn mép. */
  fun edges():FloatArray
  /** Có chia hai nửa không, để kéo ngang được từng nửa. */
  val halves:Boolean
  fun grab(v:View)
  /** Quãng đã kéo tính từ lúc chạm. */
  fun pull(part:Int,dx:Float,dy:Float)
  fun release()
 }
 private val d=resources.displayMetrics.density
 private val blue=0xff2581fc.toInt()
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val veil=if(dark)0x8c101114.toInt() else 0x8cf2f3f6.toInt()
 private val box=RectF()
 private val frame=RectF()
 private var part=NONE
 private var held=NONE
 private var finger=-1
 private var x0=0f;private var y0=0f
 private val buttons=LinearLayout(ctx).apply{gravity=Gravity.CENTER}
 init{
  setWillNotDraw(false)
  addView(buttons,LayoutParams(-2,-2,Gravity.TOP or Gravity.LEFT))
 }
 fun button(name:String,note:String,main:Boolean,f:()->Unit)=apply{
  buttons.addView(TextView(context).apply{
   text=name;contentDescription=note;gravity=Gravity.CENTER;isSingleLine=true;includeFontPadding=false
   setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,15.5f);typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
   setTextColor(if(main)-1 else blue);background=round(if(main)blue else -1,context.dp(22))
   setPadding(context.dp(18),0,context.dp(18),0);setOnClickListener{f()}
  },LinearLayout.LayoutParams(-2,context.dp(44)).apply{setMargins(context.dp(5),0,context.dp(5),0)})
 }
 /** Gọi sau mỗi lần bàn phím đổi chỗ hoặc đổi cỡ. */
 fun sync(){
  if(!host.area(box))return
  buttons.translationX=box.centerX()-buttons.width/2f
  buttons.translationY=box.top+box.height()*.62f-buttons.height/2f
  // Mép phím sát mép màn hình trùng chỗ vuốt quay lại của Android.
  systemGestureExclusionRects=if(host.edges().isEmpty())emptyList() else{
   val w=(44*d).toInt();val r=Rect();box.roundOut(r)
   listOf(Rect(r.left,r.top,r.left+w,r.bottom),Rect(r.right-w,r.top,r.right,r.bottom))
  }
  invalidate()
 }
 /** Luôn phủ kín cửa sổ. Khi bàn phím nổi, FrameLayout cha không đo lại lớp này nên nó chỉ cao bằng hàng nút và chạm lọt xuống phím. */
 override fun onMeasure(w:Int,h:Int){
  fun full(spec:Int)=if(MeasureSpec.getMode(spec)==MeasureSpec.AT_MOST)MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(spec),MeasureSpec.EXACTLY) else spec
  super.onMeasure(full(w),full(h))
 }
 override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){super.onLayout(changed,l,t,r,b);sync()}
 private fun edgeY(i:Int,n:Int)=box.top+box.height()*(if(n==4 && i in 1..2).32f else .5f)
 private fun edgeX(x:Float)=x.coerceIn(box.left+minOf(14*d,box.width()/2),box.right-minOf(14*d,box.width()/2))
 private fun spans(e:FloatArray)=if(e.size==4)listOf(e[0] to e[1],e[2] to e[3]) else listOf((if(e.size==2)e[0] else box.left) to if(e.size==2)e[1] else box.right)
 override fun onDraw(c:Canvas){
  if(box.isEmpty)return
  paint.style=Paint.Style.FILL;paint.color=veil;c.drawRect(box,paint)
  val e=host.edges()
  for((a,b) in spans(e)){
   frame.set(maxOf(a,box.left+3*d),box.top+3*d,minOf(b,box.right-3*d),box.bottom-3*d)
   paint.style=Paint.Style.STROKE;paint.strokeWidth=2*d;paint.color=blue
   c.drawRoundRect(frame,10*d,10*d,paint)
   knob(c,frame.centerX(),frame.top+4*d,false,held==TOP)
  }
  e.forEachIndexed{i,x->knob(c,edgeX(x),edgeY(i,e.size),true,held==EDGE+i)}
 }
 private fun knob(c:Canvas,x:Float,y:Float,tall:Boolean,on:Boolean){
  val long=(if(on)27 else 22)*d;val thin=(if(on)6 else 5)*d
  val w=if(tall)thin else long;val h=if(tall)long else thin
  paint.style=Paint.Style.FILL;paint.color=-1;c.drawRoundRect(x-w-2*d,y-h-2*d,x+w+2*d,y+h+2*d,thin+2*d,thin+2*d,paint)
  paint.color=blue;c.drawRoundRect(x-w,y-h,x+w,y+h,thin,thin,paint)
 }
 /** Chỗ chạm này kéo cái gì. Mép dọc gần tay nhất thắng, rồi tới mép trên, còn lại là cả khối phím. */
 private fun pick(x:Float,y:Float):Int{
  if(box.isEmpty || x<box.left || x>=box.right || y<box.top-16*d || y>=box.bottom)return NONE
  val e=host.edges()
  val near=e.indices.minByOrNull{abs(edgeX(e[it])-x)}
  if(near!=null){
   val off=abs(edgeX(e[near])-x)
   if(off<26*d && (y-box.top>36*d || off<12*d && abs(y-edgeY(near,e.size))<26*d))return EDGE+near
  }
  if(y-box.top<44*d)return TOP
  if(e.size==4 && host.halves)return if(x<(e[1]+e[2])/2)LEFT else RIGHT
  return BODY
 }
 private val slop=ViewConfiguration.get(context).scaledTouchSlop
 private var pending=NONE
 // A tap belongs to the button. Dragging across it moves the keyboard.
 override fun onInterceptTouchEvent(e:MotionEvent):Boolean{
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{
    pending=pick(e.x,e.y);x0=e.rawX;y0=e.rawY;finger=e.getPointerId(0)
   }
   MotionEvent.ACTION_MOVE->if(pending!=NONE && e.pointerCount==1 &&
      maxOf(abs(e.rawX-x0),abs(e.rawY-y0))>slop){
    part=pending;held=part;pending=NONE
    host.grab(this);invalidate()
    return true
   }
   MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_UP->pending=NONE
  }
  return false
 }
 override fun onTouchEvent(e:MotionEvent):Boolean{
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{
    pending=NONE;part=pick(e.x,e.y);held=part;finger=e.getPointerId(0);x0=e.rawX;y0=e.rawY
    if(part==NONE)return false
    host.grab(this);invalidate()
   }
   MotionEvent.ACTION_CANCEL->finish()
   MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP->if(part!=NONE){
    val i=e.findPointerIndex(finger)
    if(i<0){finish();return true}
    val dx=e.getRawX(i)-x0;val dy=e.getRawY(i)-y0
    if(e.actionMasked==MotionEvent.ACTION_UP && maxOf(abs(dx),abs(dy))<slop){finish();return true}
    // Kéo từng nửa: đi theo hướng rõ hơn, ngang thì dời nửa đó, dọc thì nâng hạ cả bàn phím.
    if(part==LEFT || part==RIGHT){
     if(maxOf(abs(dx),abs(dy))<8*d){if(e.actionMasked==MotionEvent.ACTION_UP)finish();return true}
     if(abs(dy)>=abs(dx))part=BODY
     else part+=LOCKED
    }
    host.pull(if(part>=LOCKED)part-LOCKED else part,dx,dy)
    if(e.actionMasked==MotionEvent.ACTION_UP)finish()
   }
   MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger)finish()

  }
  return true
 }
 private fun finish(){if(part==NONE)return;part=NONE;held=NONE;host.release();invalidate()}
 companion object{
  const val NONE=-1;const val TOP=0;const val BODY=1;const val LEFT=2;const val RIGHT=3
  /** EDGE+i là mép dọc thứ i từ trái sang. */
  const val EDGE=10
  private const val LOCKED=100
 }
}
