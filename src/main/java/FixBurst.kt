package vn.labansung

import android.animation.*
import android.content.Context
import android.graphics.*
import android.view.*
import android.view.animation.LinearInterpolator
import kotlin.math.*

/**
 * Hiệu ứng khi máy sửa chữ, trong một viên kính nhỏ nổi trên phím cách. Chữ cái giữ nguyên thì trượt về chỗ mới,
 * chữ sai lật lên và tan, chữ đúng lật vào với màu xanh tím rồi dịu dần, một nét sáng lướt dưới phần vừa sửa. Không nhận chạm.
 */
class FixBurst private constructor(ctx:Context,from:String,to:String,private val dark:Boolean):View(ctx){
 private var t=0f
 private val u=ctx.resources.displayMetrics.density.coerceAtLeast(1f)
 private val fill=Paint(Paint.ANTI_ALIAS_FLAG)
 private val rim=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=1.1f*u}
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);textSize=22*u}
 private val calm=if(dark)0xfff6f7ff.toInt() else 0xff171a24.toInt()
 private val mix=ArgbEvaluator()
 private val box=RectF()
 private fun edges(s:String)=FloatArray(s.length+1){ink.measureText(s,0,it)}
 private val a=edges(from);private val b=edges(to)
 private val wFrom=a.last();private val wTo=b.last()
 /** Các chữ có ở cả hai bên: vị trí cũ và mới. */
 private val pairs=FixMorph.keep(from,to)
 private val old=from.indices.filter{i->pairs.none{it.first==i}}
 private val fresh=to.indices.filter{i->pairs.none{it.second==i}}
 private val before=from;private val after=to
 private fun span(from:Float,to:Float)=((t-from)/(to-from)).coerceIn(0f,1f)
 private fun soft(x:Float)=x*x*x*(x*(x*6-15)+10)
 private fun spring(x:Float)=if(x<=0f)0f else if(x>=1f)1f else 1f-exp(-6.5f*x)*cos(8f*x)
 val wide get()=(max(wFrom,wTo)+60*u).toInt()
 private fun glyph(c:Canvas,s:String,i:Int,x:Float,y:Float,turn:Float,size:Float,color:Int,alpha:Float){
  if(alpha<=0f)return
  ink.color=color;ink.alpha=(255*alpha.coerceIn(0f,1f)).toInt()
  val at=if(s===before)a else b
  val half=(at[i+1]-at[i])/2
  c.save();c.translate(x+half,y);c.scale(size,size*max(.02f,cos(turn)));c.drawText(s,i,i+1,-half,-(ink.ascent()+ink.descent())/2,ink);c.restore()
 }
 override fun onDraw(c:Canvas){
  val enter=span(0f,.16f);val leave=soft(span(.80f,1f))
  val show=soft(enter)*(1-leave)
  if(show<=0f)return
  val cx=width/2f;val cy=height/2f+7*u*(1-spring(span(0f,.3f)))-9*u*leave
  val slide=soft(span(.16f,.5f))
  val inner=wFrom+(wTo-wFrom)*slide
  val w=inner+32*u;val h=42*u
  val pop=(.88f+.12f*spring(span(0f,.32f)))*(1-.05f*leave)
  c.save();c.scale(pop,pop,cx,cy)
  box.set(cx-w/2,cy-h/2,cx+w/2,cy+h/2)
  // Bóng mềm, thân kính, viền sáng.
  for(i in 3 downTo 1){fill.shader=null;fill.color=Color.BLACK;fill.alpha=(9*show).toInt();c.drawRoundRect(box.left-i*u,box.top-i*u+2*u,box.right+i*u,box.bottom+i*u+3*u,h/2+i*u,h/2+i*u,fill)}
  fill.shader=LinearGradient(0f,box.top,0f,box.bottom,if(dark)0xf23a3f52.toInt() else 0xfaffffff.toInt(),if(dark)0xf2272b3a.toInt() else 0xf5eef2ff.toInt(),Shader.TileMode.CLAMP)
  fill.alpha=(255*show).toInt();c.drawRoundRect(box,h/2,h/2,fill)
  rim.shader=LinearGradient(box.left,box.top,box.right,box.bottom,intArrayOf(0x99ffffff.toInt(),0x554b7dff,0x88a06bff.toInt()),null,Shader.TileMode.CLAMP)
  rim.alpha=(255*show).toInt();c.drawRoundRect(box,h/2,h/2,rim)
  val left=cx-inner/2
  for((i,j) in pairs)glyph(c,after,j,left+a[i]+(b[j]-a[i])*slide,cy,0f,1f,calm,show)
  old.forEachIndexed{n,i->
   val q=soft(span(.14f+.03f*n,.36f+.03f*n))
   glyph(c,before,i,left+a[i]+(wTo-wFrom)*slide*(if(wFrom>0)a[i]/wFrom else 0f),cy-15*u*q,1.45f*q,1f,mix.evaluate(min(1f,span(.04f,.16f)),calm,0xffff6b7a.toInt()) as Int,show*(1-q))
  }
  fresh.forEachIndexed{n,j->
   val s=.26f+min(.035f*n,.14f)
   val q=span(s,s+.3f)
   val tint=mix.evaluate(if(after.length<2)0f else j/(after.length-1f),0xff2f86ff.toInt(),0xff8b5cff.toInt()) as Int
   glyph(c,after,j,left+b[j],cy+13*u*(1-spring(q)),1.45f*(1-soft(q)),.86f+.14f*spring(q),mix.evaluate(soft(span(.62f,.82f)),tint,calm) as Int,show*soft(min(1f,q*1.8f)))
  }
  if(fresh.isNotEmpty()){
   val x0=left+b[fresh.first()];val x1=left+b[fresh.last()+1]
   val run=soft(span(.4f,.66f));val fade=1-soft(span(.66f,.84f))
   if(run>0f && fade>0f){
    val y=cy+15*u;val end=x0+(x1-x0)*run
    fill.shader=LinearGradient(x0,y,max(x1,x0+1),y,0xff2f86ff.toInt(),0xff8b5cff.toInt(),Shader.TileMode.CLAMP)
    fill.alpha=(255*show*fade).toInt();c.drawRoundRect(x0,y-1.1f*u,end,y+1.1f*u,u,u,fill)
    if(run<1f){fill.shader=RadialGradient(end,y,8*u,0xccb9d2ff.toInt(),0x00b9d2ff,Shader.TileMode.CLAMP);fill.alpha=(255*show).toInt();c.drawCircle(end,y,8*u,fill)}
   }
  }
  c.restore()
 }
 companion object{
  private var current:FixBurst?=null
  private var run:ValueAnimator?=null
  fun clear(){run?.cancel()}
  fun play(board:ViewGroup,key:View,from:String,to:String,dark:Boolean){
   clear()
   if(!ValueAnimator.areAnimatorsEnabled() || board.width==0 || !key.isAttachedToWindow)return
   val view=FixBurst(board.context,from,to,dark)
   val r=Rect();key.getDrawingRect(r);board.offsetDescendantRectToMyCoords(key,r)
   val h=board.context.dp(76)
   val w=min(view.wide,board.width)
   val left=(r.centerX()-w/2).coerceIn(0,max(0,board.width-w))
   val top=max(0,r.top-h+board.context.dp(16))
   view.layout(left,top,left+w,top+h)
   view.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
   board.overlay.add(view);current=view
   run=ValueAnimator.ofFloat(0f,1f).apply{
    duration=860;interpolator=LinearInterpolator()
    addUpdateListener{view.t=it.animatedValue as Float;view.invalidate()}
    addListener(object:AnimatorListenerAdapter(){
     override fun onAnimationEnd(a:Animator){board.overlay.remove(view);if(current===view)current=null}
    })
    start()
   }
  }
 }
}

/** Ghép các chữ cái giống nhau của hai từ, giữ đúng thứ tự. */
object FixMorph{
 fun keep(a:String,b:String):List<Pair<Int,Int>>{
  val n=Array(a.length+1){IntArray(b.length+1)}
  for(i in a.indices.reversed())for(j in b.indices.reversed())n[i][j]=if(a[i]==b[j])n[i+1][j+1]+1 else maxOf(n[i+1][j],n[i][j+1])
  val out=ArrayList<Pair<Int,Int>>()
  var i=0;var j=0
  while(i<a.length && j<b.length)when{
   a[i]==b[j]->{out.add(i to j);i++;j++}
   n[i+1][j]>=n[i][j+1]->i++
   else->j++
  }
  return out
 }
}
