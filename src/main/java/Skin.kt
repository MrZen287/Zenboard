package vn.labansung

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.*

/** Màu và cách vẽ của một giao diện. [photo] là ảnh nền nếu có, [clear] là độ trong của nút (0 đặc, 1 trong hẳn). */
class Skin(val kind:Int,night:Boolean,val photo:Bitmap?,val clear:Float,private val focus:Float,
 private val shape:Int=0,
 /** Hệ số khoảng cách ngang và dọc giữa các nút, 1 là chuẩn. */
 val gapX:Float=1f,val gapY:Float=1f,accent:Int?=null,
 val glassStyle:Int=0,val frostAmount:Float=.42f,val bend:Float=.62f,val edge:Float=.58f,val spring:Float=.55f,val eco:Boolean=false,berryStyle:Int=0){
 /** Berry kiểu thanh kim loại: phím tách rời, thanh bạc giữa các hàng, chữ in hoa. */
 val metal=kind==BERRY && berryStyle==1
 var accent:Int?=accent
 private fun tint(base:Int,amount:Float)=accent?.let{blend(base,it,amount)}?:base
 /** Chữ sáng trên nền tối. Có ảnh nền thì theo độ sáng của ảnh để chữ luôn đọc được. */
 val dark=kind==GLASS && glassStyle==2 || kind==BERRY || (if(photo!=null)Photo.shade(photo)<.55f else night)
 val ink=if(kind==BERRY)0xffffffff.toInt() else if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 val ground:Int get()=tint(when(kind){
  BERRY->if(metal)0xff050505.toInt() else 0xff262626.toInt()
  GLASS->if(glassStyle==2)0xff030508.toInt() else if(dark)0xff10131f.toInt() else 0xffdfe6f4.toInt()
  else->if(dark)0xff010102.toInt() else 0xffe9eaf0.toInt()
 },if(dark).19f else .21f)
 val strip:Int get()=tint(when{
  photo!=null || kind==GLASS->if(glassStyle==2)0xff030508.toInt() else if(dark)0x66101218 else 0x66ffffff
  kind==BERRY->if(metal)0xff101010.toInt() else 0xff262626.toInt()
  dark->0xff17171a.toInt()
  else->0xffdcdee4.toInt()
 },.26f)
 private val picture=photo!=null || kind==GLASS
 val paper=if(picture)Paper() else null
 /** Nền đặc của thanh dán, hợp với mép trên của bàn phím. */
 val shelf:Int get(){
  val seen=photo?.let{Photo.top(it,focus)}?:ground
  return when{
   accent!=null->strip
   kind==BERRY && photo==null->if(metal)0xff141414.toInt() else 0xff262626.toInt()
   picture->blend(seen,if(dark)Color.BLACK else Color.WHITE,.35f)
   dark->0xff111216.toInt()
   else->0xffdfe1e8.toInt()
  }
 }
 /** Quầng quanh chữ để tách khỏi ảnh nền. */
 fun glow(v:KeyFace){
  if(photo==null)return
  v.halo=if(dark)Color.argb((90+120*clear).toInt(),0,0,0) else Color.argb((110+130*clear).toInt(),255,255,255)
 }

 /** Nền của bàn phím: ảnh người dùng chọn, hoặc dải màu mềm cho Liquid Glass. */
 inner class Paper:Drawable(){
  private val brush=Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
  private val move=Matrix()
  private var w=0
  private var h=0
  private var soft:Bitmap?=null
  /** Bản nhòe thu nhỏ [SHRINK] lần, để làm mặt kính của nút. */
  fun frost():Bitmap{
   soft?.let{return it}
   val b=Bitmap.createBitmap(max(2,w/SHRINK),max(2,h/SHRINK),Bitmap.Config.ARGB_8888)
   val c=Canvas(b)
   c.scale(b.width/max(1f,w.toFloat()),b.height/max(1f,h.toFloat()));scene(c)
   blur(b,(frostAmount*4+if(glassStyle==1)3 else 1).toInt())
   soft=b
   return b
  }
  override fun onBoundsChange(r:Rect){if(r.width()!=w || r.height()!=h){w=r.width();h=r.height();soft=null;still=null;stuck=false}}
  private var still:Bitmap?=null
  private var stuck=false
  /** Nền không ảnh gồm nhiều dải màu chồng nhau, vẽ sẵn một lần cỡ một nửa rồi chỉ dán lại ở mỗi khung hình. */
  private fun backdrop():Bitmap?{
   still?.let{return it}
   if(photo!=null || stuck)return null
   still=runCatching{
    val tape=Picture();val bw=max(2,w/2);val bh=max(2,h/2)
    val c=tape.beginRecording(bw,bh);c.scale(bw/w.toFloat(),bh/h.toFloat());scene(c);tape.endRecording()
    Bitmap.createBitmap(tape,bw,bh,Bitmap.Config.HARDWARE)
   }.getOrNull()
   stuck=still==null
   return still
  }
  private val whole=RectF()
  private fun scene(c:Canvas){
   val p=photo
   if(p!=null){
    val k=max(w/p.width.toFloat(),h/p.height.toFloat())
    move.setScale(k,k);move.postTranslate((w-p.width*k)/2,(h-p.height*k)*focus)
    c.drawBitmap(p,move,brush)
    if(kind==GLASS && glassStyle==2)c.drawColor(0xa3000710.toInt())
    return
   }
   c.drawColor(ground)
   fun blob(x:Float,y:Float,r:Float,color:Int){
    brush.shader=RadialGradient(x*w,y*h,r*w,color,color and 0xffffff,Shader.TileMode.CLAMP)
    c.drawRect(0f,0f,w.toFloat(),h.toFloat(),brush);brush.shader=null
   }
   fun wave(y:Float,rise:Float,thick:Float,from:Int,to:Int){
    val p=Path();val ww=w.toFloat();val hh=h.toFloat()
    p.moveTo(-10f,y*hh);p.cubicTo(ww*.3f,(y-rise)*hh,ww*.6f,(y+rise)*hh,ww+10,(y-rise*.4f)*hh)
    p.lineTo(ww+10,(y-rise*.4f+thick)*hh);p.cubicTo(ww*.65f,(y+rise+thick*1.6f)*hh,ww*.3f,(y-rise+thick*.7f)*hh,-10f,(y+thick)*hh);p.close()
    brush.shader=LinearGradient(0f,0f,ww,hh,from,to,Shader.TileMode.CLAMP);c.drawPath(p,brush);brush.shader=null
   }
   if(glassStyle==2){
    blob(.12f,.12f,.48f,0xff27364e.toInt());blob(.9f,.84f,.62f,0xff193c42.toInt())
    wave(.65f,-.26f,.12f,0x335883a3,0x093d5778)
   }else if(dark){
    blob(.08f,.05f,.55f,0xff2b55c8.toInt());blob(.95f,.2f,.5f,0xff7a35b8.toInt())
    blob(.35f,1f,.55f,0xff0f7f8c.toInt());blob(.85f,.95f,.4f,0xffb04468.toInt())
    wave(.2f,.22f,.16f,0x8c4f8dff.toInt(),0x40c06bff);wave(.52f,-.2f,.13f,0x5922d3c5,0x8cff6f9f.toInt());wave(.82f,.16f,.1f,0x8c6a5cff.toInt(),0x4d3fc8ff)
   }else{
    blob(.05f,.05f,.55f,0xff8fc0ff.toInt());blob(.95f,.15f,.5f,0xffd4b3ff.toInt())
    blob(.3f,1f,.5f,0xff9fe8dc.toInt());blob(.88f,.95f,.45f,0xffffc4b0.toInt())
    wave(.28f,.34f,.21f,0x625b9dff,0x45d79bff)
    wave(.29f,.34f,.012f,0x49ffffff,0x10ffffff)
    wave(.67f,-.36f,.24f,0x4866e0d2,0x6dff9fc0)
    wave(.68f,-.36f,.012f,0x2affffff,0x65ffffff)
   }
   if(glassStyle==1)c.drawColor(if(dark)0x44132330 else 0x45ffffff)
   accent?.let{c.drawColor((it and 0xffffff) or 0x48000000)}
  }
  fun recolor(){soft=null;still=null;stuck=false;invalidateSelf()}
  override fun draw(c:Canvas){
   if(w==0 || h==0)return
   c.save();c.clipRect(bounds);c.translate(bounds.left.toFloat(),bounds.top.toFloat())
   val b=if(c.isHardwareAccelerated)backdrop() else null
   if(b!=null){whole.set(0f,0f,w.toFloat(),h.toFloat());c.drawBitmap(b,null,whole,brush)} else scene(c)
   c.restore()
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.OPAQUE
 }

 /** Mặt phím. Vị trí của [owner] trong bàn phím quyết định phần nền nhìn thấy qua kính. */
 inner class Key(private val owner:View,private val special:Boolean,private val secure:Boolean,private val dx:Float,private val dy:Float,private val r:Float):Drawable(){
  private val u=owner.resources.displayMetrics.density
  private val fill=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val line=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{style=Paint.Style.STROKE}
  private val box=RectF()
  private val lens=Matrix()
  private var x=0f
  private var y=0f
  private var board:View?=null
  private fun locate(){
   x=0f;y=0f;board=null
   var v:View?=owner
   while(v!=null){
    if(v.background is Paper){board=v;return}
    x+=v.left;y+=v.top;v=v.parent as? View
   }
  }
  override fun draw(c:Canvas){
   box.set(bounds)
   if(box.isEmpty)return
   if(shape==BARE)box.inset(dx,dy) else when(kind){BERRY->if(metal)metal(c) else berry(c);GLASS->glass(c);else->flat(c)}
   if(secure){
    line.shader=null;line.strokeWidth=max(2f,1.2f*u);line.color=if(dark)0x8c6cb6ff.toInt() else 0x802f7bff.toInt()
    box.inset(line.strokeWidth/2,line.strokeWidth/2);form(c,corner(r),line)
   }
  }
  private val path=Path()
  private val radii=FloatArray(8)
  /** Độ bo góc theo hình dáng đã chọn, [own] là của riêng từng giao diện. */
  private fun corner(own:Float)=when(shape){SQUARE->1.5f*u;SOFT->min(box.width(),box.height())*.3f;PILL->min(box.width(),box.height())/2;LEAF->min(box.width(),box.height())*.46f;else->own}
  private fun form(c:Canvas,round:Float,paint:Paint){
   if(shape!=LEAF){c.drawRoundRect(box,round,round,paint);return}
   // Lá: hai góc chéo bo lớn, hai góc kia gần vuông.
   val small=min(round,3*u)
   for(i in 0..7)radii[i]=if(i<2 || i==4 || i==5)round else small
   path.reset();path.addRoundRect(box,radii,Path.Direction.CW);c.drawPath(path,paint)
  }
  private fun flat(c:Canvas){
   box.inset(dx,dy)
   fill.color=tint(if(special){if(dark)0xff17171a.toInt() else 0xffd3d4da.toInt()}else if(dark)0xff3a3a3d.toInt() else -1,if(special).30f else .11f)
   if(photo!=null)fill.alpha=(255*(1-clear)).toInt()
   form(c,corner(r),fill)
  }
  private var body:Shader?=null
  private var bodyTop=0f;private var bodyLow=0f
  /** Phím đen nổi nhẹ trên nền đen, chừa chỗ cho thanh kim loại ở mép trên của hàng. */
  private fun metal(c:Canvas){
   val crown=(owner as? KeyFace)?.crown?:0f
   box.set(box.left+1.4f*u*gapX,box.top+crown,box.right-1.4f*u*gapX,box.bottom-crown*.38f*gapY)
   if(box.isEmpty)return
   if(body==null || bodyTop!=box.top || bodyLow!=box.bottom){
    bodyTop=box.top;bodyLow=box.bottom
    body=LinearGradient(0f,box.top,0f,box.bottom,if(special)0xff0e0e0e.toInt() else 0xff353535.toInt(),if(special)0xff1b1b1b.toInt() else 0xff282828.toInt(),Shader.TileMode.CLAMP)
   }
   val round=corner(2.6f*u);val a=if(photo!=null)(255*(1-clear)).toInt().coerceIn(0,255) else 255
   if(owner.isPressed){fill.shader=null;fill.color=0xff1f5fd0.toInt()} else{fill.color=Color.BLACK;fill.shader=body}
   fill.alpha=a;form(c,round,fill);fill.shader=null
   // Mép trên bắt sáng, mép dưới tối đi.
   line.shader=null;line.strokeWidth=max(1f,.6f*u);line.color=0x2effffff
   c.drawLine(box.left+round,box.top+line.strokeWidth/2,box.right-round,box.top+line.strokeWidth/2,line)
  }
  private fun berry(c:Canvas){
   fill.shader=null
   fill.color=if(owner.isPressed)0xff0393cd.toInt() else if(special)0xff191919.toInt() else 0xff262626.toInt()
   if(photo!=null)fill.alpha=(255*(1-clear)).toInt().coerceIn(0,255)
   // Preserve the contiguous Holo keys at default spacing.
   val custom=shape!=0
   box.inset(if(custom)dx else max(0f,dx*(gapX-1f)),if(custom)dy else max(0f,dy*(gapY-1f)))
   val radius=corner(0f)
   form(c,radius,fill)
   if(!special && !custom){
    fill.color=0xff393939.toInt()
    c.drawRect(box.right-max(1f,.7f*u),box.top+7*u,box.right,box.bottom-5*u,fill)
   }
   fill.color=0xff3b3b3b.toInt()
   c.save()
   c.clipRect(box.left,box.top,box.right,box.top+min(3*u,box.height()))
   form(c,radius,fill)
   c.restore()
  }
  private var made=false
  private var frosty:Shader?=null;private var bent:Shader?=null;private var sheen:Shader?=null;private var gloss:Shader?=null;private var caustic:Shader?=null;private var groove:Shader?=null;private var rim:Shader?=null
  private var cx=0f;private var cy=0f;private var oldWidth=0f;private var oldHeight=0f
  private var lit:Bitmap?=null
  /** Dựng sẵn các lớp màu, chỉ làm lại khi phím đổi chỗ hoặc đổi cỡ. */
  private fun prepare(){
   val soft=(board?.background as? Paper)?.frost()
   if(made && soft===lit && cx==x+box.left && cy==y+box.top && oldWidth==box.width() && oldHeight==box.height())return
   made=true;lit=soft;cx=x+box.left;cy=y+box.top;oldWidth=box.width();oldHeight=box.height()
   if(soft!=null){
    lens.setScale(board!!.width/soft.width.toFloat(),board!!.height/soft.height.toFloat());lens.postTranslate(-x,-y)
    frosty=BitmapShader(soft,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply{setLocalMatrix(lens)}
    // Lớp viền dự phòng khi không dùng shader GPU.
    lens.postScale(1f-.28f*bend,1f-.28f*bend,box.centerX(),box.centerY())
    bent=BitmapShader(soft,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply{setLocalMatrix(lens)}
   }else{frosty=null;bent=null}
   optic=if(!eco && android.os.Build.VERSION.SDK_INT>=33 && frosty!=null && bend>0f)
    runCatching{GlassLens.create(frosty!!,box,corner(min(box.height()/2,14*u)),bend,edge,dark)}.getOrNull() else null
   // Thân kính gần như trong suốt, chỉ hơi đục ở đáy để đọc được chữ.
   val tint=(1-clear)*(if(special).7f else 1f)
   val top=if(dark)Color.argb((46*tint+8).toInt(),255,255,255) else Color.argb((120*tint+18).toInt(),255,255,255)
   val low=if(dark)Color.argb((16*tint+2).toInt(),255,255,255) else Color.argb((62*tint+6).toInt(),255,255,255)
   sheen=LinearGradient(0f,box.top,0f,box.bottom,top,low,Shader.TileMode.CLAMP)
   // Vệt phản chiếu bầu trời ở nửa trên và ánh hắt ở mép dưới.
   val sky=if(dark)0x5cffffff else 0xa6ffffff.toInt()
   gloss=LinearGradient(0f,box.top,0f,box.top+box.height()*.5f,intArrayOf(sky,sky and 0x2affffff,0xffffff),floatArrayOf(0f,.55f,1f),Shader.TileMode.CLAMP)
   val bounce=if(dark)0x3dffffff else 0x80ffffff.toInt()
   caustic=RadialGradient(box.centerX()+box.width()*.16f,box.bottom,max(1f,box.width()*.55f),bounce,0xffffff,Shader.TileMode.CLAMP)
   // Viền bắt sáng ở góc trên trái và dưới phải, tối đi ở hai góc còn lại.
   val hot=if(dark)0xf2ffffff.toInt() else -1;val cold=if(dark)0x14ffffff else 0x30ffffff
   rim=LinearGradient(box.left,box.top,box.right,box.bottom,intArrayOf(hot,cold,cold,if(dark)0xc7ffffff.toInt() else 0xf5ffffff.toInt()),floatArrayOf(0f,.34f,.64f,1f),Shader.TileMode.CLAMP)
   val shade=if(dark)0x59000000 else 0x33203058
   groove=LinearGradient(box.right,box.top,box.left,box.bottom,intArrayOf(shade,0,0,shade),floatArrayOf(0f,.4f,.6f,1f),Shader.TileMode.CLAMP)
  }
  /** Mặt kính: nền phía sau nhòe đi, mép bẻ cong hình ảnh, viền bắt sáng ở hai góc chéo. */
  private var optic:Shader?=null
  private fun glass(c:Canvas){
   locate()
   box.inset(dx*.8f,dy*.72f)
   prepare()
   val round=corner(min(box.height()/2,14*u))
   // Bóng đổ bằng vài nét mờ chồng nhau, nhẹ hơn nhiều so với làm nhòe từng phím.
   line.shader=null
   for(n in 1..(if(eco)1 else 2)){
    line.color=if(dark)Color.argb(38-9*n,0,0,0) else Color.argb(24-6*n,40,55,105);line.strokeWidth=1.2f*u*n
    c.save();c.translate(0f,1.3f*u);form(c,round,line);c.restore()
   }
   if(frosty!=null){
    // Tâm phím phẳng, khúc xạ tăng dần về mép.
    val gpu=optic!=null && c.isHardwareAccelerated
    fill.shader=if(gpu)optic else frosty;fill.color=-1
    fill.alpha=((if(glassStyle==1)228 else 164)*(1-clear*.80f)).toInt()
    form(c,round,fill)
    if(!gpu && !eco && bend>0f)for(n in 0..1){
     val wide=(5.4f-1.7f*n)*u
     line.shader=bent;line.color=-1;line.alpha=if(n==0)80 else 110;line.strokeWidth=wide
     val i=wide/2;box.inset(i,i);form(c,max(0f,round-i),line);box.inset(-i,-i)
    }
   }
   fill.color=-1
   fill.shader=sheen;fill.alpha=if(glassStyle==2)112 else if(glassStyle==1)255 else 160;form(c,round,fill)
   if(!eco){
    fill.shader=gloss;fill.alpha=(65+94*edge).toInt();form(c,round,fill)
    fill.shader=caustic;fill.alpha=(145*edge).toInt();form(c,round,fill)
   }
   fill.alpha=255
   fill.shader=null
   line.color=-1
   val wide=max(1f,(.42f+.8f*edge)*u);line.alpha=(255*edge).toInt()
   line.strokeWidth=wide;line.shader=groove
   box.inset(wide*1.5f,wide*1.5f);form(c,max(0f,round-wide*1.5f),line);box.inset(-wide*1.5f,-wide*1.5f)
   line.shader=rim;line.alpha=(255*edge).toInt()
   box.inset(wide/2,wide/2);form(c,max(0f,round-wide/2),line);line.shader=null
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
 }

 /** Thanh kim loại chạy ngang mép trên của một hàng phím. */
 class Fret(private val thick:Float):Drawable(){
  private val brush=Paint()
  private val tones=intArrayOf(0xffe9e7df.toInt(),0xffc3c1b7.toInt(),0xffaeaca1.toInt(),0xff9b998d.toInt(),0xff87857a.toInt(),0xff55534b.toInt())
  override fun draw(c:Canvas){
   val l=bounds.left.toFloat();val r=bounds.right.toFloat();val t=bounds.top.toFloat()
   // Vài dải màu đặc xếp sát nhau: nhìn như kim loại mà rẻ hơn dải chuyển màu.
   // Đừng đổi lại thành LinearGradient bốn mốc: dải mỏng như vậy làm trình đồ họa của máy ảo tắt hẳn.
   for(i in tones.indices){brush.color=tones[i];c.drawRect(l,t+Math.round(thick*i/tones.size),r,t+Math.round(thick*(i+1)/tones.size),brush)}
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
 }

 companion object{
  /** Phần mép trên của phím kiểu kim loại nhường cho thanh bạc, tính theo dp ở hàng cao 53 dp, và độ dày của thanh. */
  const val CROWN=7f
  const val FRET=.58f
  const val SAMSUNG=0
  const val BERRY=1
  const val GLASS=2
  private const val SHRINK=7
  const val SQUARE=1
  const val SOFT=2
  const val PILL=3
  const val LEAF=4
  const val BARE=5
  val shapes=arrayOf("Chuẩn","Vuông","Bo nhiều","Viên thuốc","Chiếc lá","Chỉ có chữ")
  /** Ký hiệu phụ in trên phím chữ như bàn phím BlackBerry, giữ phím để gõ. */
  val alt="q# w1 e2 r3 t( y) u_ i- o+ p@ a* s4 d5 f6 g/ h: j; k' l\" z7 x8 c9 v? b! n, m.".split(" ").associate{it[0] to it.substring(1)}
  fun of(ctx:Context,color:Int?=null):Skin{
   val p=ctx.prefs()
   val night=ctx.resources.configuration.uiMode and 48==32
   return Skin(p.getInt("skin",0).coerceIn(0,2),night,if(p.getBoolean("photo",false))Photo.get(ctx) else null,
    p.getInt("clear",40).coerceIn(0,100)/100f,p.getInt("photoFocus",50).coerceIn(0,100)/100f,
    p.getInt("shape",0),p.getInt("gapX",50).coerceIn(0,100)/50f,p.getInt("gapY",50).coerceIn(0,100)/50f,
    if(p.getInt("skin",0)!=BERRY && p.getBoolean(if(p.getInt("skin",0)==GLASS)"glassDynamic" else "dynamic",false) && !p.getBoolean("photo",false))
     color?:if(android.os.Build.VERSION.SDK_INT>=31)ctx.getColor(android.R.color.system_accent1_500) else 0xff4083da.toInt()
    else null,p.getInt("glassStyle",0).coerceIn(0,2),
    p.getInt("frost",42).coerceIn(0,100)/100f,p.getInt("bend",62).coerceIn(0,100)/100f,
    p.getInt("rim",58).coerceIn(0,100)/100f,p.getInt("spring",55).coerceIn(0,100)/100f,
    ctx.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode,p.getInt("berryStyle",0))
  }
  fun blend(a:Int,b:Int,t:Float)=Color.rgb((Color.red(a)+(Color.red(b)-Color.red(a))*t).toInt(),
   (Color.green(a)+(Color.green(b)-Color.green(a))*t).toInt(),(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t).toInt())
  /** Làm nhòe ảnh nhỏ bằng ba lượt trung bình hộp. */
  private fun blur(b:Bitmap,r:Int){
   val w=b.width;val h=b.height
   var a=IntArray(w*h);b.getPixels(a,0,w,0,0,w,h)
   var o=IntArray(w*h)
   // Mỗi lượt làm nhòe một chiều: bước [step] trong hàng, [skip] giữa các hàng.
   fun pass(n:Int,len:Int,step:Int,skip:Int){
    val m=2*r+1
    for(j in 0 until n){
     val base=j*skip
     for(i in 0 until len){
      var rr=0;var gg=0;var bb=0
      for(k in i-r..i+r){val c=a[base+(if(k<0)0 else if(k>=len)len-1 else k)*step];rr+=c shr 16 and 255;gg+=c shr 8 and 255;bb+=c and 255}
      o[base+i*step]=0xff000000.toInt() or (rr/m shl 16) or (gg/m shl 8) or bb/m
     }
    }
    val t=a;a=o;o=t
   }
   repeat(3){pass(h,w,1,w);pass(w,h,w,1)}
   b.setPixels(a,0,w,0,0,w,h)
  }
 }
}

/** Ảnh nền do người dùng chọn, chép vào vùng riêng của ứng dụng. */
object Photo{
 private var kept:Bitmap?=null
 private var time=-1L
 private var light=0f
 private fun file(ctx:Context)=java.io.File(ctx.filesDir,"nen.jpg")
 fun exists(ctx:Context)=file(ctx).exists()
 @Synchronized fun get(ctx:Context):Bitmap?{
  val f=file(ctx)
  val at=f.lastModified()
  if(at==0L)return null
  if(at!=time || kept==null){
   kept=runCatching{BitmapFactory.decodeFile(f.path)}.getOrNull();time=at
   light=kept?.let{b->val one=Bitmap.createScaledBitmap(b,8,8,true);var s=0f;for(y in 0..7)for(x in 0..7)s+=Color.luminance(one.getPixel(x,y)).let{l->sqrt(l)};s/64}?:0f
  }
  return kept
 }
 @Synchronized fun shade(b:Bitmap)=if(b===kept)light else .5f
 /** Màu trung bình ở mép trên của phần ảnh đang thấy. */
 fun top(b:Bitmap,focus:Float):Int{
  val y=(b.height*.35f*focus).toInt().coerceIn(0,b.height-2)
  val one=Bitmap.createScaledBitmap(Bitmap.createBitmap(b,0,y,b.width,max(1,min(b.height-y,b.height/10))),4,1,true)
  var r=0;var g=0;var l=0
  for(x in 0..3){val c=one.getPixel(x,0);r+=Color.red(c);g+=Color.green(c);l+=Color.blue(c)}
  return Color.rgb(r/4,g/4,l/4)
 }
 /** Thu nhỏ và chép ảnh vào máy. Gọi ngoài luồng giao diện. */
 fun save(ctx:Context,uri:android.net.Uri):Boolean=runCatching{
  val picture=ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver,uri)){d,info,_->
   d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
   val k=min(1f,2000f/max(info.size.width,info.size.height))
   d.setTargetSize(max(1,(info.size.width*k).toInt()),max(1,(info.size.height*k).toInt()))
  }
  val temp=java.io.File(ctx.filesDir,"nen.tmp")
  temp.outputStream().use{check(picture.compress(Bitmap.CompressFormat.JPEG,90,it))}
  check(temp.renameTo(file(ctx)))
  true
 }.getOrDefault(false)
 @Synchronized fun remove(ctx:Context){file(ctx).delete();kept=null;time=-1L}
}
