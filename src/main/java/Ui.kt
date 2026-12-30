package vn.labansung

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.text.InputType
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlin.math.*

/** Màu, chữ và các khối dựng chung của những màn hình ngoài bàn phím. Mọi màu của trang cài đặt lấy từ đây. */
class Look(val ctx:Context){
 val dark=ctx.resources.configuration.uiMode and 48==32
 private fun pick(light:Long,night:Long)=(if(dark)night else light).toInt()
 val ground=pick(0xfff1f5f6,0xff0a0e12)
 val card=pick(0xffffffff,0xff171b21)
 /** Lòng rãnh của công tắc chọn và ô biểu tượng. */
 val well=pick(0xffedf1f2,0xff23282f)
 val line=pick(0xffe6e8ee,0xff2a2d37)
 val ink=pick(0xff12151c,0xfff2f3f7)
 val soft=pick(0xff5a6274,0xffa5acbb)
 val accent=pick(0xff006c64,0xff68e1ca)
 val onAccent=pick(0xffffffff,0xff0c1326)
 /** Mép dưới của phím đang chọn. */
 val lip=pick(0xff004f49,0xff3aa593)
 val tint=pick(0xffdcf3ee,0xff17352f)
 val good=pick(0xff0f7a3e,0xff6fdc9b)
 val goodTint=pick(0xffe2f5e9,0xff14291d)
 val bad=pick(0xffc62839,0xffff9a9a)
 val onBad=pick(0xffffffff,0xff2b0a0d)
 val off=pick(0xff8c94a6,0xff6a7182)
 private val press=pick(0x14000000,0x26ffffff)
 fun dp(n:Int)=ctx.dp(n)

 fun ripple(shape:Drawable)=RippleDrawable(ColorStateList.valueOf(press),shape,shape.constantState?.newDrawable())
 fun label(s:CharSequence,size:Float,color:Int=ink,bold:Boolean=false)=TextView(ctx).apply{
  text=s;textSize=size;setTextColor(color);if(bold)typeface=MEDIUM
 }
 fun note(s:String)=label(s,14f,soft).apply{setLineSpacing(0f,1.12f)}
 fun icon(res:Int,color:Int=soft)=ImageView(ctx).apply{
  setImageResource(res);imageTintList=ColorStateList.valueOf(color);scaleType=ImageView.ScaleType.CENTER
  importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
 }
 /** Nút chỉ có biểu tượng, luôn đủ 48dp để chạm. */
 fun iconButton(res:Int,name:String,color:Int=ink,f:()->Unit)=icon(res,color).apply{
  importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
  contentDescription=name;background=ripple(round(0,dp(24)));minimumWidth=dp(48);minimumHeight=dp(48);setOnClickListener{f()}
 }
 fun button(s:String,strong:Boolean,danger:Boolean=false,f:()->Unit)=label(s,16f,if(strong)(if(danger)onBad else onAccent) else ink,true).apply{
  gravity=Gravity.CENTER;minHeight=dp(50);setPadding(dp(18),dp(10),dp(18),dp(10))
  background=ripple(round(if(!strong)well else if(danger)bad else accent,dp(15)))
  accessibilityDelegate=role("android.widget.Button");setOnClickListener{f()}
 }
 companion object{
  val MEDIUM:Typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
  val EASE=PathInterpolator(.2f,0f,0f,1f)
  /** Vào chậm hơn ra một chút để máy có cảm giác đáp ngay. */
  const val ENTER=320L
  const val LEAVE=220L
  const val STATE=200L
  fun role(name:String,checked:(()->Boolean)?=null)=object:View.AccessibilityDelegate(){
   override fun onInitializeAccessibilityNodeInfo(v:View,info:AccessibilityNodeInfo){
    super.onInitializeAccessibilityNodeInfo(v,info)
    info.className=name
    if(checked!=null){info.isCheckable=true;@Suppress("DEPRECATION") info.setChecked(checked())}
   }
  }
 }
}

/** Công tắc: núm tròn trượt và nở nhẹ, nền đổi màu theo. */
class Knob(private val look:Look,var on:Boolean):View(look.ctx){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val mix=ArgbEvaluator()
 private var at=if(on)1f else 0f
 private var move:ValueAnimator?=null
 fun set(value:Boolean){
  on=value
  move?.cancel()
  move=ValueAnimator.ofFloat(at,if(on)1f else 0f).apply{
   duration=Look.STATE;interpolator=Look.EASE
   addUpdateListener{at=it.animatedValue as Float;invalidate()};start()
  }
 }
 override fun onDraw(c:Canvas){
  val h=height.toFloat();val w=width.toFloat()
  paint.color=mix.evaluate(at,look.off,look.accent) as Int
  c.drawRoundRect(0f,0f,w,h,h/2,h/2,paint)
  val gap=h*.12f;val size=h-2*gap
  val wide=size*(1+.28f*4*at*(1-at))
  val left=gap+(w-2*gap-wide)*at
  paint.color=mix.evaluate(at,-1,look.onAccent) as Int
  c.drawRoundRect(left,gap,left+wide,gap+size,size/2,size/2,paint)
 }
}

/**
 * Dãy lựa chọn: một phím nằm trong rãnh, trượt tới chỗ được chọn. Tự chia cột theo bề rộng và cỡ chữ của máy.
 * [pick] nhận vị trí vừa chạm, kể cả khi chạm lại mục đang chọn.
 */
class Segment(private val look:Look,name:String,private val labels:List<String>,private var now:Int,private val pick:(Int,View)->Unit):ViewGroup(look.ctx){
 private val u=resources.displayMetrics.density
 private val pad=(4*u).toInt()
 private val face=Paint(Paint.ANTI_ALIAS_FLAG)
 private val from=RectF();private val at=RectF();private val to=RectF()
 private var move:ValueAnimator?=null
 private var columns=1
 private var rowHeight=0
 private val widest:Float
 init{
  setWillNotDraw(false);background=round(look.well,look.dp(16))
  labels.forEachIndexed{i,s->
   addView(look.label(s,14.5f,look.ink,true).apply{
    gravity=Gravity.CENTER;minHeight=look.dp(46);setPadding(look.dp(6),look.dp(8),look.dp(6),look.dp(8))
    background=look.ripple(round(0,look.dp(12)));contentDescription="$name: $s"
    accessibilityDelegate=Look.role("android.widget.RadioButton"){now==i}
    setOnClickListener{choose(i);pick(i,it)}
   })
  }
  widest=labels.indices.maxOf{(getChildAt(it) as TextView).paint.measureText(labels[it])}
  paintText()
 }
 private fun paintText(){for(i in 0 until childCount)(getChildAt(i) as TextView).apply{setTextColor(if(i==now)look.onAccent else look.ink);isSelected=i==now}}
 private fun spot(i:Int,r:RectF){getChildAt(i).let{r.set(it.left.toFloat(),it.top.toFloat(),it.right.toFloat(),it.bottom.toFloat())}}
 private fun choose(i:Int){
  if(i==now)return
  now=i;paintText();from.set(at);spot(i,to)
  move?.cancel()
  if(!ValueAnimator.areAnimatorsEnabled()){at.set(to);invalidate();return}
  move=ValueAnimator.ofFloat(0f,1f).apply{
   duration=Look.STATE+40;interpolator=Look.EASE
   addUpdateListener{
    val t=it.animatedValue as Float
    fun mid(a:Float,b:Float)=a+(b-a)*t
    at.set(mid(from.left,to.left),mid(from.top,to.top),mid(from.right,to.right),mid(from.bottom,to.bottom));invalidate()
   };start()
  }
 }
 override fun onMeasure(ws:Int,hs:Int){
  val w=MeasureSpec.getSize(ws);val room=w-2*pad
  val n=labels.size
  val tries=when{n==4->listOf(4,2,1);n>4->listOf(3,2,1);else->listOf(n,1)}
  columns=tries.firstOrNull{it*(widest+14*u)<=room}?:1
  val cell=MeasureSpec.makeMeasureSpec(room/columns,MeasureSpec.EXACTLY)
  rowHeight=0
  for(i in 0 until childCount){getChildAt(i).measure(cell,MeasureSpec.UNSPECIFIED);rowHeight=max(rowHeight,getChildAt(i).measuredHeight)}
  val exact=MeasureSpec.makeMeasureSpec(rowHeight,MeasureSpec.EXACTLY)
  for(i in 0 until childCount)getChildAt(i).measure(cell,exact)
  setMeasuredDimension(w,2*pad+rowHeight*((n+columns-1)/columns))
 }
 override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
  val w=(r-l-2*pad)/columns
  for(i in 0 until childCount){val x=pad+w*(i%columns);val y=pad+rowHeight*(i/columns);getChildAt(i).layout(x,y,x+w,y+rowHeight)}
  if(move?.isRunning!=true)spot(now,at) else spot(now,to)
 }
 override fun onDraw(c:Canvas){
  val r=12*u;val rise=1.6f*u
  face.color=look.lip;c.drawRoundRect(at.left,at.top+rise,at.right,at.bottom+rise*.4f,r,r,face)
  face.color=look.accent;c.drawRoundRect(at.left,at.top,at.right,at.bottom-rise,r,r,face)
 }
}

/** Ô nhập có tên ở trên, lỗi hiện ngay bên dưới. */
class Field(private val look:Look,name:String,hint:String="",value:String="",lines:Int=1,secret:Boolean=false,private val helper:String=""):LinearLayout(look.ctx){
 private val below=look.note(helper).apply{setPadding(look.dp(4),look.dp(6),look.dp(4),0);visibility=if(helper.isEmpty())View.GONE else View.VISIBLE;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
 private val normal=round(look.card,look.dp(15)).apply{setStroke(look.dp(1),look.off)}
 private val live=round(look.card,look.dp(15)).apply{setStroke(look.dp(2),look.accent)}
 private val wrong=round(look.card,look.dp(15)).apply{setStroke(look.dp(2),look.bad)}
 // Không để Android gạch đỏ tiếng Việt trong ô nhập.
 val edit=object:EditText(look.ctx){override fun isSuggestionsEnabled()=false}.apply{
  id=View.generateViewId();setText(value);this.hint=hint;textSize=16.5f;isSaveEnabled=false
  setTextColor(look.ink);setHintTextColor(look.soft);setPadding(look.dp(15),look.dp(12),look.dp(if(secret)64 else 15),look.dp(12));minHeight=look.dp(50)
  if(lines==1){isSingleLine=true}else{minLines=lines;maxLines=9;gravity=Gravity.TOP;setLineSpacing(look.dp(3).toFloat(),1f)}
  inputType=when{
   secret->InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
   lines==1->InputType.TYPE_CLASS_TEXT
   else->InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
  }
  background=normal
  setOnFocusChangeListener{_,_->border()}
  addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
   override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
   override fun afterTextChanged(s:android.text.Editable?){if(this@Field.error.isNotEmpty())this@Field.error=""}
  })
 }
 var error=""
  set(value){
   field=value
   below.text=value.ifEmpty{helper};below.setTextColor(if(value.isEmpty())look.soft else look.bad)
   below.visibility=if(below.text.isEmpty())View.GONE else View.VISIBLE;border()
   if(value.isNotEmpty())edit.requestFocus()
  }
 val text get()=edit.text.toString()
 private fun border(){edit.background=if(error.isNotEmpty())wrong else if(edit.isFocused)live else normal}
 init{
  orientation=VERTICAL
  if(name.isNotEmpty())addView(look.label(name,14f,look.soft,true).apply{labelFor=edit.id;setPadding(look.dp(4),0,0,look.dp(6))})
  val box=FrameLayout(look.ctx);box.addView(edit,FrameLayout.LayoutParams(-1,-2))
  if(secret)box.addView(look.label("Hiện",14.5f,look.accent,true).apply{
   gravity=Gravity.CENTER;background=look.ripple(round(0,look.dp(15)));contentDescription="Hiện mật khẩu"
   setOnClickListener{
    val shown=edit.transformationMethod==null
    edit.transformationMethod=if(shown)android.text.method.PasswordTransformationMethod.getInstance() else null
    text=if(shown)"Hiện" else "Ẩn";contentDescription=if(shown)"Hiện mật khẩu" else "Ẩn mật khẩu";edit.setSelection(edit.length())
   }
  },FrameLayout.LayoutParams(look.dp(60),-1,Gravity.END))
  addView(box,LayoutParams(-1,-2));addView(below)
 }
}

/** Trang có thanh tên cố định ở trên, vạch ngăn chỉ hiện khi nội dung đã cuộn. */
class Page(private val look:Look,title:String,back:(()->Unit)?):LinearLayout(look.ctx){
 private val bar=LinearLayout(look.ctx).apply{gravity=Gravity.CENTER_VERTICAL;minimumHeight=look.dp(60)}
 private val fixed=LinearLayout(look.ctx).apply{orientation=VERTICAL}
 private val rule=View(look.ctx).apply{setBackgroundColor(look.line);alpha=0f}
 private val home=back==null
 private val arrow=look.iconButton(R.drawable.g_back,"Quay lại"){}
 val body=LinearLayout(look.ctx).apply{orientation=VERTICAL}
 val scroll=ScrollView(look.ctx).apply{isFillViewport=true;clipToPadding=false;isVerticalScrollBarEnabled=false;addView(body)}
 init{
  orientation=VERTICAL;setBackgroundColor(look.ground);isClickable=true
  // Không cho ô nhập đầu tiên tự nhận con trỏ rồi bật bàn phím khi vừa mở trang.
  isFocusableInTouchMode=true
  if(back!=null)bar.addView(arrow.apply{setOnClickListener{back()}},LayoutParams(look.dp(48),look.dp(48)))
  bar.addView(look.label(title,if(home)28f else 22f,look.ink,true).apply{isAccessibilityHeading=true;maxLines=2;minHeight=look.dp(48);gravity=Gravity.CENTER_VERTICAL},LayoutParams(0,-2,1f).apply{marginStart=look.dp(if(home)4 else 6)})
  addView(bar,LayoutParams(-1,-2));addView(fixed,LayoutParams(-1,-2));addView(rule,LayoutParams(-1,max(1,look.dp(1)/2)));addView(scroll,LayoutParams(-1,0,1f))
  scroll.setOnScrollChangeListener{_,_,y,_,_->rule.alpha=(y/(12f*resources.displayMetrics.density)).coerceIn(0f,1f)}
 }
 /** Hai cột: danh sách nằm ngay bên cạnh nên không cần nút quay lại. */
 fun solo(on:Boolean){arrow.visibility=if(on)View.GONE else View.VISIBLE}
 /** Biểu tượng của nhóm, đứng trước tên trang. */
 fun badge(v:View){bar.addView(v,1,LayoutParams(look.dp(34),look.dp(34)).apply{marginStart=look.dp(4);marginEnd=look.dp(4)})}
 fun action(v:View){bar.addView(v,LayoutParams(look.dp(48),look.dp(48)))}
 /** Giữ [v] đứng yên dưới thanh tên khi cuộn. */
 fun pin(v:View){fixed.addView(v,LayoutParams(-1,-2).apply{bottomMargin=look.dp(10)})}
 /** Màn hình rộng: giữ cột nội dung vừa mắt đọc. */
 fun fit(width:Int,left:Int,top:Int,right:Int,bottom:Int){
  val side=max(look.dp(16),(width-left-right-look.dp(620))/2)
  bar.setPadding(left+side-look.dp(if(arrow.visibility==VISIBLE && !home)10 else 0),top+look.dp(6),right+side-look.dp(8),look.dp(4))
  fixed.setPadding(left+side,0,right+side,0)
  body.setPadding(left+side,look.dp(4),right+side,look.dp(32));scroll.setPadding(0,0,0,bottom)
  // Bàn phím vừa mở ra che ô đang gõ thì cuộn tới ô đó.
  val at=body.findFocus()
  if(at is EditText)scroll.post{at.requestRectangleOnScreen(Rect(0,0,at.width,at.height+look.dp(12)))}
 }
}

/** Tấm trượt từ dưới lên, dùng cho mọi câu hỏi và ô nhập thay cho hộp thoại mặc định. */
class Sheet(private val look:Look,title:String,note:String="",secure:Boolean=false){
 val body=LinearLayout(look.ctx).apply{orientation=LinearLayout.VERTICAL}
 /** Gọi một lần khi tấm bắt đầu đóng, dù đóng bằng cách nào. */
 var closed:()->Unit={}
 private val buttons=LinearLayout(look.ctx).apply{orientation=LinearLayout.VERTICAL}
 private val panel=LinearLayout(look.ctx).apply{orientation=LinearLayout.VERTICAL;isClickable=true}
 private val root=FrameLayout(look.ctx)
 private var closing=false
 private val dialog=object:Dialog(look.ctx,android.R.style.Theme_Translucent_NoTitleBar){
  @Deprecated("Deprecated in Java") override fun onBackPressed(){close()}
 }
 private var wide=look.ctx.resources.configuration.screenWidthDp>=600
 private var top=0
 private var bottom=0
 /** Màn hẹp: dính đáy và rộng hết màn. Màn rộng: khung gọn ở giữa. */
 private fun shape(){
  val r=look.dp(26).toFloat()
  panel.background=GradientDrawable().apply{setColor(if(look.dark)look.card else look.ground);cornerRadii=if(wide)FloatArray(8){r} else floatArrayOf(r,r,r,r,0f,0f,0f,0f)}
  panel.layoutParams=FrameLayout.LayoutParams(if(wide)look.dp(480) else -1,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
  pad(top,bottom)
 }
 init{
  panel.addView(View(look.ctx).apply{background=round(look.off,look.dp(2));alpha=.5f},LinearLayout.LayoutParams(look.dp(36),look.dp(4)).apply{gravity=Gravity.CENTER_HORIZONTAL;topMargin=look.dp(10);bottomMargin=look.dp(14)})
  panel.addView(look.label(title,20f,look.ink,true).apply{isAccessibilityHeading=true})
  if(note.isNotEmpty())panel.addView(look.label(note,15f,look.soft).apply{setLineSpacing(0f,1.12f)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=look.dp(6)})
  // Nội dung dài thì phần này co lại và cuộn, các nút vẫn luôn thấy.
  panel.addView(ScrollView(look.ctx).apply{isVerticalScrollBarEnabled=false;addView(body)},LinearLayout.LayoutParams(-1,-2,1f).apply{topMargin=look.dp(14)})
  panel.addView(buttons,LinearLayout.LayoutParams(-1,-2))
  root.addView(panel);shape()
  // Gập hoặc mở máy khi tấm đang hiện: đổi dáng theo bề rộng mới.
  root.addOnLayoutChangeListener{_,l,_,r,_,ol,_,or,_->
   val now=r-l>=look.dp(600)
   if(r-l!=or-ol && r>l && now!=wide){wide=now;root.post{if(!closing)shape()}}
  }
  root.setOnClickListener{close()};root.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  dialog.setContentView(root)
  dialog.window!!.apply{
   setLayout(-1,-1);setBackgroundDrawable(ColorDrawable(0));setDecorFitsSystemWindows(false)
   // Kiểu cửa sổ mặc định tô đen thanh trạng thái và thanh điều hướng.
   addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
   @Suppress("DEPRECATION") run{statusBarColor=0;navigationBarColor=0}
   isStatusBarContrastEnforced=false;isNavigationBarContrastEnforced=false
   addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);setDimAmount(if(look.dark).6f else .42f)
   @Suppress("DEPRECATION") setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
   if(secure)addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  }
  root.setOnApplyWindowInsetsListener{_,w->
   val i=w.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
   pad(i.top,i.bottom);w
  }
 }
 private fun pad(top:Int,bottom:Int){
  this.top=top;this.bottom=bottom
  val s=look.dp(20)
  if(wide){root.setPadding(0,top+s,0,bottom+s);panel.setPadding(s,0,s,s)}
  else{root.setPadding(0,top+s,0,0);panel.setPadding(s,0,s,s+bottom)}
 }
 fun add(v:View,gap:Int=12)=apply{body.addView(v,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=look.dp(gap)})}
 /** [f] trả về true thì đóng tấm. */
 fun button(s:String,strong:Boolean=false,danger:Boolean=false,f:()->Boolean={true})=apply{
  buttons.addView(look.button(s,strong,danger){if(!closing && f())close()},LinearLayout.LayoutParams(-1,-2).apply{topMargin=look.dp(8)})
 }
 /** Hàng nút tự dựng, luôn thấy dưới phần cuộn. */
 fun foot(v:View)=apply{buttons.addView(v,LinearLayout.LayoutParams(-1,-2).apply{topMargin=look.dp(8)})}
 /** Bỏ ngay, không báo [closed], dùng khi màn hình chủ sắp bị hủy. */
 fun drop(){closing=true;if(dialog.isShowing)dialog.dismiss()}
 fun show(focus:EditText?=null)=apply{
  dialog.show()
  dialog.window!!.insetsController?.let{
   val both=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS or WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
   it.setSystemBarsAppearance(if(look.dark)0 else both,both)
  }
  if(ValueAnimator.areAnimatorsEnabled()){
   panel.translationY=look.dp(420).toFloat()
   panel.animate().translationY(0f).setDuration(Look.ENTER).setInterpolator(Look.EASE).start()
  }
  if(focus!=null){focus.requestFocus();focus.setSelection(focus.length());focus.post{dialog.window?.insetsController?.show(WindowInsets.Type.ime())}}
 }
 fun close(){
  if(closing)return
  closing=true;closed()
  fun end(){if(dialog.isShowing && (look.ctx as? Activity)?.isDestroyed!=true)dialog.dismiss()}
  if(!ValueAnimator.areAnimatorsEnabled()){end();return}
  dialog.window?.setDimAmount(0f)
  panel.animate().translationY(panel.height.toFloat()+root.paddingBottom).setDuration(Look.LEAVE).setInterpolator(PathInterpolator(.4f,0f,1f,1f)).withEndAction{end()}.start()
 }
}

/** Bàn phím thu nhỏ vẽ bằng đúng [Skin] và [KeyFace] của bàn phím thật. */
class MiniBoard(ctx:Context,private val rowHeight:Int,private var rows:List<String> =FULL,private val haptics:Haptics?=null):LinearLayout(ctx){
 private val keys=ArrayList<KeyFace>()
 private val layer=if(haptics!=null)PressLayer(this) else null
 private var kind=-1
 private var dark=false
 private var press=0
 private var motion=true
 /** Phím mang tên [tag], để hướng dẫn chỉ đúng chỗ. */
 fun key(tag:String):View?=keys.firstOrNull{it.tag==tag}
 private fun special(k:String)=k in SPECIAL
 // Giữ sẵn chỗ để nội dung bên dưới không nhảy khi phím hiện ra sau.
 init{minimumHeight=ctx.dp(rowHeight)*rows.size+ctx.dp(7)+ctx.dp(8);setBackgroundColor(Look(ctx).well)
  orientation=VERTICAL;clipToOutline=true;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS}
 fun rounded(r:Int)=apply{outlineProvider=object:ViewOutlineProvider(){override fun getOutline(v:View,o:Outline){o.setRoundRect(0,0,v.width,v.height,r.toFloat())}}}
 fun show(skin:Skin){
  val p=context.prefs()
  press=p.getInt("press",0);motion=p.getBoolean("motion",true)
  layer?.clear();layer?.dark=skin.dark
  // Kéo thanh trượt chỉ thay mặt phím, không dựng lại từng phím.
  if(keys.isEmpty() || kind!=skin.kind || dark!=skin.dark)build(skin)
  kind=skin.kind;dark=skin.dark
  if(skin.paper!=null)background=skin.paper else setBackgroundColor(skin.ground)
  for(k in keys){
   k.background=skin.Key(k,special(k.tag as String),false,context.dp(3)*skin.gapX,context.dp(5)*skin.gapY*rowHeight/49f,context.dp(6).toFloat())
   k.glassSpring=if(skin.kind==Skin.GLASS && !skin.eco)skin.spring else -1f
   k.press=press;k.halo=0;skin.glow(k)
  }
 }
 private fun build(skin:Skin){
  removeAllViews();keys.clear()
  val d=resources.displayMetrics.density
  (if(skin.metal)0 else 5).let{setPadding((it*d).toInt(),(7*d).toInt(),(it*d).toInt(),(8*d).toInt())}
  val bare=rows==FULL && InputPolicy.noDigits(if(skin.metal)!context.prefs().getBoolean("berryDigits",false) else context.prefs().getBoolean("hideDigits",false),context.prefs().getInt("input",0)==1)
  val crown=if(skin.metal)rowHeight*d*Skin.CROWN/53f else 0f
  for(row in rows){
   val l=LinearLayout(context)
   if(crown>0f)l.background=Skin.Fret(crown*Skin.FRET)
   val stretch=skin.metal && row.startsWith("|a s")
   val side=if(skin.kind!=Skin.BERRY && row.startsWith("|")).5f else 0f

   if(side>0)l.addView(Space(context),LayoutParams(0,1,side))
   for(k in row.trim('|').split(" ")){
    val f=KeyFace(context,if(k in SPECIAL && k!="!#1")k else "",skin.dark).apply{
     tag=k;text=if(k=="_")"" else if(k=="!#1")"!#" else if(skin.metal)k.uppercase() else k
     voice=k=="!#1"
     this.crown=crown;if(stretch && k=="a")lean=.21f;if(stretch && k=="l")lean=-.21f
     gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(if(skin.metal && k=="⇧")Skin.ARROW else skin.ink)
      setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,(if(k=="!#1")(if(skin.metal)16.5f else 14f) else if(skin.metal && k.length==1 && k[0] in 'a'..'z')22f else 19f)*(rowHeight/49f).coerceIn(.78f,1f))
      if(bare && legend.isEmpty() && k.length==1 && k[0] in 'a'..'z'){legend=InputPolicy.digit(k[0]);aside=true}
      if(legend.isNotEmpty() && rowHeight<44){compactLegend=true;setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,12f)}
      setPadding(0,(crown*.62f).toInt()+if(legend.isEmpty())0 else if(skin.metal)0 else context.dp(if(compactLegend)7 else 9),0,0)
      if(skin.metal)berry(k)
     if(haptics!=null)setOnTouchListener{v,e->
      when(e.actionMasked){
       MotionEvent.ACTION_DOWN->{
        hit(this,e.x,e.y)
        if(context.prefs().getBoolean("vibe",true))haptics.play(v,context.prefs().getInt("vibeLevel",0),context.prefs().getInt("vibeStyle",0),Haptics.Event.KEY)
       }
       MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->touchFeedback(false,motion)
      }
      true
     }
    }
    keys.add(f);l.addView(f,LayoutParams(0,-1,if(k=="_")5f else if(stretch && k in "al")1.5f else if(k in SPECIAL && skin.metal)1.5f else if(k in SPECIAL)1.45f else 1f))
   }
   if(side>0)l.addView(Space(context),LayoutParams(0,1,side))
   addView(l,LayoutParams(-1,context.dp(rowHeight)))
  }
 }
 private fun hit(k:KeyFace,x:Float,y:Float){
  k.touchFeedback(true,motion)
  if(motion)layer?.play(press,k,x,y,if(special(k.tag as String) || k.tag=="_")"" else k.text.toString())
 }
 fun isEmpty()=keys.isEmpty()
 /** Đổi các hàng phím, lần [show] kế tiếp sẽ dựng lại. */
 fun lay(now:List<String>){if(now!=rows){rows=now;minimumHeight=context.dp(rowHeight)*rows.size+context.dp(7)+context.dp(8);removeAllViews();keys.clear()}}
 fun appear(){
  if(!ValueAnimator.areAnimatorsEnabled())return
  for(i in 0 until childCount)getChildAt(i).apply{alpha=0f;animate().alpha(1f).setDuration(160).start()}
 }
 /** Tự bấm chữ "zen" để thấy hiệu ứng vừa chọn. */
 fun demo(){
  "zen".forEachIndexed{i,c->postDelayed({
   keys.firstOrNull{it.tag==c.toString()}?.let{k->
    if(k.isAttachedToWindow){hit(k,k.width/2f,k.height/2f);k.postDelayed({k.touchFeedback(false,motion)},110)}
   }
  },60+190L*i)}
 }
 companion object{
  private val SPECIAL=listOf("⇧","⌫","↵","!#1")
  val FULL=listOf("q w e r t y u i o p","|a s d f g h j k l|","⇧ z x c v b n m ⌫","!#1 , _ . ↵")
 }
}
