package vn.labansung

import android.content.*
import android.graphics.*
import android.view.*
import android.widget.*

/** Thanh chỉnh văn bản: di chuyển con trỏ, bôi đen, cắt, chép, dán, hoàn tác. [act] nhận tên việc và cờ đang bôi đen. */
class EditPanel(ctx:Context,private val dark:Boolean,private val act:(String,Boolean)->Unit):LinearLayout(ctx){
 private val ink=if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 private var marking=false
 private lateinit var mark:TextView
 private fun face(on:Boolean)=round(if(on)0xff2f6bff.toInt() else if(dark)0x24ffffff else 0xe6ffffff.toInt(),context.dp(13))
 private fun cell(row:LinearLayout,s:String,k:String,name:String,repeat:Boolean=false):TextView{
  val v=TextView(context).apply{
   text=s;contentDescription=name;gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(ink);textSize=if(s.length<=1)25f else 15f;isSingleLine=true;background=face(false)
  }
  val again=object:Runnable{override fun run(){if(v.isPressed && v.isAttachedToWindow){act(k,marking);v.postDelayed(this,55)}}}
  v.setOnClickListener{act(k,marking);if(k in listOf("cut","copy","paste"))hold(false)}
  if(repeat)v.setOnTouchListener{_,e->
   when(e.actionMasked){
    MotionEvent.ACTION_DOWN->{v.isPressed=true;v.alpha=.6f;act(k,marking);v.postDelayed(again,360)}
    MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{v.isPressed=false;v.alpha=1f;v.removeCallbacks(again)}
   }
   true
  }
  row.addView(v,LayoutParams(0,-1,1f).apply{setMargins(context.dp(3),context.dp(3),context.dp(3),context.dp(3))})
  return v
 }
 private fun hold(on:Boolean){marking=on;mark.background=face(on);mark.setTextColor(if(on)-1 else ink)}
 private fun row()=LinearLayout(context).also{addView(it,LayoutParams(-1,0,1f))}
 init{
  orientation=VERTICAL;setPadding(ctx.dp(6),ctx.dp(5),ctx.dp(6),ctx.dp(3))
  row().let{cell(it,"Hoàn tác","undo","Hoàn tác");cell(it,"↑","up","Lên",true);cell(it,"Làm lại","redo","Làm lại");cell(it,"Cắt","cut","Cắt")}
  row().let{
   cell(it,"←","left","Sang trái",true);mark=cell(it,"Bôi đen","mark","Bật tắt bôi đen");cell(it,"→","right","Sang phải",true);cell(it,"Chép","copy","Chép")
   mark.setOnClickListener{hold(!marking)}
  }
  row().let{cell(it,"Đầu dòng","home","Về đầu dòng");cell(it,"↓","down","Xuống",true);cell(it,"Cuối dòng","end","Về cuối dòng");cell(it,"Dán","paste","Dán")}
  row().let{cell(it,"ABC","close","Về bàn phím");cell(it,"Chọn hết","all","Chọn hết");cell(it,"Rà lỗi","proof","Kiểm tra chính tả");cell(it,"⌫","del","Xóa",true);cell(it,"↵","enter","Xuống dòng")}
 }
}

/** Danh sách mẫu câu, chạm là dán. */
class SnipPanel(ctx:Context,dark:Boolean,close:()->Unit,scope:String,paste:(String)->Unit):LinearLayout(ctx){
 init{
  val ink=if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
  orientation=VERTICAL;setPadding(ctx.dp(8),0,ctx.dp(8),ctx.dp(6))
  val head=LinearLayout(ctx).apply{gravity=Gravity.CENTER_VERTICAL}
  fun button(s:String,name:String,w:Float,f:()->Unit)=head.addView(TextView(ctx).apply{text=s;contentDescription=name;gravity=Gravity.CENTER;textSize=if(s.length==1)28f else 16f;includeFontPadding=false;setTextColor(ink);setOnClickListener{f()}},LayoutParams(0,-1,w))
  val edit={ctx.startActivity(Intent(ctx,Settings::class.java).putExtra("page","snips").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))}
  button("‹","Về bàn phím",.6f,close);button(if(scope.isEmpty())"Mẫu câu" else "Giữ để ghim","Mẫu câu",2f){};button("Thêm, sửa","Thêm, sửa",1.2f,edit)
  addView(head,LayoutParams(-1,ctx.dp(44)))
  val list=LinearLayout(ctx).apply{orientation=VERTICAL}
  addView(ScrollView(ctx).apply{isVerticalScrollBarEnabled=false;addView(list)},LayoutParams(-1,0,1f))
  Snips.load(ctx){
   list.removeAllViews()
   if(Snips.items.isEmpty())list.addView(TextView(ctx).apply{
    text="Chưa có mẫu câu nào.\nChạm vào đây để thêm số tài khoản, địa chỉ, câu trả lời hay dùng.";gravity=Gravity.CENTER;textSize=15f;setTextColor(ink);alpha=.75f;setPadding(ctx.dp(20),ctx.dp(44),ctx.dp(20),ctx.dp(20));setOnClickListener{edit()}},LayoutParams(-1,-2))
   val prefs=ctx.prefs()
   fun pin(s:Snip)="pinned.$scope."+InputPolicy.appId("",s.text)
   fun pinned(s:Snip)=scope.isNotEmpty() && prefs.getBoolean(pin(s),false)
   val rows=Snips.items.sortedByDescending{pinned(it)}
   for(s in rows)list.addView(LinearLayout(ctx).apply{
    orientation=VERTICAL;background=round(if(dark)0x24ffffff else 0xe6ffffff.toInt(),ctx.dp(15));setPadding(ctx.dp(14),ctx.dp(9),ctx.dp(14),ctx.dp(10))
    val title=TextView(ctx).apply{text=(if(pinned(s))"★  " else "")+s.name;textSize=12.5f;setTextColor(if(dark)0xff9fcaff.toInt() else 0xff2460a9.toInt());typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
    title.visibility=if(title.text.isBlank())GONE else VISIBLE
    addView(title)
    if(scope.isNotEmpty())setOnLongClickListener{
     val now=!pinned(s)
     prefs.edit().putBoolean(pin(s),now).apply()
     title.text=(if(now)"★  " else "")+s.name
     title.visibility=if(title.text.isBlank())GONE else VISIBLE
     android.widget.Toast.makeText(ctx,if(now)"Đã ghim cho ứng dụng này" else "Đã bỏ ghim",android.widget.Toast.LENGTH_SHORT).show()
     true
    }
    addView(TextView(ctx).apply{text=s.text;textSize=16f;maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END;setTextColor(ink)})
    setOnClickListener{paste(s.text)}
   },LayoutParams(-1,-2).apply{topMargin=ctx.dp(3);bottomMargin=ctx.dp(3)})
  }
 }
}

/** Tay nắm của bàn phím nổi: kéo để dời chỗ, chạm nút bên phải để gắn lại xuống dưới. */
class Grip(ctx:Context,private val dark:Boolean,private val move:(Float,Float,Boolean)->Unit,dock:()->Unit):FrameLayout(ctx){
 init{
  addView(View(ctx).apply{background=round(if(dark)0x66ffffff else 0x55000000,ctx.dp(3))},LayoutParams(ctx.dp(44),ctx.dp(5),Gravity.CENTER))
  addView(TextView(ctx).apply{text="▾";contentDescription="Gắn bàn phím xuống dưới";gravity=Gravity.CENTER;includeFontPadding=false;textSize=22f;setTextColor(if(dark)0xccffffff.toInt() else 0x99000000.toInt());setOnClickListener{dock()}},LayoutParams(ctx.dp(52),-1,Gravity.END))
  contentDescription="Kéo để di chuyển bàn phím"
 }
 private var x=0f;private var y=0f
 override fun onTouchEvent(e:MotionEvent):Boolean{
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{x=e.rawX;y=e.rawY}
   MotionEvent.ACTION_MOVE->{move(e.rawX-x,e.rawY-y,false);x=e.rawX;y=e.rawY}
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->move(0f,0f,true)
  }
  return true
 }
}
