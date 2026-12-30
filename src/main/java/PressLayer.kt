package vn.labansung

import android.graphics.*
import android.view.*
import kotlin.math.*

/** Hiệu ứng khi bấm phím, vẽ trên một lớp phủ không nhận chạm nên không làm chậm phím. */
class PressLayer(private val board:ViewGroup):View(board.context){
 private class Fx(val kind:Int,val key:View,val x:Float,val y:Float,val box:RectF,val text:String,val seed:Int){
  val start=frameTime()
  /** Lúc nhấc tay, 0 là còn giữ. Chỉ bóng chữ cần biết. */
  var freed=0L
  var brief=false
  var shine:Shader?=null
 }
 private val u=resources.displayMetrics.density
 private val list=ArrayList<Fx>()
 private val fill=Paint(Paint.ANTI_ALIAS_FLAG)
 private val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE}
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
 private val rect=Rect()
 private val hsv=floatArrayOf(0f,.72f,1f)
 private var count=0
 var dark=false
 init{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
  board.overlay.add(this);lively(this)
  board.addOnLayoutChangeListener{_,l,t,r,b,_,_,_,_->layout(0,0,r-l,b-t)}
 }
 fun clear(){list.clear();badge="";badgeShow.jump(0f);invalidate()}
 /** Nhấc tay khỏi [key]: bóng chữ đang hiện bắt đầu tan. [brief] thì tan ngay, dù mới hiện. */
 fun release(key:View,brief:Boolean=false){
  val now=frameTime()
  for(f in list)if(f.key===key){if(f.freed==0L)f.freed=now;if(brief)f.brief=true}
  if(list.isNotEmpty())postInvalidateOnAnimation()
 }
 /** Đưa khung của [key] vào [rect], tính trong bàn phím. Nút của thanh công cụ nằm ngoài khung phím thì trả về false. */
 private fun find(key:View):Boolean{
  var v:ViewParent?=key.parent
  while(v!=null && v!==board)v=v.parent
  if(v==null)return false
  key.getDrawingRect(rect);board.offsetDescendantRectToMyCoords(key,rect)
  return true
 }
 /** [x], [y] là chỗ ngón tay chạm, tính trong phím. [hold] thì bóng chữ ở lại tới khi gọi [release], không thì tự tan. */
 fun play(kind:Int,key:View,x:Float,y:Float,text:String,hold:Boolean=false){
  if(kind !in OVERLAY || !key.isAttachedToWindow || !android.animation.ValueAnimator.areAnimatorsEnabled() || !find(key))return
  if(list.size>=10)list.removeAt(0)
  if(kind==BUBBLE)release(key)
  list.add(Fx(kind,key,rect.left+x,rect.top+y,RectF(rect),text,count++).apply{if(!hold)freed=start+90_000_000L})
  postInvalidateOnAnimation()
 }
 private fun hue(h:Float):Int{hsv[0]=(h%360+360)%360;return Color.HSVToColor(hsv)}
 /** Viên chữ nhỏ trên một phím, cho biết kéo tới đâu rồi: đang chọn xóa mấy từ. */
 private var badge=""
 private var badgeKey:View?=null
 private val badgeShow=Spring(0f)
 private val badgePop=Spring(0f)
 private var badgeOn=false
 private var last=0L
 /** Hiện [text] trên [key], chuỗi rỗng thì ẩn. */
 fun tell(key:View,text:String){
  if(text.isEmpty()){if(badgeOn){badgeOn=false;postInvalidateOnAnimation()};return}
  if(badgeOn && badge==text && badgeKey===key)return
 if(badgeOn)badgePop.v=3f
  badge=text;badgeKey=key;badgeOn=true
  if(!android.animation.ValueAnimator.areAnimatorsEnabled())badgeShow.jump(1f)
  postInvalidateOnAnimation()
 }
 override fun onDraw(c:Canvas){
  if(list.isEmpty() && !badgeOn && badgeShow.x==0f){last=0L;return}
  val now=frameTime()
  val dt=frameStep(last,now);last=now
  var busy=false
  val slow=pace()
  val each=list.iterator()
  while(each.hasNext()){
   val f=each.next()
   val age=(now-f.start)/1e9f
   if(f.kind==BUBBLE){if(!bubble(c,f,age,now))each.remove() else if(age<.2f || f.freed!=0L)busy=true;continue}
   val t=age/slow/when(f.kind){SPARK->.40f;GLOW->.21f;RIPPLE->.34f;FIREWORK->.58f;HEART->.8f;SOAP->.85f;PETAL->.9f;BOLT->.32f;INK->.46f;SHEEN->.36f;SPREAD->.46f;SNOW->.95f;EMBER->.62f;else->.31f}
   if(t>=1f){each.remove();continue}
   busy=true
   paint(c,f,max(0f,t))
  }
  if(badge(c,dt))busy=true
  if(busy)postInvalidateOnAnimation() else last=0L
 }
 private val spot=Matrix()
 /** Quầng sáng dựng một lần rồi phóng to thu nhỏ, đổi khi đổi sáng tối. */
 private var halo:Shader?=null
 private var haloDark=false
 private fun paint(c:Canvas,f:Fx,t:Float){
  val out=1-(1-t).pow(3)
  val fade=(255*(1-t)*(1-t)).toInt()
  when(f.kind){
   GLOW->{
    if(halo==null || haloDark!=dark){
     val color=if(dark)0xff8fc2ff.toInt() else 0xff3d86ff.toInt()
     haloDark=dark;halo=RadialGradient(0f,0f,1f,intArrayOf(color,color and 0x66ffffff,color and 0xffffff),floatArrayOf(0f,.45f,1f),Shader.TileMode.CLAMP)
    }
    val r=max(f.box.width().coerceAtMost(90*u),f.box.height())*(.6f+.35f*out)
    val y=f.y.coerceIn(f.box.top,f.box.bottom)
    spot.setScale(r,r);spot.postTranslate(f.x,y);halo!!.setLocalMatrix(spot)
    fill.shader=halo;fill.alpha=(fade*.56f).toInt();c.drawCircle(f.x,y,r,fill);fill.shader=null
   }
   RIPPLE->for(n in 0..1){
    val q=(t-n*.16f)/.84f
    if(q>0f){
     line.shader=null;line.strokeWidth=(3.2f-2.2f*q)*u;line.color=if(dark)-1 else 0xff2f6bff.toInt();line.alpha=(200*(1-q)*(1-q)).toInt()
     val r=(4+40*(1-(1-q).pow(3)))*u
     c.drawOval(f.x-r*1.12f,f.y-r*.86f,f.x+r*1.12f,f.y+r*.86f,line)
    }
   }
   SPARK->for(n in 0 until 8){
    val a=(n*45+f.seed*17)*PI.toFloat()/180
    val d=(14+((n*7+f.seed)%5)*6)*u*out
    fill.color=hue(165f+n*9f+(f.seed%5)*6);fill.alpha=fade
    val x=f.box.centerX()+cos(a)*d*1.15f;val y=f.box.centerY()+sin(a)*d+14*u*t*t
    val r=(2.3f-1.6f*t)*u
    c.drawCircle(x,y,r,fill)
    if(n%2==0){
     fill.strokeWidth=r*.6f;c.drawLine(x-r*2,y,x+r*2,y,fill);c.drawLine(x,y-r*2,x,y+r*2,fill)
    }
   }
   NEON->{
    val b=f.box;val h=f.seed*37f
    line.strokeWidth=2.4f*u
    line.shader=f.shine?:LinearGradient(b.left,b.top,b.right,b.bottom,intArrayOf(hue(h),hue(h+90),hue(h+200)),null,Shader.TileMode.CLAMP).also{f.shine=it}
    for(n in 0..2){
     val g=(-3f+n*2.4f+3*out)*u
     line.alpha=(fade*(1f-.32f*n)).toInt()
     c.drawRoundRect(b.left-g,b.top-g,b.right+g,b.bottom+g,11*u+g,11*u+g,line)
    }
    line.shader=null
   }
   FIREWORK->{
    val cx=f.box.centerX();val cy=f.box.centerY()
    for(n in 0 until 14){
     val a=(n*360f/14+rnd(f.seed,n)*16)*PI.toFloat()/180
     val far=(26+20*rnd(f.seed+3,n))*u
     val d=far*out;val e=far*(1-(1-max(0f,t-.13f)).pow(3));val fall=20*u*t*t
     line.shader=null;line.strokeCap=Paint.Cap.ROUND;line.strokeWidth=(2.6f-1.6f*t)*u
     line.color=hue(f.seed*47f+(if(n%2==0)0f else 38f));line.alpha=fade
     c.drawLine(cx+cos(a)*e,cy+sin(a)*e+fall*.7f,cx+cos(a)*d,cy+sin(a)*d+fall,line)
     // Đầu tia lóe sáng rồi tắt so le.
     if((t*22+n).toInt()%3!=0){fill.color=if(dark)0xfffff6d8.toInt() else 0xffffb52e.toInt();fill.alpha=fade;c.drawCircle(cx+cos(a)*d,cy+sin(a)*d+fall,(1.9f-t)*u,fill)}
    }
    line.strokeCap=Paint.Cap.BUTT
   }
   HEART->for(n in 0 until 5){
    val q=((t-n*.07f)/.72f).coerceIn(0f,1f);if(q<=0f || q>=1f)continue
    val s=(5.5f+4.5f*rnd(f.seed,n))*u*min(1f,q*5)
    val x=f.box.centerX()+fan(f.seed+7,n,5)*f.box.width()*1.5f+sin(q*6f+n)*5*u;val y=f.box.centerY()-(10+44*q)*u
    fill.color=TINTS[(n+f.seed)%TINTS.size];fill.alpha=(255*(1-q*q)).toInt()
    c.save();c.translate(x,y);c.rotate(sin(q*5f+n)*16f);c.scale(s,s);c.drawPath(heart,fill);c.restore()
   }
   SOAP->for(n in 0 until 7){
    val q=((t-n*.05f)/.7f).coerceIn(0f,1f);if(q<=0f || q>=1f)continue
    val r=(3.5f+5.5f*rnd(f.seed,n))*u*min(1f,q*4)*(if(q>.88f)1+(q-.88f)*3 else 1f)
    val x=f.box.centerX()+fan(f.seed+5,n,7)*f.box.width()*1.6f+sin(q*5+n*2)*4*u;val y=f.box.centerY()+8*u-(16+44*rnd(f.seed+9,n))*u*q
    val a=if(q>.88f)(1-q)/.12f else 1f
    fill.color=hue(185f+n*22f);fill.alpha=((if(dark)58 else 46)*a).toInt();c.drawCircle(x,y,r,fill)
    line.shader=null;line.strokeWidth=1.1f*u;line.color=hue(195f+n*24f);line.alpha=(225*a).toInt();c.drawCircle(x,y,r,line)
    fill.color=-1;fill.alpha=(235*a).toInt();c.drawCircle(x-r*.35f,y-r*.38f,r*.2f,fill)
   }
   PETAL->for(n in 0 until 8){
    val q=((t-n*.035f)/.76f).coerceIn(0f,1f);if(q<=0f || q>=1f)continue
    val s=(4.5f+3f*rnd(f.seed,n))*u
    val lift=1-(1-min(1f,q*2.6f)).pow(2)
    val x=f.box.centerX()+fan(f.seed+2,n,8)*82*u*lift+sin(q*7+n)*6*u;val y=f.box.centerY()-22*u*lift+46*u*q*q
    c.save();c.translate(x,y);c.rotate(rnd(f.seed+4,n)*360+q*300*(if(n%2==0)1 else -1));c.scale(s,s*(.45f+.55f*abs(cos(q*6+n))))
    fill.color=if(n%3==0)0xffffc2d6.toInt() else if(n%3==1)0xffff8fb4.toInt() else 0xfff5648f.toInt();fill.alpha=(255*(1-q*q*q)).toInt()
    c.drawPath(petal,fill);c.restore()
   }
   BOLT->{
    val cx=f.box.centerX();val cy=f.box.centerY();val step=(t*9).toInt()
    if(step%3!=2)for(n in 0 until 4){
     val a=(n*90+f.seed*31+20+step*9)*PI.toFloat()/180
     path.reset();path.moveTo(cx+cos(a)*6*u,cy+sin(a)*6*u)
     for(k in 1..5){
      val d=(6+9.5f*k)*u;val off=(rnd(f.seed+step*13+n,k)-.5f)*15*u
      path.lineTo(cx+cos(a)*d-sin(a)*off,cy+sin(a)*d+cos(a)*off)
     }
     line.shader=null;line.strokeJoin=Paint.Join.ROUND
     line.color=if(dark)0xff6f7bff.toInt() else 0xff5b3df0.toInt();line.alpha=(fade*.45f).toInt();line.strokeWidth=5.5f*u;c.drawPath(path,line)
     line.color=if(dark)0xffd8f1ff.toInt() else 0xff2a7bff.toInt();line.alpha=fade;line.strokeWidth=1.6f*u;c.drawPath(path,line)
    }
   }
   INK->{
    val color=if(dark)0xff5cc8ff.toInt() else 0xff2036a8.toInt()
    val r=(9+17*out)*u
    path.reset()
    for(k in 0..24){
     val a=k*PI.toFloat()/12;val w=r*(1+.16f*sin(a*3+f.seed)+.1f*sin(a*5+f.seed*2))
     if(k==0)path.moveTo(f.x+cos(a)*w,f.y+sin(a)*w) else path.lineTo(f.x+cos(a)*w,f.y+sin(a)*w)
    }
    path.close();fill.color=color;fill.alpha=(fade*.55f).toInt();c.drawPath(path,fill)
    for(n in 0 until 7){
     val a=(n*51+f.seed*23)*PI.toFloat()/180;val d=r+(5+17*rnd(f.seed,n))*u*out
     fill.alpha=(fade*.7f).toInt();c.drawCircle(f.x+cos(a)*d,f.y+sin(a)*d,(1.3f+2.4f*rnd(f.seed+1,n))*u*(1-.5f*t),fill)
    }
   }
   SHEEN->{
    val b=f.box;val w=b.width()*.55f
    val x=b.left-w+(b.width()+2*w)*(1-(1-t).pow(2))
    val color=if(dark)-1 else 0xff6fb7ff.toInt()
    if(f.shine==null)f.shine=LinearGradient(0f,0f,w,0f,intArrayOf(color and 0xffffff,color,color and 0xffffff),null,Shader.TileMode.CLAMP)
    spot.setSkew(-.35f,0f);spot.postTranslate(x+.35f*b.centerY(),0f);f.shine!!.setLocalMatrix(spot)
    fill.color=Color.BLACK;fill.shader=f.shine;fill.alpha=(190*min(1f,3*(1-t))).toInt()
    c.drawRoundRect(b.left+2*u,b.top+4*u,b.right-2*u,b.bottom-4*u,7*u,7*u,fill);fill.shader=null
   }
   SPREAD->{
    val near=130*u;val front=near*1.25f*out
    fill.color=if(dark)0xff8fc2ff.toInt() else 0xff3d86ff.toInt()
    for(i in 0 until board.childCount){
     val row=board.getChildAt(i) as? ViewGroup?:continue
     if(row.top>f.y+near || row.bottom<f.y-near)continue
     for(j in 0 until row.childCount){
      val k=row.getChildAt(j) as? KeyFace?:continue
      val x=row.left+k.left+k.width/2f;val y=row.top+k.top+k.height/2f
      val d=hypot(x-f.box.centerX(),y-f.box.centerY())
      if(d>near)continue
      // Phím sáng lên khi sóng đi tới, càng xa càng nhạt.
      val glow=(1-abs(d-front)/(38*u)).coerceIn(0f,1f)*(1-d/near)*(1-t*.5f)
      if(glow<.02f)continue
      fill.alpha=(170*glow).toInt()
      c.drawRoundRect(row.left+k.left+2.5f*u,row.top+k.top+4*u,row.left+k.right-2.5f*u,row.top+k.bottom-4*u,7*u,7*u,fill)
     }
    }
   }
   SNOW->for(n in 0 until 8){
    val q=((t-n*.03f)/.8f).coerceIn(0f,1f);if(q<=0f || q>=1f)continue
    val s=(4.6f+3.6f*rnd(f.seed,n))*u;val lift=1-(1-min(1f,q*2.4f)).pow(2)
    val x=f.box.centerX()+fan(f.seed+6,n,8)*92*u*lift+sin(q*5+n*1.7f)*7*u;val y=f.box.centerY()-(12+14*rnd(f.seed+8,n))*u*lift+40*u*q*q
    line.shader=null;line.strokeCap=Paint.Cap.ROUND;line.strokeWidth=1.25f*u;line.color=if(dark)0xffeaf6ff.toInt() else 0xff4c9be8.toInt();line.alpha=(255*(1-q*q)).toInt()
    c.save();c.translate(x,y);c.rotate(q*150*(if(n%2==0)1 else -1)+n*20)
    repeat(3){
     c.drawLine(-s,0f,s,0f,line)
     for(e in -1..1 step 2){c.drawLine(e*s*.55f,0f,e*s*.85f,s*.32f,line);c.drawLine(e*s*.55f,0f,e*s*.85f,-s*.32f,line)}
     c.rotate(60f)
    }
    c.restore();line.strokeCap=Paint.Cap.BUTT
   }
   EMBER->for(n in 0 until 14){
    val q=((t-n*.018f)/.74f).coerceIn(0f,1f);if(q<=0f || q>=1f)continue
    val x=f.box.centerX()+fan(f.seed,n,14)*f.box.width()*(1-.45f*q)+sin(q*8+n)*3*u
    val y=f.box.bottom-8*u-(26+34*rnd(f.seed+1,n))*u*(1-(1-q).pow(2))
    val r=(4.6f*(1-q)+.7f)*u
    // Vàng ở gốc, cam rồi đỏ khi bay lên.
    fill.color=Skin.blend(if(q<.4f)0xffffe27a.toInt() else 0xffff9a2e.toInt(),if(q<.4f)0xffff9a2e.toInt() else 0xffe0342a.toInt(),if(q<.4f)q/.4f else (q-.4f)/.6f)
    fill.alpha=(80*(1-q)).toInt();c.drawCircle(x,y,r*2f,fill)
    fill.alpha=(245*(1-q*q)).toInt();c.drawCircle(x,y,r,fill)
   }
  }
 }
 private val path=Path()
 private val heart=Path().apply{moveTo(0f,.9f);cubicTo(-1.5f,-.1f,-.95f,-1.1f,0f,-.35f);cubicTo(.95f,-1.1f,1.5f,-.1f,0f,.9f);close()}
 private val petal=Path().apply{moveTo(0f,1f);cubicTo(-1f,.3f,-.7f,-.9f,-.12f,-.95f);lineTo(0f,-.72f);lineTo(.12f,-.95f);cubicTo(.7f,-.9f,1f,.3f,0f,1f);close()}
 /** Rải đều [of] hạt từ -0,5 tới 0,5, mỗi hạt lệch ngẫu nhiên trong phần của nó để không dồn cục. */
 private fun fan(seed:Int,n:Int,of:Int)=((n*3+seed)%of+.15f+.7f*rnd(seed,n))/of-.5f
 /** Số giả ngẫu nhiên từ 0 tới 1, cùng [a], [b] thì luôn như nhau nên hạt không nhảy giữa các khung hình. */
 private fun rnd(a:Int,b:Int):Float{var h=a*73856093 xor b*19349663;h=(h xor (h ushr 13))*1274126177;return ((h xor (h ushr 16)) and 0xffff)/65536f}
 /** Bóng chữ ở lại chừng nào ngón tay còn giữ phím. Trả về false khi đã tan hết. */
 private fun bubble(c:Canvas,f:Fx,age:Float,now:Long):Boolean{
  if(f.text.isEmpty())return false
  // Chạm rất nhanh thì vẫn cho thấy chữ đủ lâu để đọc.
  val gone=if(f.freed==0L)0f else ((now-(if(f.brief)f.freed else max(f.freed,f.start+150_000_000L)))/1e9f/.12f)
  if(gone>=1f)return false
  val a=1-gone.coerceIn(0f,1f)
  val t=(age/.13f).coerceIn(0f,1f)
  val pop=(.55f+.45f*(1-(1-t).pow(3))+.07f*sin(t*PI.toFloat()))*(.9f+.1f*a)
  val r=24*u;val cx=f.box.centerX().coerceIn(r+u,max(r+u,width-r-u));val cy=max(r+u,f.box.top-14*u)
  c.save();c.scale(pop,pop,cx,min(f.box.centerY(),cy+r))
  card(c,cx-r,cy-r,cx+r,cy+r,15*u,a)
  ink.textSize=29*u;ink.color=if(dark)-1 else 0xff151519.toInt();ink.alpha=(255*a).toInt()
  c.drawText(f.text,cx,cy-(ink.ascent()+ink.descent())/2,ink)
  c.restore()
  return true
 }
 /** Tấm nền nổi: bóng là vài lớp mờ chồng nhau, rẻ hơn làm nhòe ở từng khung hình. */
 private fun card(c:Canvas,l:Float,t:Float,r:Float,b:Float,round:Float,a:Float){
  fill.shader=null;fill.color=Color.BLACK
  for(n in 4 downTo 1){val g=n*1.1f*u;fill.alpha=((if(dark)24 else 11)*a).toInt();c.drawRoundRect(l-g,t-g+2*u,r+g,b+g+2*u,round+g,round+g,fill)}
  fill.color=if(dark)0xff4a4b52.toInt() else -1;fill.alpha=(250*a).toInt()
  c.drawRoundRect(l,t,r,b,round,round,fill)
 }
 private fun badge(c:Canvas,dt:Float):Boolean{
  val key=badgeKey?:return false
  badgeShow.step(if(badgeOn)1f else 0f,if(badgeOn)30f else 26f,dt)
  badgePop.bounce(0f,26f,.45f,dt)
  val a=badgeShow.x.coerceIn(0f,1f)
  if(!badgeOn && a==0f){badgeKey=null;badge="";return false}
  if(!key.isAttachedToWindow || !find(key)){badgeOn=false;badgeShow.jump(0f);badgeKey=null;return false}
  ink.textSize=16*u
  val w=ink.measureText(badge)/2+15*u;val h=18*u
  val cx=rect.exactCenterX().coerceIn(min(w*1.06f+6*u,width/2f),max(width-w*1.06f-6*u,width/2f));val cy=max(h+4*u,rect.top-14*u)+8*u*(1-a)
  val s=.9f+.1f*a+badgePop.x
  c.save();c.scale(s,s,cx,cy)
  card(c,cx-w,cy-h,cx+w,cy+h,h,a)
  ink.color=if(dark)0xffff9a90.toInt() else 0xffd02f28.toInt();ink.alpha=(255*a).toInt()
  c.drawText(badge,cx,cy-(ink.ascent()+ink.descent())/2,ink)
  c.restore()
  return badgeShow.x!=(if(badgeOn)1f else 0f) || badgePop.x!=0f || badgePop.v!=0f
 }
 companion object{
  const val DIP=0
  const val BOUNCE=1
  const val SINK=2
  const val GLOW=3
  const val RIPPLE=4
  const val SPARK=5
  const val NEON=6
  const val BUBBLE=7
  const val OFF=8
  // Số cũ giữ nguyên để lựa chọn đã lưu không đổi, hiệu ứng mới nối thêm vào sau.
  const val FIREWORK=9
  const val HEART=10
  const val SOAP=11
  const val PETAL=12
  const val BOLT=13
  const val INK=14
  const val SHEEN=15
  const val SPREAD=16
  const val SNOW=17
  const val EMBER=18
  private val OVERLAY=(GLOW..BUBBLE)+(FIREWORK..EMBER)
  private val TINTS=intArrayOf(0xffff4d6d.toInt(),0xffff7a9c.toInt(),0xffe8306a.toInt(),0xffff9ab8.toInt())
  /** Thứ tự bày trong Cài đặt, Tắt đứng cuối. */
  val order=(0 until OFF)+(FIREWORK..EMBER)+OFF
  val names=arrayOf("Nhún","Nảy","Chìm","Phát sáng","Gợn sóng","Hạt sáng","Viền neon","Bóng chữ","Tắt","Pháo hoa","Trái tim","Bong bóng","Cánh hoa","Tia điện","Giọt mực","Vệt sáng","Lan phím","Bông tuyết","Đốm lửa")
 }
}
