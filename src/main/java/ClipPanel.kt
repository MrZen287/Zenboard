package vn.labansung

import android.app.*
import android.content.*
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*

class ClipPanel(
 private val ctx:Context,private val close:()->Unit,private val paste:(Entry,View)->Unit,
 private val systemPaste:()->Unit,private val dark:Boolean
):LinearLayout(ctx){
 private fun dp(n:Int)=ctx.dp(n)
 private val store=ClipStore.get(ctx)
 private val fg=if(dark)Color.WHITE else 0xff1d2633.toInt()
 private val selected=mutableSetOf<String>()
 private val actions=LinearLayout(ctx)
 private val grid=GridView(ctx)
 private val refresh:()->Unit={showEntries()}
 private var entries=listOf<Entry>()
 private val adapter=object:BaseAdapter(){
  override fun getCount()=entries.size
  override fun getItem(i:Int)=entries[i]
  override fun getItemId(i:Int)=i.toLong()
  override fun getView(i:Int,old:View?,parent:ViewGroup):View{
   val item=entries[i]
   val box=old as? LinearLayout ?: LinearLayout(ctx).apply{
    orientation=VERTICAL;setPadding(dp(9),dp(5),dp(9),dp(6))
    layoutParams=AbsListView.LayoutParams(-1,dp(94))
    addView(TextView(ctx).apply{textSize=12f;setTextColor(if(dark)0xff9fcaff.toInt() else 0xff2460a9.toInt())})
    addView(TextView(ctx).apply{textSize=15f;maxLines=3;setTextColor(fg);ellipsize=android.text.TextUtils.TruncateAt.END})
    addView(ImageView(ctx).apply{scaleType=ImageView.ScaleType.CENTER_CROP},LayoutParams(-1,0,1f))
   }
   val checked=item.id in selected
   box.background=round(if(checked){if(dark)0xff224a76.toInt() else 0xffc7e2ff.toInt()}else if(dark)0xff393a40.toInt() else Color.WHITE,dp(14))
   (box.getChildAt(0) as TextView).text=(if(checked)"✓  " else "")+if(item.pinned)"Đã ghim" else android.text.format.DateUtils.getRelativeTimeSpanString(item.time,System.currentTimeMillis(),60000).toString()
   (box.getChildAt(1) as TextView).apply{text=if(item.photo)"" else item.text.take(200);visibility=if(item.photo)GONE else VISIBLE}
   val image=box.getChildAt(2) as ImageView
   image.visibility=if(item.photo)VISIBLE else GONE
   image.tag=item.id;image.setImageDrawable(null)
   if(item.photo)store.thumbnail(item.id){if(image.tag==item.id)image.setImageBitmap(it)}
   return box
  }
 }
 init{
  orientation=VERTICAL
  setPadding(dp(6),0,dp(6),dp(6))
  addView(actions,LayoutParams(-1,dp(46)))
  grid.apply{
   numColumns=when{resources.configuration.screenWidthDp>=840->4;resources.configuration.screenWidthDp>=600->3;else->2}
   horizontalSpacing=dp(6);verticalSpacing=dp(6)
   this.adapter=this@ClipPanel.adapter
   setOnItemClickListener{_,item,i,_->if(selected.isEmpty())paste(entries[i],item) else toggle(entries[i])}
   setOnItemLongClickListener{_,_,i,_->toggle(entries[i]);true}
  }
  val empty=TextView(ctx).apply{
   setTextColor(fg);gravity=Gravity.CENTER
   text=if(ctx.prefs().getBoolean("history",false))"Chưa có mục nào. Nhấn giữ một mục để quản lý." else "Bật lịch sử trong Cài đặt để lưu các lần sao chép mới."
   setOnClickListener{settings()}
  }
  addView(empty,LayoutParams(-1,0,1f));addView(grid,LayoutParams(-1,0,1f));grid.emptyView=empty
 }
 override fun onAttachedToWindow(){super.onAttachedToWindow();store.watch(refresh);store.prune()}
 override fun onDetachedFromWindow(){store.unwatch(refresh);super.onDetachedFromWindow()}
 private fun settings(){ctx.startActivity(Intent(ctx,Settings::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
 private fun manage(id:String?=null){
  ctx.startActivity(Intent(ctx,ClipManager::class.java).putExtra("id",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
 }
 private fun toggle(e:Entry){if(!selected.add(e.id))selected.remove(e.id);showEntries()}
 private fun showEntries(){
  entries=store.items
  selected.retainAll(entries.map{it.id}.toSet())
  adapter.notifyDataSetChanged()
  actions.removeAllViews()
  fun button(label:String,weight:Float=1f,click:()->Unit){
   actions.addView(TextView(ctx).apply{
    text=label;gravity=Gravity.CENTER;textSize=15f;setTextColor(fg);setOnClickListener{click()}
   },LayoutParams(0,-1,weight))
  }
  if(selected.isEmpty()){
   button("‹",.6f){close()}
   button("Dán mới",1.4f){systemPaste()}
   button("Tìm",1f){manage()}
   button("Chọn",1f){entries.firstOrNull()?.let{toggle(it)}}
   button("⚙",.7f){settings()}
  }else{
   val ids=selected.toSet()
   val pin=entries.any{it.id in ids && !it.pinned}
   button("× "+ids.size){selected.clear();showEntries()}
   button(if(pin)"Ghim" else "Bỏ ghim"){store.pin(ids,pin);selected.clear()}
   if(ids.size==1 && entries.any{it.id in ids && !it.photo})button("Sửa"){manage(ids.first())}
   button("Xóa"){store.remove(ids);selected.clear()}
  }
 }
}
