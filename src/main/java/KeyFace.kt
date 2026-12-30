package vn.labansung

import android.content.Context
import android.graphics.*
import android.widget.TextView
import kotlin.math.*

private val ease=android.view.animation.DecelerateInterpolator()
private val over=android.view.animation.OvershootInterpolator(3f)
private val settle=android.view.animation.DecelerateInterpolator(1.8f)

/** Nhịp của vệt vàng trên hình micro. */
object GleamCurve{
 /** Một lượt lướt, mili giây. */
 const val LAST=900f
 /** Nghỉ 5 tới 9 giây giữa hai lượt. */
 fun gap(luck:Float)=5000L+(4000*luck.coerceIn(0f,1f)).toLong()
 /** Chỗ của dải sáng theo đơn vị hình vẽ: bắt đầu và kết thúc đều nằm ngoài hình micro. */
 fun x(t:Float):Float{val v=t.coerceIn(0f,1f);return -20f+40f*v*v*(3-2*v)}
}

/** Icons drawn at a common 24-unit scale. The entire cell accepts touch events. */
class KeyFace(ctx:Context,val symbolName:String,private val darkMode:Boolean):TextView(ctx){
 private val symbol get()=symbolName
 /** Dời hình và chữ theo chiều dọc, tính theo phần chiều cao mặt phím. */
 var drop=0f
 /** Nét của hình: 1 là chuẩn. */
 var bold=1f
 var grow=1f
 /** Chỗ đặt chữ của vỏ Berry. Ảnh mẫu không căn đều: hàng trên thấp xuống nhường chỗ cho số, hai hàng dưới nhích lên. */
 fun berry(k:String){
  drop=when{legend.isNotEmpty()->.069f;k in "asdfghjkl"->.02f;k.length==1 && k[0] in 'a'..'z' || k=="⇧" || k=="⌫"->-.04f;k==","->.005f;k=="."->.03f;k=="↵" || k=="ABC" || k=="!#1"->-.115f;else->0f}
  if(k=="⇧")bold=1.12f
  if(k=="↵"){grow=1.2f;bold=.92f}
 }
 /** Có hình micro nhỏ bên phải chữ: phím này giữ để nói. */
 var voice=false
 /** Thỉnh thoảng có vệt vàng lướt qua nét của hình micro. */
 var gleam=false
  set(value){if(field!=value){field=value;rest()}}
 private var shine:LinearGradient?=null
 private val slide=Matrix()
 private var shineAt=-1L
 private val spark=Runnable{
  if(gleam && voice && isShown && android.animation.ValueAnimator.areAnimatorsEnabled()){shineAt=0L;invalidate()} else rest()
 }
 /** Hẹn lượt lướt kế tiếp, cách nhau không đều cho tự nhiên. */
 private fun rest(){
  removeCallbacks(spark);shineAt=-1L
  if(gleam && isAttachedToWindow && windowVisibility==VISIBLE)postDelayed(spark,GleamCurve.gap(kotlin.random.Random.nextFloat()))
 }
 override fun onAttachedToWindow(){super.onAttachedToWindow();rest()}
 override fun onDetachedFromWindow(){removeCallbacks(spark);shineAt=-1L;super.onDetachedFromWindow()}
 override fun onWindowVisibilityChanged(visibility:Int){super.onWindowVisibilityChanged(visibility);rest()}
 /** Tô lại đúng các nét micro bằng dải vàng chéo, ngoài nét không có gì sáng lên. */
 private fun gild(c:Canvas){
  if(shineAt<0L)return
  val now=android.view.animation.AnimationUtils.currentAnimationTimeMillis()
  if(shineAt==0L)shineAt=now
  val t=(now-shineAt)/(GleamCurve.LAST*animScale())
  if(t>=1f){rest();return}
  val band=shine?:LinearGradient(-6f,-3f,6f,3f,
   if(darkMode)intArrayOf(0x00ffc94d,0xffffc94d.toInt(),0xfffff3c4.toInt(),0xffffc94d.toInt(),0x00ffc94d)
   else intArrayOf(0x00f0a000,0xfff0a000.toInt(),0xffffd34d.toInt(),0xfff0a000.toInt(),0x00f0a000),
   floatArrayOf(0f,.3f,.5f,.7f,1f),Shader.TileMode.CLAMP).also{shine=it}
  slide.setTranslate(GleamCurve.x(t),0f);band.setLocalMatrix(slide)
  ink.clearShadowLayer();ink.color=Color.BLACK;ink.shader=band;ink.strokeWidth=2.1f
  mic(c)
  ink.shader=null
  postInvalidateOnAnimation()
 }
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
   if(legend.isNotEmpty())invalidate()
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
   val u=textSize*.041f
   // Chữ và micro đứng cạnh nhau, cả cụm nằm giữa phím.
   val beside=if(voice)u*22f else 0f
   val moved=drop!=0f || lean!=0f || voice
   if(moved){c.save();c.translate(width*lean-beside/2f,height*drop)}
   super.onDraw(c)
   if(moved)c.restore()
   if(voice){
    c.save();c.translate(scrollX+width/2f+paint.measureText(text.toString())/2f+u*1.5f,scrollY+height/2f+crown*.31f+height*drop);c.scale(u,u)
    if(halo!=0)ink.setShadowLayer(3f,0f,0f,halo)
    ink.color=currentTextColor;ink.style=Paint.Style.STROKE;ink.strokeWidth=1.9f
    mic(c);gild(c);c.restore()
   }
   if(legend.isNotEmpty() && prediction.isEmpty()){
    val d=resources.displayMetrics.density
    if(aside)small.color=currentTextColor and 0xffffff or 0x99000000.toInt()
    // Vỏ Berry in số lớn hơn và sát góc phải như ảnh mẫu.
    if(crown>0f && !compactLegend)small.textSize=11.4f*d
    c.drawText(legend,scrollX+if(aside)width-d*(if(crown>0f)8.6f else 10.5f) else width/2f,scrollY+crown*.7f+d*(if(aside)17f else if(compactLegend)10f else 15f),small)
   }
   return
  }
  if(halo!=0)ink.setShadowLayer(3f,0f,0f,halo)
  val scale=resources.displayMetrics.density*(if(tool).82f else .90f*grow)
  c.save()
  c.translate(scrollX+width/2f,scrollY+height/2f+crown*.31f+height*drop);c.scale(scale,scale)
  ink.style=Paint.Style.FILL
  if(tool && symbol!="⋯"){
   ink.color=if(darkMode)0xff2d2d30.toInt() else -1
   c.drawCircle(0f,0f,19.5f,ink)
  }
  ink.color=currentTextColor
  ink.style=Paint.Style.STROKE;ink.strokeWidth=1.65f*bold
  fun line(vararg pts:Float){
   path.reset();path.moveTo(pts[0],pts[1])
   for(i in 2 until pts.size step 2)path.lineTo(pts[i],pts[i+1])
   c.drawPath(path,ink)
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
