package vn.labansung

import android.animation.*
import android.graphics.*
import android.os.Build
import android.view.*
import android.view.inputmethod.*
import kotlin.math.*

/** The editor owns the highlighted range. Never replace a different selection. */
internal class EraseDrag private constructor(
 val conn:InputConnection,private val text:String,private val origin:Int,private val suffix:String
){
 var size=0
  private set
 var invalid=false
  private set
 val selected get()=text.takeLast(size)
 private fun matches():Boolean{
  if(Build.VERSION.SDK_INT>=31){
   val pos=conn.getSurroundingText(32,24,0)
   if(pos!=null && pos.offset>=0){
    val start=pos.offset+pos.selectionStart
    val end=pos.offset+pos.selectionEnd
    if(start!=origin-size || end!=origin)return false
    return pos.text.toString()==text.takeLast(size+32)+suffix
   }
  }
  val left=text.dropLast(size).takeLast(32)
  if(size>0 && conn.getSelectedText(0)?.toString()!=selected)return false
  if(size==0 && !conn.getSelectedText(0).isNullOrEmpty())return false
  if(conn.getTextBeforeCursor(32,0)?.toString()!=left || conn.getTextAfterCursor(24,0)?.toString()!=suffix)return false
  return true
 }
 fun move(count:Int):Boolean{
  if(invalid)return false
  val n=InputPolicy.eraseLength(text,count)
  if(n==size)return true
  if(n==1024 || !matches() || !conn.setSelection(origin-n,origin)){invalid=true;return false}
  size=n
  invalid=!matches()
  return !invalid
 }
 fun cancel(){
  if(size>0 && matches())conn.setSelection(origin,origin)
 }
 fun commit():Boolean{
  if(invalid || size==0 || selected.isBlank() || !matches())return false
  return conn.commitText("",1)
 }
 companion object{
  fun begin(conn:InputConnection,caret:Int):EraseDrag?{
   if(!conn.getSelectedText(0).isNullOrEmpty())return null
   val s=if(Build.VERSION.SDK_INT>=31)conn.getSurroundingText(1024,24,0) else null
   if(s!=null && s.selectionStart!=s.selectionEnd)return null
   val origin=if(s!=null && s.offset>=0)s.offset+s.selectionStart else
    conn.getExtractedText(ExtractedTextRequest().apply{hintMaxChars=1100},0)?.let{
     if(it.selectionStart!=it.selectionEnd)return null
     it.startOffset+it.selectionStart
    }?:caret
   val text=s?.let{it.text.subSequence(0,it.selectionStart).toString()}?:conn.getTextBeforeCursor(1024,0)?.toString()?:return null
   if(origin<text.length || text.isEmpty())return null
   val suffix=conn.getTextAfterCursor(24,0)?.toString()?:return null
   if(!conn.finishComposingText())return null
   return EraseDrag(conn,text,origin,suffix)
  }
 }
}

/** Hiệu ứng tan bụi không nhận chạm. Không giữ chữ, ảnh chụp hay pixel của ô nhập sau khi xong. */
internal class EraseDust(private val host:ViewGroup,private val source:RectF,private val dark:Boolean,word:String):View(host.context){
 private val d=resources.displayMetrics.density
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 // Chỉ vẽ lại phần chữ đã xác nhận xóa, không đọc pixel của ô nhập.
 private val ink=Bitmap.createBitmap(source.width().toInt().coerceIn(1,4096),source.height().toInt().coerceIn(1,512),Bitmap.Config.ARGB_8888)
 private val melt:Melt
 private var t=0f
 private val anim=ValueAnimator.ofFloat(0f,1f)
 init{
  paint.textSize=ink.height*.82f
  paint.color=if(dark)Color.WHITE else 0xff243447.toInt()
  val line=word.substringAfterLast('\n')
  Canvas(ink).drawText(line,ink.width-paint.measureText(line),(ink.height-paint.ascent()-paint.descent())/2f,paint)
  melt=Melt(ink,0f,d,duration=1.5f,accent=if(dark)0xff8fb8ff.toInt() else 0xff4f86f7.toInt())
 }
 fun play(){
  val loc=IntArray(2);host.getLocationOnScreen(loc)
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  // Bàn phím thường chỉ phủ phần dưới màn hình. Gắn một cửa sổ con không nhận chạm
  // vào token của nó trong lúc bụi bay, đủ chỗ cho hạt bay lên và dạt sang trái.
  val popup=if(source.top<loc[1]){
   val x=maxOf(0,(source.left-96*d).toInt())
   val y=maxOf(0,(source.top-110*d).toInt())
   val w=(source.right-x+12*d).toInt().coerceIn(1,host.width.coerceAtLeast(1))
   val h=(source.bottom-y+12*d).toInt().coerceAtLeast(1)
   val child=android.widget.PopupWindow(this,w,h,false).apply{
    isTouchable=false;isClippingEnabled=false;setIsLaidOutInScreen(true)
    isAttachedInDecor=false;animationStyle=0
   }
   if(runCatching{child.showAtLocation(host,Gravity.TOP or Gravity.LEFT,x,y)}.isFailure)return
   source.offset(-x.toFloat(),-y.toFloat())
   child
  }else{
   source.offset(-loc[0].toFloat(),-loc[1].toFloat())
   layout(0,0,host.width,host.height)
   host.overlay.add(this)
   null
  }
  anim.duration=(melt.duration*1000).toLong();anim.interpolator=null
  anim.addUpdateListener{t=it.animatedFraction;invalidate()}
  anim.addListener(object:AnimatorListenerAdapter(){
   override fun onAnimationEnd(a:Animator){if(popup!=null)popup.dismiss() else host.overlay.remove(this@EraseDust);ink.eraseColor(Color.TRANSPARENT)}
  })
  anim.start()
 }
 fun cancel()=anim.cancel()
 override fun onDraw(c:Canvas){
  // Vệt sáng nhạt đánh dấu vùng vừa xóa, tắt dần trong phần tư giây đầu.
  paint.color=0xff619cff.toInt()
  paint.alpha=(65*(1-6*t).coerceAtLeast(0f)).toInt()
  if(paint.alpha>0)c.drawRoundRect(source,3*d,3*d,paint)
  c.save();c.translate(source.left,source.top)
  melt.draw(c,t*melt.duration)
  c.restore()
 }
}
