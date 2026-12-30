package vn.labansung

import android.graphics.*
import kotlin.math.*

/** Ngón tay mẫu của hai phần hướng dẫn: giọt kính sáng, vệt kéo thon dần và gợn lan khi vừa đặt xuống. */
internal class Fingertip(private val u:Float,private val accent:Int,private val dark:Boolean){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val path=Path()
 private val box=RectF()
 private val halo=RadialGradient(0f,0f,1f,intArrayOf(accent and 0xffffff or 0x66000000,accent and 0xffffff or 0x26000000,accent and 0xffffff),floatArrayOf(0f,.55f,1f),Shader.TileMode.CLAMP)
 private val drop=RadialGradient(-.35f,-.45f,1.5f,intArrayOf(-1,Skin.blend(accent,-1,.55f),accent),floatArrayOf(0f,.5f,1f),Shader.TileMode.CLAMP)
 /** [fromX], [fromY] là chỗ đặt tay, [show] độ hiện từ 0 tới 1, [ripple] từ 0 tới 1 là gợn khi chạm, ngoài khoảng đó thì không vẽ, [press] là phần đã giữ. */
 fun draw(c:Canvas,fromX:Float,fromY:Float,x:Float,y:Float,show:Float,ripple:Float=-1f,press:Float=0f,size:Float=15f){
  if(show<=.01f)return
  val r=size*u*(1.25f-.25f*show)
  val far=hypot(x-fromX,y-fromY)
  if(far>5*u){
   // Vệt kéo: nhọn ở chỗ đặt tay, to dần tới đầu ngón.
   val nx=-(y-fromY)/far;val ny=(x-fromX)/far
   path.rewind();path.moveTo(fromX+nx*2*u,fromY+ny*2*u);path.lineTo(x+nx*r*.92f,y+ny*r*.92f);path.lineTo(x-nx*r*.92f,y-ny*r*.92f);path.lineTo(fromX-nx*2*u,fromY-ny*2*u);path.close()
   p.style=Paint.Style.FILL;p.color=-16777216;p.alpha=(255*show).toInt()
   p.shader=LinearGradient(fromX,fromY,x,y,accent and 0xffffff,accent and 0xffffff or 0x8c000000.toInt(),Shader.TileMode.CLAMP);c.drawPath(path,p);p.shader=null
  }
  if(ripple in 0f..1f){
   val k=1-(1-ripple)*(1-ripple)
   p.style=Paint.Style.STROKE;p.strokeWidth=(3.2f-2.4f*k)*u;p.color=accent;p.alpha=(190*(1-k)*show).toInt();c.drawCircle(fromX,fromY,r*(1f+1.5f*k),p)
  }
  fun disc(shader:Shader,size:Float,alpha:Float){c.save();c.translate(x,y);c.scale(size,size);p.style=Paint.Style.FILL;p.color=-16777216;p.alpha=(255*alpha).toInt();p.shader=shader;c.drawCircle(0f,0f,1f,p);p.shader=null;c.restore()}
  disc(halo,r*2.1f,show);disc(drop,r,.74f*show)
  p.style=Paint.Style.STROKE;p.strokeWidth=1.6f*u;p.color=-1;p.alpha=(if(dark)200 else 235).let{(it*show).toInt()};c.drawCircle(x,y,r-.8f*u,p)
  if(press>0f){
   // Vòng đầy dần cho biết phải giữ chứ không phải chạm.
   val h=r+6*u;box.set(x-h,y-h,x+h,y+h);p.strokeCap=Paint.Cap.ROUND
   p.strokeWidth=5.5f*u;p.color=-1;p.alpha=(210*show).toInt();c.drawArc(box,-90f,360*press,false,p)
   p.strokeWidth=3.5f*u;p.color=accent;p.alpha=(255*show).toInt();c.drawArc(box,-90f,360*press,false,p)
  }
  p.style=Paint.Style.FILL;p.alpha=255
 }
 /** Chùm hạt mừng khi làm đúng, [t] từ 0 tới 1. */
 fun cheer(c:Canvas,x:Float,y:Float,t:Float){
  if(t<=0f || t>=1f)return
  val go=1-(1-t).pow(3)
  p.style=Paint.Style.FILL
  for(i in 0 until 34){
   val a=i*2.39996f;val far=(34+(i*37%53))*u*go
   val px=x+cos(a)*far;val py=y+sin(a)*far*.82f+46*u*t*t
   val s=(2.2f+i%4*.8f)*u*(1-t*t)
   p.color=PARTY[i%PARTY.size];p.alpha=(255*min(1f,2.4f*(1-t))).toInt()
   if(i%3==0)c.drawCircle(px,py,s,p) else{c.save();c.rotate(a*57f+t*300,px,py);c.drawRoundRect(px-s*1.5f,py-s*.6f,px+s*1.5f,py+s*.6f,s*.4f,s*.4f,p);c.restore()}
  }
  p.style=Paint.Style.STROKE;p.color=accent;p.strokeWidth=3*u*(1-t);p.alpha=(200*(1-t)).toInt();c.drawCircle(x,y,(14+62*go)*u,p)
  p.style=Paint.Style.FILL;p.alpha=255
 }
 private companion object{val PARTY=intArrayOf(0xff16b8a2.toInt(),0xffffb52e.toInt(),0xffff5c7c.toInt(),0xff6c7bff.toInt(),0xff39c2ff.toInt())}
}
