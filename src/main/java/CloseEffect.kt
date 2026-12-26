package vn.labansung

import android.animation.ValueAnimator
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Dùng cùng nét và tỷ lệ cho nút đóng ở mọi độ phân giải. */
internal fun drawClose(c:Canvas,p:Paint,x:Float,y:Float,r:Float,dark:Boolean,down:Float=0f,remaining:Float?=null){
 val old=p.color
 val style=p.style
 val width=p.strokeWidth
 val cap=p.strokeCap
 val a=r*(1-.09f*down)
 p.style=Paint.Style.FILL
 p.color=if(dark)0xff304043.toInt() else 0xffe0eeec.toInt()
 c.drawCircle(x,y,a,p)
 p.style=Paint.Style.STROKE
 p.strokeCap=Paint.Cap.ROUND
 if(remaining!=null){
  p.strokeWidth=.085f*r
  p.color=if(dark)0xff6edaca.toInt() else 0xff408e84.toInt()
  c.drawArc(x-a,y-a,x+a,y+a,-90f,360f*remaining.coerceIn(0f,1f),false,p)
 }
 p.color=if(dark)0xffd4fff6.toInt() else 0xff235c57.toInt()
 p.strokeWidth=.137f*r
 val s=a*.32f
 c.save();c.rotate(16f*down,x,y)
 c.drawLine(x-s,y-s,x+s,y+s,p);c.drawLine(x-s,y+s,x+s,y-s,p)
 c.restore()
 p.color=old;p.style=style;p.strokeWidth=width;p.strokeCap=cap
}

/** Quét từ phải sang trái, không quét từng pixel hoặc cấp phát trong từng khung. */
internal class Melt(private val image:Bitmap,private val top:Float,private val u:Float){
 val start=frameTime()
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val src=Rect()
 private val dst=RectF()
 private val cols=(image.width/(12*u)).toInt().coerceIn(12,48)
 fun draw(c:Canvas,seconds:Float):Boolean{
  val t=seconds/.32f
  if(t>=1f)return false
  val h=image.height
  for(i in 0 until cols){
   val q=((t-.36f*(1f-(i+.5f)/cols))/.64f).coerceIn(0f,1f)
   if(q>=1f)continue
   val l=i*image.width/cols;val r=(i+1)*image.width/cols
   val y=top-(5+i%6)*u*q*q
   src.set(l,0,r,h);dst.set(l.toFloat(),y,r.toFloat(),y+h)
   paint.alpha=(255*(1-q*q)).toInt()
   c.drawBitmap(image,src,dst,paint)
   if(q>0f){
    paint.color=if(i%2==0)0xff209c8b.toInt() else 0xff73daca.toInt()
    paint.alpha=(660*q*(1-q)).toInt()
    c.drawCircle((l+r)*.5f-6*u*q,y+h*(.3f+(i*7%13)*.035f),u*(1.5f-q),paint)
   }
  }
  return true
 }
}

internal class CloseEffect(private val host:ViewGroup){
 private var ghost:View?=null
 fun clear(){ghost?.let{host.removeView(it)};ghost=null}
 fun play(row:View,enabled:Boolean,backgroundColor:Int){
  clear()
  if(!enabled || !ValueAnimator.areAnimatorsEnabled() || row.width<1 || row.height<1 || !row.isShown)return
  val image=Bitmap.createBitmap(row.width,row.height,Bitmap.Config.ARGB_8888)
  row.draw(Canvas(image))
  val melt=Melt(image,0f,row.resources.displayMetrics.density)
  val layer=object:View(host.context){
   override fun onDraw(c:Canvas){
    val elapsed=(frameTime()-melt.start)/1e9f
    val fade=((.32f-elapsed)/.08f).coerceIn(0f,1f)
    c.drawColor((backgroundColor and 0xffffff) or ((Color.alpha(backgroundColor)*fade).toInt() shl 24))
    if(melt.draw(c,elapsed))postInvalidateOnAnimation()
    else post{if(ghost===this)clear()}
   }
  }
  layer.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  ghost=layer
  host.addView(layer,FrameLayout.LayoutParams(-1,row.height,Gravity.BOTTOM))
 }
}
