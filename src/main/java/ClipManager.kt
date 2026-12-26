package vn.labansung

import android.app.Activity
import android.os.Bundle
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*

/** Tìm và sửa văn bản trong bộ nhớ tạm. Màn hình này không cho chụp. */
class ClipManager:Activity(){
 private val store by lazy{ClipStore.get(this)}
 private val look by lazy{Look(this)}
 private lateinit var page:Page
 private lateinit var search:Field
 private val filterTask=Runnable{render()}
 private val refresh:()->Unit={render()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  @Suppress("DEPRECATION") window.setDecorFitsSystemWindows(false)
  page=Page(look,"Văn bản đã lưu"){finish()}
  search=Field(look,"","Tìm trong bộ nhớ tạm")
  search.edit.apply{
   contentDescription="Tìm trong bộ nhớ tạm";imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_ACTION_SEARCH
   addTextChangedListener(object:android.text.TextWatcher{
    override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
    override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
    override fun afterTextChanged(s:android.text.Editable?){search.edit.removeCallbacks(filterTask);search.edit.postDelayed(filterTask,140)}
   })
  }
  page.pin(search)
  page.setOnApplyWindowInsetsListener{v,w->
   val i=w.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
   page.fit(v.width.takeIf{it>0}?:resources.displayMetrics.widthPixels,i.left,i.top,i.right,i.bottom);w
  }
  page.addOnLayoutChangeListener{_,l,_,r,_,ol,_,or,_->if(r-l!=or-ol)page.post{page.requestApplyInsets()}}
  setContentView(page)
  store.items.find{it.id==intent.getStringExtra("id")}?.let{edit(it)}
 }
 override fun onStart(){super.onStart();store.watch(refresh);store.prune()}
 override fun onStop(){search.edit.removeCallbacks(filterTask);store.unwatch(refresh);super.onStop()}
 private fun render(){
  val b=page.body
  b.removeAllViews()
  val word=search.text.trim()
  val list=store.items.filter{!it.photo && it.text.contains(word,true)}
  if(list.isEmpty()){
   val none=if(word.isNotEmpty())"Không thấy \"${word.take(30)}\"" else "Chưa lưu văn bản nào"
   val why=if(word.isNotEmpty())"Thử một từ ngắn hơn." else if(prefs().getBoolean("history",false))"Sao chép một đoạn chữ rồi quay lại đây." else "Bật lưu lịch sử trong Cài đặt, mục Bộ nhớ tạm và mã."
   b.addView(look.label(none,17f,look.ink,true).apply{gravity=Gravity.CENTER;setPadding(0,look.dp(48),0,look.dp(6))},LinearLayout.LayoutParams(-1,-2))
   b.addView(look.label(why,15f,look.soft).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,-2))
   return
  }
  for((pinned,part) in list.groupBy{it.pinned}.toSortedMap(compareByDescending{it})){
   b.addView(look.label(if(pinned)"Đã ghim" else "Gần đây",14f,look.soft,true).apply{isAccessibilityHeading=true},LinearLayout.LayoutParams(-1,-2).apply{marginStart=look.dp(4);topMargin=look.dp(10);bottomMargin=look.dp(8)})
   for(e in part)b.addView(LinearLayout(this).apply{
    gravity=Gravity.CENTER_VERTICAL;minimumHeight=look.dp(56);setPadding(look.dp(16),look.dp(12),look.dp(14),look.dp(12));background=look.ripple(round(look.card,look.dp(16)))
    addView(look.label(e.text.take(250),16f).apply{maxLines=4;ellipsize=android.text.TextUtils.TruncateAt.END;setLineSpacing(0f,1.08f)},LinearLayout.LayoutParams(0,-2,1f))
    if(e.pinned)addView(look.icon(R.drawable.g_pin,look.accent).apply{contentDescription="Đã ghim"},LinearLayout.LayoutParams(-2,-2).apply{marginStart=look.dp(10)})
    accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{edit(e)}
   },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=look.dp(8)})
  }
 }
 private fun edit(e:Entry){
  val field=Field(look,"Nội dung","",e.text,4)
  field.edit.imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
  val sheet=Sheet(look,"Sửa mục đã lưu",secure=true).add(field)
  sheet.button("Lưu",true){
   val value=field.text
   val wrong=when{value.isBlank()->"Hãy nhập nội dung";value.length>16000->"Dài quá 16.000 ký tự";ClipRules.sensitive(value)->"Có vẻ là mật khẩu hoặc mã nên không lưu được";else->""}
   if(wrong.isNotEmpty())field.error=wrong
   else if(field.edit.isEnabled){
    field.edit.isEnabled=false
    store.edit(e.id,value){ok->
     if(!isDestroyed && !isFinishing && field.isAttachedToWindow){
      if(ok){sheet.drop();finish()}
      else{field.edit.isEnabled=true;field.error="Không lưu được. Nội dung sửa vẫn còn ở đây."}
     }
    }
   }
   false
  }.button("Xóa mục này"){store.remove(setOf(e.id));true}.button("Hủy").show()
 }
}
