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

/** Small non-interactive animation. No text, screenshots or copied pixels are kept. */
internal class EraseDust(private val host:ViewGroup,private val source:RectF,private val dark:Boolean,word:String):View(host.context){
 private val d=resources.displayMetrics.density
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val random=kotlin.random.Random(65)
 // Rasterize only the confirmed selection, never read the editor pixels.
 private val ink=Bitmap.createBitmap(source.width().toInt().coerceIn(1,4096),source.height().toInt().coerceIn(1,512),Bitmap.Config.ARGB_8888)
 private val tiles=ArrayList<Rect>()
 private val dest=RectF()
 init{
  paint.textSize=ink.height*.82f
  paint.color=if(dark)Color.WHITE else 0xff243447.toInt()
  val line=word.substringAfterLast('\n')
  val canvas=Canvas(ink)
  canvas.drawText(line,ink.width-paint.measureText(line),(ink.height-paint.ascent()-paint.descent())/2f,paint)
  val step=maxOf(3,(d*1.6f).toInt(),sqrt(ink.width*ink.height/1100f).toInt())
  for(y in 0 until ink.height step step)for(x in 0 until ink.width step step)
   tiles.add(Rect(x,y,min(x+step,ink.width),min(y+step,ink.height)))
 }
 private val particles=List(tiles.size){floatArrayOf(random.nextFloat(),random.nextFloat(),random.nextFloat())}
 private var t=0f
 private val anim=ValueAnimator.ofFloat(0f,1f)
 fun play(){
  val loc=IntArray(2);host.getLocationOnScreen(loc)
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  // The IME normally covers only the lower part of the screen. Anchor a
  // non-touchable child to its token for the duration of the particles.
  val popup=if(source.top<loc[1]){
   val x=maxOf(0,(source.left-30*d).toInt())
   val y=maxOf(0,(source.top-34*d).toInt())
   val w=(source.right-x+4*d).toInt().coerceIn(1,host.width.coerceAtLeast(1))
   val h=(source.bottom-y+4*d).toInt().coerceAtLeast(1)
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
  anim.duration=380;anim.interpolator=null
  anim.addUpdateListener{t=it.animatedFraction;invalidate()}
  anim.addListener(object:AnimatorListenerAdapter(){
   override fun onAnimationEnd(a:Animator){if(popup!=null)popup.dismiss() else host.overlay.remove(this@EraseDust);ink.eraseColor(Color.TRANSPARENT)}
  })
  anim.start()
 }
 fun cancel()=anim.cancel()
 override fun onDraw(c:Canvas){
  paint.color=0xff619cff.toInt()
  paint.alpha=(65*(1-4*t).coerceAtLeast(0f)).toInt()
  c.drawRoundRect(source,3*d,3*d,paint)
  for(i in tiles.indices){
   val r=tiles[i];val p=particles[i]
   val f=((t-.08f-(1-r.left.toFloat()/ink.width)*.16f-p[0]*.08f)/.68f).coerceIn(0f,1f)
   if(f>=1f)continue
   val x=source.left+r.left-(3+23*p[1])*d*f*f
   val y=source.top+r.top-(3+25*p[2])*d*f*f
   dest.set(x,y,x+r.width()*(1-f),y+r.height()*(1-f))
   paint.alpha=(255*(1-f*f)).toInt()
   c.drawBitmap(ink,r,dest,paint)
  }
 }
}
