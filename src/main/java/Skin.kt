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
 val gapX:Float=1f,val gapY:Float=1f,accent:Int?=null){
 var accent:Int?=accent
 private fun tint(base:Int,amount:Float)=accent?.let{blend(base,it,amount)}?:base
 /** Chữ sáng trên nền tối. Có ảnh nền thì theo độ sáng của ảnh để chữ luôn đọc được. */
 val dark=kind==BERRY || (if(photo!=null)Photo.shade(photo)<.55f else night)
 val ink=if(kind==BERRY)0xfff4f4f2.toInt() else if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 val ground:Int get()=tint(when(kind){
  BERRY->0xff0b0b0c.toInt()
  GLASS->if(dark)0xff10131f.toInt() else 0xffdfe6f4.toInt()
  else->if(dark)0xff010102.toInt() else 0xffe9eaf0.toInt()
 },if(dark).19f else .21f)
 val strip:Int get()=tint(when{
  photo!=null || kind==GLASS->if(dark)0x66101218 else 0x66ffffff
  kind==BERRY->0xff151517.toInt()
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
   kind==BERRY && photo==null->0xff111113.toInt()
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
   blur(b,2)
   soft=b
   return b
  }
  override fun onBoundsChange(r:Rect){if(r.width()!=w || r.height()!=h){w=r.width();h=r.height();soft=null}}
  private fun scene(c:Canvas){
   val p=photo
   if(p!=null){
    val k=max(w/p.width.toFloat(),h/p.height.toFloat())
    move.setScale(k,k);move.postTranslate((w-p.width*k)/2,(h-p.height*k)*focus)
    c.drawBitmap(p,move,brush)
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
   if(dark){
    blob(.08f,.05f,.55f,0xff2b55c8.toInt());blob(.95f,.2f,.5f,0xff7a35b8.toInt())
    blob(.35f,1f,.55f,0xff0f7f8c.toInt());blob(.85f,.95f,.4f,0xffb04468.toInt())
    wave(.2f,.22f,.16f,0x8c4f8dff.toInt(),0x40c06bff);wave(.52f,-.2f,.13f,0x5922d3c5,0x8cff6f9f.toInt());wave(.82f,.16f,.1f,0x8c6a5cff.toInt(),0x4d3fc8ff)
   }else{
    blob(.05f,.05f,.55f,0xff8fc0ff.toInt());blob(.95f,.15f,.5f,0xffd4b3ff.toInt())
    blob(.3f,1f,.5f,0xff9fe8dc.toInt());blob(.88f,.95f,.45f,0xffffc4b0.toInt())
    wave(.2f,.22f,.16f,0xb35b9dff.toInt(),0x73d79bff);wave(.52f,-.2f,.13f,0x8066e0d2.toInt(),0xa6ff9fc0.toInt());wave(.82f,.16f,.1f,0x99a58bff.toInt(),0x806fd0ff.toInt())
   }
  }
  override fun draw(c:Canvas){
   if(w==0 || h==0)return
   c.save();c.clipRect(bounds);c.translate(bounds.left.toFloat(),bounds.top.toFloat());scene(c);c.restore()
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
   if(shape==BARE)box.inset(dx,dy) else when(kind){BERRY->berry(c);GLASS->glass(c);else->flat(c)}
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
  /** Phím nhựa đen vát cạnh, xếp sát nhau, giữa các hàng là gờ kim loại (vẽ bởi [Fret]). */
  private fun berry(c:Canvas){
   locate()
   // Chuẩn BlackBerry là phím sát nhau, chỉnh khoảng cách thì tách ra.
   box.inset(.7f*u+3.5f*u*max(0f,gapX-1),0f);box.top+=2.2f*u*gapY;box.bottom-=1.6f*u+2f*u*gapY
   val k=if(photo!=null)1-clear else 1f
   fun a(color:Int)=Color.argb((Color.alpha(color)*k).toInt(),Color.red(color),Color.green(color),Color.blue(color))
   val round=corner(3.4f*u)
   fill.shader=LinearGradient(0f,box.top,0f,box.bottom,
    if(special)intArrayOf(a(0xff303134.toInt()),a(0xff1c1c1e.toInt()),a(0xff0a0a0b.toInt())) else intArrayOf(a(0xff4a4b4f.toInt()),a(0xff29292c.toInt()),a(0xff101012.toInt())),
    floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
   form(c,round,fill)
   // Sống phím nghiêng về phía ngón cái: nửa trái nghiêng trái, nửa phải nghiêng phải.
   val whole=(owner.parent as? View)?.width?:0
   val left=owner.left+owner.width/2f<whole/2f
   // Phím cách rộng nên chỉ có vệt sáng ngang, không có sống nghiêng.
   val broad=box.width()>box.height()*2.2f
   val from=if(left)box.right else box.left
   val to=if(left)box.left+box.width()*.25f else box.right-box.width()*.25f
   fill.shader=LinearGradient(if(broad)0f else from,box.top,if(broad)0f else to,box.bottom,intArrayOf(a(0x4dffffff),a(0x14ffffff),0),floatArrayOf(0f,.45f,.8f),Shader.TileMode.CLAMP)
   form(c,round,fill)
   fill.shader=null
   line.strokeWidth=max(1f,.8f*u)
   line.shader=LinearGradient(0f,box.top,0f,box.bottom,intArrayOf(a(0x8cffffff.toInt()),a(0x1affffff),a(0xb3000000.toInt())),floatArrayOf(0f,.3f,1f),Shader.TileMode.CLAMP)
   box.inset(.4f*u,.4f*u);form(c,round,line);line.shader=null
   box.inset(-.4f*u,-.4f*u)
  }
  private var made=false
  private var frosty:Shader?=null;private var bent:Shader?=null;private var sheen:Shader?=null;private var gloss:Shader?=null;private var caustic:Shader?=null;private var groove:Shader?=null;private var rim:Shader?=null
  private var cx=0f;private var cy=0f
  private var lit:Bitmap?=null
  /** Dựng sẵn các lớp màu, chỉ làm lại khi phím đổi chỗ hoặc đổi cỡ. */
  private fun prepare(){
   val soft=(board?.background as? Paper)?.frost()
   if(made && soft===lit && cx==x+box.left && cy==y+box.right)return
   made=true;lit=soft;cx=x+box.left;cy=y+box.right
   if(soft!=null){
    lens.setScale(board!!.width/soft.width.toFloat(),board!!.height/soft.height.toFloat());lens.postTranslate(-x,-y)
    frosty=BitmapShader(soft,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply{setLocalMatrix(lens)}
    // Vành kính: lấy hình ở xa hơn, ép vào mép như thấu kính.
    lens.postScale(-1f,-1f,box.centerX(),box.centerY())
    bent=BitmapShader(soft,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply{setLocalMatrix(lens)}
   }else{frosty=null;bent=null}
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
  private fun glass(c:Canvas){
   locate()
   box.inset(dx*.8f,dy*.72f)
   prepare()
   val round=corner(min(box.height()/2,14*u))
   // Bóng đổ bằng vài nét mờ chồng nhau, nhẹ hơn nhiều so với làm nhòe từng phím.
   line.shader=null
   for(n in 1..3){
    line.color=if(dark)Color.argb(38-9*n,0,0,0) else Color.argb(24-6*n,40,55,105);line.strokeWidth=1.2f*u*n
    c.save();c.translate(0f,1.3f*u);form(c,round,line);c.restore()
   }
   if(frosty!=null){
    // Giữa phím nhìn xuyên thẳng xuống nền, chỉ nhòe nhẹ; vành ngoài lật ngược hình như thấu kính thật.
    fill.shader=frosty;fill.color=-1;fill.alpha=(150*(1-clear)).toInt()
    form(c,round,fill)
    for(n in 0..2){
     val wide=(5.4f-1.7f*n)*u
     line.shader=bent;line.color=-1;line.alpha=if(n==0)80 else 110;line.strokeWidth=wide
     val i=wide/2;box.inset(i,i);form(c,max(0f,round-i),line);box.inset(-i,-i)
    }
   }
   fill.color=-1
   for(s in arrayOf(sheen,gloss,caustic)){fill.shader=s;form(c,round,fill)}
   fill.shader=null
   line.color=-1
   val wide=max(1.5f,1.15f*u)
   line.strokeWidth=wide;line.shader=groove
   box.inset(wide*1.5f,wide*1.5f);form(c,max(0f,round-wide*1.5f),line);box.inset(-wide*1.5f,-wide*1.5f)
   line.shader=rim
   box.inset(wide/2,wide/2);form(c,max(0f,round-wide/2),line);line.shader=null
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
 }

 /** Gờ kim loại chạy ngang dưới mỗi hàng phím của giao diện BlackBerry. */
 class Fret(private val u:Float):Drawable(){
  private val fill=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun draw(c:Canvas){
   val b=bounds.bottom.toFloat();val t=b-2.8f*u
   fill.shader=LinearGradient(0f,t,0f,b,intArrayOf(0xffe9eaec.toInt(),0xffa7a9ad.toInt(),0xff55575b.toInt()),floatArrayOf(0f,.45f,1f),Shader.TileMode.CLAMP)
   c.drawRect(bounds.left.toFloat(),t,bounds.right.toFloat(),b,fill)
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
 }

 companion object{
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
    if(p.getInt("skin",0)==SAMSUNG && p.getBoolean("dynamic",false) && !p.getBoolean("photo",false))
     color?:if(android.os.Build.VERSION.SDK_INT>=31)ctx.getColor(android.R.color.system_accent1_500) else 0xff4083da.toInt()
    else null)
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
