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
 val glassStyle:Int=0,val frostAmount:Float=.42f,val bend:Float=.62f,val edge:Float=.58f,val spring:Float=.55f,val eco:Boolean=false){
 /** Berry: phím đen tách rời, thanh bạc giữa các hàng, chữ in hoa. Chỉ là lớp vỏ, thao tác như mọi giao diện khác. */
 val metal=kind==BERRY
 var accent:Int?=accent
 private fun tint(base:Int,amount:Float)=accent?.let{blend(base,it,amount)}?:base
 /** Chữ sáng trên nền tối. Có ảnh nền thì theo độ sáng của ảnh để chữ luôn đọc được. */
 val dark=kind==GLASS && glassStyle==2 || kind==BERRY || (if(photo!=null)Photo.shade(photo)<.55f else night)
 val ink=if(kind==BERRY)0xffffffff.toInt() else if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 val ground:Int get()=tint(when(kind){
  BERRY->Color.BLACK
  GLASS->if(glassStyle==2)0xff030508.toInt() else if(dark)0xff10131f.toInt() else 0xffdfe6f4.toInt()
  else->if(dark)0xff010102.toInt() else 0xffe9eaf0.toInt()
 },if(dark).19f else .21f)
 val strip:Int get()=tint(when{
  photo!=null || kind==GLASS->if(glassStyle==2)0xff030508.toInt() else if(dark)0x66101218 else 0x66ffffff
  kind==BERRY->0xff101010.toInt()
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
   kind==BERRY && photo==null->0xff141414.toInt()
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

 /** Nền của bàn phím: ảnh người dùng chọn, hoặc nền lụa của Kính lỏng. */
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
  override fun onBoundsChange(r:Rect){if(r.width()!=w || r.height()!=h){w=r.width();h=r.height();soft=null}}
  private val whole=RectF()
  private fun lay(p:Bitmap){
   val k=max(w/p.width.toFloat(),h/p.height.toFloat())
   move.setScale(k,k);move.postTranslate((w-p.width*k)/2,(h-p.height*k)*focus)
  }
  private fun scene(c:Canvas){
   if(photo!=null){
    lay(photo);c.drawBitmap(photo,move,brush)
    if(kind==GLASS && glassStyle==2)c.drawColor(0xa3000710.toInt())
    return
   }
   whole.set(0f,0f,w.toFloat(),h.toFloat());c.drawBitmap(Silk.get(glassStyle,dark,accent),null,whole,brush)
  }
  /** Nền còn nguyên nét, để mép kính bẻ cong. Dời đi [x], [y] cho khớp chỗ của phím. */
  fun sharp(x:Float,y:Float):Shader{
   val b=photo?:Silk.get(glassStyle,dark,accent)
   if(photo!=null)lay(photo) else move.setScale(w/b.width.toFloat(),h/b.height.toFloat())
   move.postTranslate(-x,-y)
   return BitmapShader(b,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply{setLocalMatrix(move);filterMode=BitmapShader.FILTER_MODE_LINEAR}
  }
  fun recolor(){soft=null;invalidateSelf()}
  override fun draw(c:Canvas){
   if(w==0 || h==0)return
   c.save();c.clipRect(bounds);c.translate(bounds.left.toFloat(),bounds.top.toFloat())
   scene(c)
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
   if(shape==BARE)box.inset(dx,dy) else when(kind){BERRY->metal(c);GLASS->glass(c);else->flat(c)}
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
  /** Phím đen trên nền đen, chừa chỗ cho thanh bạc ở mép trên của hàng. Sắc độ lấy từ ảnh mẫu. */
  private fun metal(c:Canvas){
   val face=owner as? KeyFace
   val crown=face?.crown?:0f
   box.set(box.left+1.6f*u*gapX,box.top+crown,box.right-1.6f*u*gapX,box.bottom-crown*.38f*gapY)
   if(box.isEmpty)return
   if(body==null || bodyTop!=box.top || bodyLow!=box.bottom){
    bodyTop=box.top;bodyLow=box.bottom
    body=LinearGradient(0f,box.top,0f,box.bottom,if(special)0xff1d1d1d.toInt() else 0xff363636.toInt(),if(special)0xff101010.toInt() else 0xff2a2a2a.toInt(),Shader.TileMode.CLAMP)
   }
   val round=corner(1.9f*u);val a=if(photo!=null)(255*(1-clear)).toInt().coerceIn(0,255) else 255
   val hot=owner.isPressed
   if(hot){fill.shader=null;fill.color=0xff1f5fd0.toInt()} else{fill.color=Color.BLACK;fill.shader=body}
   fill.alpha=a;form(c,round,fill);fill.shader=null
   val thin=max(1f,.38f*u)
   if(!hot && shape==0 && face?.symbolName=="⇧"){
    // Dải sáng ở chân phím Shift, đổi sang xanh khi khóa chữ hoa.
    val low=box.bottom-round*.6f;val high=box.bottom-box.height()*.135f
    fill.color=if(face.isSelected)0xff4073db.toInt() else 0xff292929.toInt();fill.alpha=a
    c.drawRect(box.left+thin,high,box.right-thin,low,fill)
    if(!face.isSelected){fill.color=0xff212121.toInt();fill.alpha=a;c.drawRect(box.left+thin,high,box.right-thin,high+thin*2,fill)}
   }
   // Viền mảnh sáng hơn mặt phím, mép trên bắt sáng rõ nhất rồi tắt dần trong ba nét.
   line.shader=null;line.strokeWidth=thin
   line.color=if(special)0x12ffffff else 0x14ffffff
   box.inset(thin/2,thin/2);form(c,max(0f,round-thin/2),line);box.inset(-thin/2,-thin/2)
   for(i in 0..2){
    line.color=if(special)TOP_DARK[i] else TOP[i]
    val y=box.top+thin*(i+.5f);val side=if(i==0)round*.8f else thin
    c.drawLine(box.left+side,y,box.right-side,y,line)
   }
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
    runCatching{GlassLens.create((board!!.background as Paper).sharp(x,y),frosty!!,box,corner(min(box.height()/2,14*u)),bend,edge,if(glassStyle==1)(.62f+.5f*frostAmount) else frostAmount*.95f,(1-clear)*(if(special)1.25f else 1f),dark,u)}.getOrNull() else null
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
    // Máy có GPU đủ mới thì một lượt vẽ là xong cả mặt kính.
    if(optic!=null && c.isHardwareAccelerated){fill.shader=optic;fill.color=-1;fill.alpha=255;form(c,round,fill);fill.shader=null;return}
    fill.shader=frosty;fill.color=-1
    fill.alpha=((if(glassStyle==1)228 else 164)*(1-clear*.80f)).toInt()
    form(c,round,fill)
    if(!eco && bend>0f)for(n in 0..1){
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

 /** Thanh bạc chạy ngang mép trên của một hàng phím. */
 class Fret(private val thick:Float):Drawable(){
  private val brush=Paint(Paint.FILTER_BITMAP_FLAG)
  private val spot=RectF()
  // Dựng sẵn thành một ảnh nhỏ rồi kéo ngang.
  // Đừng đổi lại thành LinearGradient bốn mốc: dải mỏng như vậy làm trình đồ họa của máy ảo tắt hẳn.
  override fun draw(c:Canvas){
   val high=Math.round(thick).coerceAtLeast(3)
   spot.set(bounds.left.toFloat(),bounds.top.toFloat(),bounds.right.toFloat(),(bounds.top+high).toFloat())
   c.drawBitmap(bar(high),null,spot,brush)
  }
  override fun setAlpha(a:Int){}
  override fun setColorFilter(f:ColorFilter?){}
  @Deprecated("Deprecated in Java") override fun getOpacity()=PixelFormat.TRANSLUCENT
  private companion object{
   /** Độ sáng theo chiều dọc, đọc từng điểm trên ảnh mẫu: mép trên trắng, thân xám, mép dưới hắt sáng nhẹ rồi tối. */
   val TONES=intArrayOf(0xb9b9b7,0xfdfdf9,0xb9b7b2,0x908f88,0x8b8a82,0x87867d,0x86857b,0x84837a,0x828178,0x818077,0x7f7e74,0x7e7d73,0x7e7d72,0x8d8c82,0x9d9c93,0x66655f)
   /** Thân thanh hơi tối dần ở giữa màn hình như kim loại chải. */
   val SHEEN=floatArrayOf(1.05f,1.02f,.98f,.95f,.94f,.95f,.98f,1.02f,1f,.96f,.95f,.96f,.94f,.97f,1f,1.03f)
   private var kept:Bitmap?=null
   @Synchronized fun bar(h:Int):Bitmap{
    kept?.let{if(it.height==h)return it}
    val b=Bitmap.createBitmap(SHEEN.size,h,Bitmap.Config.ARGB_8888)
    for(y in 0 until h){
     // Hai nét đầu và nét cuối luôn dày đúng một điểm để thanh nào cũng sắc.
     val i=if(y<2)y else if(y==h-1)TONES.size-1 else 2+(y-2)*(TONES.size-3)/max(1,h-3)
     val t=TONES[i.coerceIn(0,TONES.size-1)]
     for(x in SHEEN.indices){
      val k=if(y<2)1f else SHEEN[x]
      fun part(v:Int)=(v*k).toInt().coerceIn(0,255)
      b.setPixel(x,y,Color.rgb(part(t shr 16 and 255),part(t shr 8 and 255),part(t and 255)))
     }
    }
    kept=b;return b
   }
  }
 }

 companion object{
  private val TOP=intArrayOf(0x24ffffff,0x12ffffff,0x08ffffff)
  private val TOP_DARK=intArrayOf(0x20ffffff,0x12ffffff,0x08ffffff)
  /** Đo trên ảnh mẫu, hàng cao 159 điểm: mép phím cách mép thanh bạc 24 điểm, riêng thanh dày 16,5 điểm, đáy phím chừa 9 điểm. */
  const val CROWN=8f
  /** Mũi tên Shift xanh của Berry. */
  const val ARROW=0xff4377dc.toInt()
  const val FRET=.69f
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
    ctx.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode)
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
