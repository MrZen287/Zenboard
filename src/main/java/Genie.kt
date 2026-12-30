package vn.labansung

import android.animation.ValueAnimator
import android.graphics.*
import android.view.*
import kotlin.math.*

/** Tốc độ hiệu ứng người dùng chọn trong máy, 1 là bình thường. */
internal fun animScale()=if(android.os.Build.VERSION.SDK_INT>=33)ValueAnimator.getDurationScale().coerceIn(.1f,10f) else 1f

/** Nhịp của hiệu ứng thần đèn. Mép gần con trỏ đi trước, mép xa đi sau nên hình bị kéo thành phễu. */
object GenieCurve{
 const val LAG=.42f
 /** Lúc đầu vòi chạm con trỏ. */
 const val LAND=1f-LAG
 /** [lead] là 0 ở mép đi trước và 1 ở mép đi sau. Nhích ngay từ khung đầu rồi nhanh dần. */
 fun row(t:Float,lead:Float):Float{
  val x=((t-lead*LAG)/(1f-LAG)).coerceIn(0f,1f)
  return x*(.35f+.65f*x)
 }
 fun soft(x:Float):Float{val v=x.coerceIn(0f,1f);return v*v*(3f-2f*v)}
}

/** Đoán chỗ đoạn chữ sắp dán sẽ nằm, để vòi thần đèn rơi đúng vào giữa đoạn đó. */
object PasteSpot{
 /**
  * Con trỏ ở ([x], [top]) và cao [tall]. [widths] là bề rộng từng dòng chữ gốc, ô nhập trải từ [left] tới [right] và hết ở [floor].
  * [wrap] là ô có xuống dòng. Trả về tâm của khối chữ.
  */
 fun middle(x:Float,top:Float,tall:Float,widths:List<Float>,left:Float,right:Float,floor:Float,wrap:Boolean):Pair<Float,Float>{
  if(!wrap){
   // Ô một dòng thì chữ dài sẽ cuộn, phần nhìn thấy là cả ô.
   val w=widths.sum()
   return (if(x+w<=right)x+w/2 else (left+right)/2) to top+tall/2
  }
  val room=max(1f,right-left)
  var lines=0;var lo=x;var hi=x
  widths.forEachIndexed{i,w->
   val from=if(i==0)x else left
   val free=max(0f,right-from)
   if(w<=free){lines++;lo=min(lo,from);hi=max(hi,from+w)}
   else{lines+=1+ceil((w-free)/room).toInt();lo=left;hi=right}
  }
  return (lo+hi)/2 to max(top+tall/2,min(top+tall*max(1,lines)/2,floor-tall/2))
 }
}

/** Lớp trong suốt không nhận chạm, trải từ ô nhập xuống bàn phím. Tọa độ truyền vào là tọa độ màn hình. */
internal class Genie(private val host:ViewGroup,private val image:Bitmap,private val from:RectF,private val to:RectF,
 private val accent:Int,private val land:()->Unit,private val gone:()->Unit):View(host.context){
 private val d=resources.displayMetrics.density
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val mesh=FloatArray((COLS+1)*(ROWS+1)*2)
 private var popup:android.widget.PopupWindow?=null
 private var opened=false
 private var t=0f
 private var last=0L
 private var dim=1f
 private var quick=false
 private var landed=false
 private val scale=animScale()
 private val up=to.centerY()<=from.centerY()
 /** Chờ tối đa chừng này rồi vẫn dán, kể cả khi máy không vẽ được khung nào. */
 val limit get()=(DURATION*GenieCurve.LAND*scale*1000).toLong()+160
 val live get()=opened
 fun open():Boolean{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  val loc=IntArray(2);host.getLocationOnScreen(loc)
  val y=max(0f,min(from.top,to.top)-24*d).toInt()
  val h=(max(from.bottom,to.bottom)+24*d-y).toInt().coerceAtLeast(1)
  val child=android.widget.PopupWindow(this,host.width.coerceAtLeast(1),h,false).apply{
   isTouchable=false;isClippingEnabled=false;setIsLaidOutInScreen(true);isAttachedInDecor=false;animationStyle=0
  }
  if(runCatching{child.showAtLocation(host,Gravity.TOP or Gravity.LEFT,loc[0],y)}.isFailure)return false
  popup=child;opened=true
  from.offset(-loc[0].toFloat(),-y.toFloat());to.offset(-loc[0].toFloat(),-y.toFloat())
  return true
 }
 /** Có phím mới: hình mờ nhanh để không che chữ đang gõ. */
 fun hurry(){quick=true;invalidate()}
 fun cancel(){if(!opened)return;opened=false;popup?.dismiss();popup=null}
 private fun finish(){if(opened){cancel();gone()}}
 override fun onDraw(c:Canvas){
  if(!opened)return
  val now=frameTime()
  // Khung đầu nằm đúng chỗ viên vừa chạm; máy khựng thì hiệu ứng dài thêm chứ không nhảy cóc.
  if(last!=0L)t+=frameStep(last,now)/(DURATION*scale)
  if(quick && last!=0L)dim-=frameStep(last,now)/.12f
  last=now
  if(t>=GenieCurve.LAND && !landed){landed=true;post{land()}}
  if(t>=1f || dim<=0f){post{finish()};return}
  var i=0
  for(r in 0..ROWS){
   val v=r/ROWS.toFloat()
   val q=GenieCurve.row(t,if(up)v else 1f-v)
   // Miệng phễu thắt sớm hơn quãng đường một chút để thành vòi cong.
   val s=GenieCurve.soft(q*1.12f)
   val left=from.left+(to.left-from.left)*s
   val right=from.right+(to.left+2*d-from.right)*s
   val y=from.top+v*from.height()+(to.top+v*to.height()-from.top-v*from.height())*q
   for(k in 0..COLS){mesh[i++]=left+(right-left)*k/COLS;mesh[i++]=y}
  }
  paint.alpha=(255*dim*((1f-t)/.12f).coerceAtMost(1f)).toInt().coerceIn(0,255)
  c.drawBitmapMesh(image,COLS,ROWS,mesh,0,null,0,paint)
  if(t>GenieCurve.LAND){
   val k=(t-GenieCurve.LAND)/GenieCurve.LAG
   paint.color=accent;paint.alpha=(95*(1-k)*dim).toInt().coerceIn(0,255)
   c.drawCircle(to.centerX(),to.centerY(),(5+15*k)*d,paint)
  }
  postInvalidateOnAnimation()
 }
 companion object{
  const val DURATION=.48f
  private const val COLS=6
  private const val ROWS=36
 }
}

/** Chữ trên cả bàn phím nhạt dần theo quãng vuốt xóa hoặc hoàn tác, nhả tay thì hiện lại. Nền phím giữ nguyên. */
internal class KeyFade(private val board:ViewGroup){
 private val p=Spring(0f)
 private var goal=0f
 private var last=0L
 private var queued=false
 var hints:View?=null
 private val step=Runnable{queued=false;frame()}
 /** [amount] từ 0 là rõ hẳn tới 1 là nhạt nhất. */
 fun follow(amount:Float){goal=amount.coerceIn(0f,1f);wake()}
 fun rest(){goal=0f;if(p.x!=0f)wake()}
 fun drop(){goal=0f;p.jump(0f);last=0L;board.removeCallbacks(step);queued=false;show()}
 private fun wake(){if(!queued){queued=true;board.postOnAnimation(step)}}
 private fun frame(){
  val now=frameTime()
  p.step(goal,if(goal>0f)30f else 13f,frameStep(last,now)/animScale());last=now
  show()
  if(p.x!=goal || p.v!=0f)wake() else last=0L
 }
 private fun show(){val a=1f-LOW*p.x.coerceIn(0f,1f);lay(board,a);hints?.alpha=a}
 private fun lay(v:View,a:Float){if(v is KeyFace)v.fade(a) else if(v is ViewGroup)for(i in 0 until v.childCount)lay(v.getChildAt(i),a)}
 private companion object{const val LOW=.88f}
}
