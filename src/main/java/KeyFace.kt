package vn.labansung

import android.content.Context
import android.graphics.*
import android.widget.TextView
import kotlin.math.*

private val ease=android.view.animation.DecelerateInterpolator()
private val over=android.view.animation.OvershootInterpolator(3f)
private val settle=android.view.animation.DecelerateInterpolator(1.8f)

/** Icons drawn at a common 24-unit scale. The entire cell accepts touch events. */
class KeyFace(ctx:Context,private val symbol:String,private val darkMode:Boolean):TextView(ctx){
 var alternate=""
 var cornerMark=false
 var berry=false
 var hideLegend=false
 /** Có hình micro nhỏ bên phải chữ: phím này giữ để nói. */
 var voice=false
 /** Phần mép trên không thuộc mặt phím (thanh kim loại), điểm ảnh. */
 var crown=0f
 /** Chữ lệch khỏi giữa phím bao nhiêu phần bề rộng, để thẳng cột ở phím nới rộng. */
 var lean=0f
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{
  strokeJoin=Paint.Join.ROUND;strokeCap=Paint.Cap.ROUND
 }
 private val path=Path()
 private val tool=symbol in listOf("✓","▣","⚙","⋯","mic","edit","snip","float","flag","tone","size")
 /** Kiểu hiệu ứng khi bấm, xem [PressLayer]. */
 var glassSpring=-1f
 var press=0
 /** Phím chỉ có một nền đặc và chữ thì làm mờ thẳng từng nét, khỏi dựng lớp vẽ phụ mỗi khung hình. */
 var plain=false
 override fun hasOverlappingRendering()=!plain
 private var downAt=0L
 fun touchFeedback(down:Boolean,motion:Boolean){
  removeCallbacks(rebound)
  this.motion=motion
  val now=android.os.SystemClock.uptimeMillis()
  if(down)downAt=now
  // Gõ nhanh thì phím vẫn kịp lún rồi mới bật lại, thay vì chỉ nhích một chút.
  val wait=if(down || !motion)0L else SHOWN-(now-downAt)
  if(wait>0)postDelayed(rebound,wait) else pose(down)
 }
 private var motion=true
 private val rebound=Runnable{pose(false)}
 private fun pose(down:Boolean){
  animate().cancel()
  if(!motion){alpha=if(down).65f else 1f;return}
  val a=animate()
  if(glassSpring>=0f && press!=PressLayer.OFF){
   val s=if(down)1f-.085f*glassSpring else 1f
   a.scaleX(s).scaleY(s).translationY(if(down)resources.displayMetrics.density*glassSpring else 0f)
    .setDuration(if(down)42L else 164L).setInterpolator(if(down)ease else android.view.animation.OvershootInterpolator(2.1f*glassSpring)).start()
   return
  }
  when(press){
   PressLayer.OFF->{alpha=if(down).65f else 1f}
   // Nảy: phồng lên khi chạm, thả ra thì bật về quá đà một chút.
   PressLayer.BOUNCE->a.scaleX(if(down)1.085f else 1f).scaleY(if(down)1.085f else 1f).alpha(1f).setDuration(if(down)42L else 175L)
    .setInterpolator(if(down)ease else over).start()
   PressLayer.SINK->a.translationY(if(down)resources.displayMetrics.density*4 else 0f).alpha(if(down).85f else 1f).setDuration(if(down)35L else 110L).setInterpolator(if(down)ease else settle).start()
   PressLayer.DIP->a.scaleX(if(down).94f else 1f).scaleY(if(down).94f else 1f).alpha(if(down).78f else 1f).setDuration(if(down)35L else 110L).setInterpolator(if(down)ease else settle).start()
   // Các hiệu ứng còn lại nằm trên lớp phủ, phím chỉ mờ nhẹ.
   else->a.alpha(if(down).82f else 1f).setDuration(if(down)32L else 90L).setInterpolator(ease).start()
  }
 }
 /** Quầng sáng hoặc tối quanh chữ khi nền là ảnh, 0 là không có. */
 var halo=0
  set(value){field=value;if(value==0)setShadowLayer(0f,0f,0f,0) else setShadowLayer(3*resources.displayMetrics.density,0f,0f,value)}
 /** Ký hiệu phụ ở góc phím (giao diện BlackBerry). Nhường chỗ khi phím có từ gợi ý. */
 var legend=""
 var compactLegend=false
 /** Ký hiệu phụ nằm ở góc phải, theo màu chữ của phím. Tắt thì nằm giữa mép trên. */
 var aside=false
 private val small by lazy{Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;color=0xffb9bcc2.toInt();textSize=(if(compactLegend)8f else 10.5f)*resources.displayMetrics.density}}
 /** Từ gợi ý của phím, do [HintLayer] vẽ. */
 var prediction:String=""
  set(value){
   if(field==value)return
   field=value
   if(berry || legend.isNotEmpty() || symbol=="spaceMark")invalidate()
   contentDescription=if(value.isEmpty())label else "$label, vuốt lên chọn $value"
  }
 var label=""
  set(value){field=value;contentDescription=value}
 private var veil=1f
 /** Làm nhạt chữ trên phím, nền phím giữ nguyên. */
 fun fade(alpha:Float){if(alpha!=veil){veil=alpha;invalidate()}}
 override fun onDraw(c:Canvas){
  if(veil>=1f){face(c);return}
  val at=c.saveLayerAlpha(scrollX.toFloat(),scrollY.toFloat(),(scrollX+width).toFloat(),(scrollY+height).toFloat(),(255*veil).toInt().coerceIn(0,255))
  face(c)
  c.restoreToCount(at)
 }
 private fun mic(c:Canvas){
  c.drawRoundRect(-3.6f,-9.5f,3.6f,3f,3.6f,3.6f,ink)
  c.drawArc(-7.5f,-7f,7.5f,6.5f,15f,150f,false,ink);c.drawLine(0f,6.5f,0f,10f,ink);c.drawLine(-4f,10f,4f,10f,ink)
 }
 private fun face(c:Canvas){
  if(symbol=="close"){
   drawClose(c,ink,scrollX+width/2f,scrollY+height/2f,minOf(15f*resources.displayMetrics.density,width*.44f,height*.44f),darkMode,if(isPressed)1f else 0f)
   return
  }
  if(symbol.isEmpty()){
   val lift=berry && (prediction.isNotEmpty() || alternate.isNotEmpty())
   val u=textSize*.041f
   // Chữ và micro đứng cạnh nhau, cả cụm nằm giữa phím.
   val beside=if(voice)u*22f else 0f
   val moved=lift || lean!=0f || voice
   if(moved){c.save();c.translate(width*lean-beside/2f,if(lift)height*.11f else 0f)}
   super.onDraw(c)
   if(moved)c.restore()
   if(voice){
    c.save();c.translate(scrollX+width/2f+paint.measureText(text.toString())/2f+u*1.5f,scrollY+height/2f+crown*.31f);c.scale(u,u)
    if(halo!=0)ink.setShadowLayer(3f,0f,0f,halo)
    ink.color=currentTextColor;ink.style=Paint.Style.STROKE;ink.strokeWidth=1.9f
    mic(c);c.restore()
   }
   if(alternate.isNotEmpty()){
    small.color=0xff909090.toInt()
    c.drawText(alternate,scrollX+width*.81f,scrollY+height*.27f,small)
   }
   if(cornerMark){
    val u=resources.displayMetrics.density
    c.save();c.translate(scrollX+width-10*u,scrollY+10*u);c.scale(u,u)
    ink.color=0xff999999.toInt();ink.style=Paint.Style.FILL
    for(y in -1..1)c.drawCircle(0f,y*4f,1.3f,ink)

    c.restore()
   }
   if(!hideLegend && legend.isNotEmpty() && prediction.isEmpty()){
    val d=resources.displayMetrics.density
    if(aside)small.color=currentTextColor and 0xffffff or 0x99000000.toInt()
    c.drawText(legend,scrollX+if(aside)width-d*10.5f else width/2f,scrollY+crown*.7f+d*(if(aside)17f else if(compactLegend)10f else 15f),small)
   }
   return
  }
  if(halo!=0)ink.setShadowLayer(3f,0f,0f,halo)
  val scale=resources.displayMetrics.density*(if(tool).82f else .90f)
  c.save()
  c.translate(scrollX+width/2f,scrollY+height/2f+crown*.31f);c.scale(scale,scale)
  ink.style=Paint.Style.FILL
  if(!berry && tool && symbol!="⋯"){
   ink.color=if(darkMode)0xff2d2d30.toInt() else -1
   c.drawCircle(0f,0f,19.5f,ink)
  }
  ink.color=currentTextColor
  ink.style=Paint.Style.STROKE;ink.strokeWidth=1.65f
  fun line(vararg pts:Float){
   path.reset();path.moveTo(pts[0],pts[1])
   for(i in 2 until pts.size step 2)path.lineTo(pts[i],pts[i+1])
   c.drawPath(path,ink)
  }
  if(berry && symbol=="pageMark"){
   ink.style=Paint.Style.FILL
   for(i in 0..1){
    ink.color=if((i==1)==isActivated)0xff0393cd.toInt() else 0xff505050.toInt()
    c.drawCircle(0f,if(i==0)-11f else 11f,3f,ink)
   }
   c.restore();return
  }
  if(berry && symbol in listOf("⇧","⌫","spaceMark","searchMark","smileMark","keyboardMark","abcMark")){
   ink.strokeCap=Paint.Cap.BUTT;ink.strokeJoin=Paint.Join.MITER
   when(symbol){
    "spaceMark"->if(prediction.isEmpty())line(-39f,4f,-39f,9f,39f,9f,39f,4f)
    "searchMark"->{c.drawCircle(-2f,-2f,7f,ink);ink.strokeWidth=3f;line(3f,3f,10f,10f)}
    "smileMark"->{c.drawCircle(0f,0f,9f,ink);c.drawArc(-5f,-4f,5f,5f,20f,140f,false,ink);c.drawPoint(-3f,-2f,ink);c.drawPoint(3f,-2f,ink)}
    "keyboardMark"->{c.drawRect(-9f,-5f,9f,5f,ink);for(i in -2..2)c.drawPoint(i*3f,-2f,ink);line(-6f,2f,6f,2f)}
    "abcMark"->{ink.style=Paint.Style.FILL;ink.textSize=11f;ink.textAlign=Paint.Align.CENTER;c.drawText("ABC",0f,4f,ink)}
    "⇧"->{if(isActivated)ink.style=Paint.Style.FILL_AND_STROKE
     line(-11f,2f,0f,-9f,11f,2f,5f,2f,5f,9f,-5f,9f,-5f,2f,-11f,2f)
     if(isSelected)line(-6f,-12f,6f,-12f)}
    "⌫"->{ink.style=Paint.Style.FILL;line(-14f,0f,-7f,-7f,14f,-7f,14f,7f,-7f,7f,-14f,0f)
     ink.color=Color.BLACK;ink.style=Paint.Style.STROKE;line(-2f,-4f,6f,4f);line(-2f,4f,6f,-4f)}
   }
   c.restore();return
  }
  when(symbol){
   "⇧"->{
    path.reset();path.moveTo(-2f,-9f);path.quadTo(0f,-11f,2f,-9f)
    path.lineTo(9f,-1f);path.quadTo(11f,1.5f,8f,1.5f);path.lineTo(4f,1.5f)
    path.lineTo(4f,7f);path.quadTo(4f,9f,2f,9f);path.lineTo(-2f,9f)
    path.quadTo(-4f,9f,-4f,7f);path.lineTo(-4f,1.5f);path.lineTo(-8f,1.5f)
    path.quadTo(-11f,1.5f,-9f,-1f);path.close()
    if(isActivated)ink.style=Paint.Style.FILL_AND_STROKE
    c.drawPath(path,ink)
    if(isSelected)c.drawLine(-4f,11f,4f,11f,ink)
   }
   "⌫"->{
    path.reset();path.moveTo(-11f,-1f);path.lineTo(-5f,-7f);path.quadTo(-4f,-8f,-2f,-8f)
    path.lineTo(9f,-8f);path.quadTo(12f,-8f,12f,-5f);path.lineTo(12f,5f)
    path.quadTo(12f,8f,9f,8f);path.lineTo(-2f,8f);path.quadTo(-4f,8f,-5f,7f)
    path.lineTo(-11f,1f);path.quadTo(-12f,0f,-11f,-1f);c.drawPath(path,ink)
    line(-1f,-3f,5f,3f);line(-1f,3f,5f,-3f)
   }
   "↵"->{
    line(-3f,-5f,-9f,1f,-3f,7f)
    path.reset();path.moveTo(-9f,1f);path.lineTo(4f,1f);path.quadTo(8f,1f,8f,-3f)
    path.lineTo(8f,-8f);c.drawPath(path,ink)
   }
   "▣"->{
    c.drawRoundRect(-8f,-9f,8f,9f,2.5f,2.5f,ink)
    line(-3.5f,-9f,-3.5f,-5f,3.5f,-5f,3.5f,-9f)
   }
   "⚙"->{
    path.reset()
    for(i in 0 until 24){
     val angle=i*PI/12
     val r=if(i%4==1 || i%4==2)10.0 else 8.0
     val x=(cos(angle)*r).toFloat();val y=(sin(angle)*r).toFloat()
     if(i==0)path.moveTo(x,y)else path.lineTo(x,y)
    }
    path.close();c.drawPath(path,ink);c.drawCircle(0f,0f,3.2f,ink)
   }
   "✓"->{
    ink.style=Paint.Style.FILL
    fun star(x:Float,y:Float,r:Float){
     path.reset();path.moveTo(x,y-r)
     path.quadTo(x+r*.25f,y-r*.2f,x+r,y);path.quadTo(x+r*.2f,y+r*.2f,x,y+r)
     path.quadTo(x-r*.25f,y+r*.2f,x-r,y);path.quadTo(x-r*.2f,y-r*.2f,x,y-r)
     c.drawPath(path,ink)
    }
    star(3f,-2f,8f);star(-5f,3f,6f);star(-5f,-8f,3f);star(8f,8f,3f)
   }
   "mic"->mic(c)
   "edit"->{line(0f,-9f,0f,9f);line(-3.5f,-10f,0f,-8.5f,3.5f,-10f);line(-3.5f,10f,0f,8.5f,3.5f,10f);line(-6f,-3.5f,-9.5f,0f,-6f,3.5f);line(6f,-3.5f,9.5f,0f,6f,3.5f)}
   "snip"->{
    path.reset();path.moveTo(-6f,-9.5f);path.lineTo(6f,-9.5f);path.lineTo(6f,9.5f);path.lineTo(0f,5f);path.lineTo(-6f,9.5f);path.close();c.drawPath(path,ink)
    line(-2.5f,-4f,2.5f,-4f);line(-2.5f,0f,2.5f,0f)
   }
   // Chữ a có dấu mũ và dấu sắc.
   "tone"->{c.drawCircle(-1.2f,4.6f,4.6f,ink);line(3.4f,0f,3.4f,9.4f);line(-5f,-3.6f,-1.2f,-6.8f,2.6f,-3.6f);line(3.4f,-7.4f,6.6f,-10.6f)}
   "float"->{c.drawRoundRect(-10f,-8f,10f,8f,2.6f,2.6f,ink);ink.style=Paint.Style.FILL;c.drawRoundRect(-1f,0f,7.5f,5.5f,1.6f,1.6f,ink)}
   // Khung có mũi tên hai đầu: kéo cao thấp.
   "size"->{c.drawRoundRect(-10f,-2f,10f,9f,2.6f,2.6f,ink);line(0f,-10.5f,0f,5.5f);line(-3f,-7.5f,0f,-10.5f,3f,-7.5f);line(-3f,2.5f,0f,5.5f,3f,2.5f)}
   "flag"->{line(-6f,10f,-6f,-9f);path.reset();path.moveTo(-6f,-8.5f);path.quadTo(-1f,-11.5f,2f,-8.5f);path.quadTo(5f,-6f,8f,-8f);path.lineTo(8f,1f);path.quadTo(5f,3f,2f,1f);path.quadTo(-1f,-2f,-6f,1f);c.drawPath(path,ink)}
   "⋯"->{ink.style=Paint.Style.FILL;for(i in -1..1)c.drawCircle(i*6.5f,0f,1.65f,ink)}
  }
  c.restore()
 }
 private companion object{const val SHOWN=48L}
}
