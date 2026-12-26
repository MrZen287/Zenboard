package vn.labansung

import android.content.Context
import android.graphics.Paint
import android.view.*
import android.widget.*
import com.viettelex.keyboard.EmojiData

/** Bảng emoji đầy đủ: hay dùng, 8 nhóm và kaomoji. Giữ một emoji để chọn màu da. */
class EmojiPanel(ctx:Context,private val dark:Boolean,private val pick:(View,String)->Unit):LinearLayout(ctx){
 private val prefs=ctx.prefs()
 private val tabs=LinearLayout(ctx)
 private val grid=GridView(ctx)
 private var page=0
 private var shown=listOf<String>()
 private val ink=if(dark)0xfffafaff.toInt() else 0xff151519.toInt()
 private val groups=EmojiData.categories
 private val icons=listOf("🕘","😀","🐻","🍔","⚽","🚗","💡","❤️","🚩",":-)","🔍")
 private val kaoIndex=icons.size-2
 private val findIndex=icons.size-1
 private val search=HorizontalScrollView(ctx).apply{visibility=GONE;isHorizontalScrollBarEnabled=false}
 private val chips=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;setPadding(context.dp(4),context.dp(4),context.dp(4),context.dp(4))}
 private var find=""
 private val cells=object:BaseAdapter(){
  override fun getCount()=shown.size
  override fun getItem(i:Int)=shown[i]
  override fun getItemId(i:Int)=i.toLong()
  override fun getView(i:Int,old:View?,parent:ViewGroup):View=(old as? TextView?:cell()).apply{
   text=shown[i];textSize=if(page==kaoIndex)14f else 25f
  }
 }
 private fun recent()=prefs.getString("emojiRecents","").orEmpty().split(' ').filter{it.isNotEmpty()}
 private fun cell()=TextView(context).apply{
  gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(ink);isSingleLine=true
  layoutParams=AbsListView.LayoutParams(-1,context.dp(44))
 }
 init{
  orientation=VERTICAL
  addView(tabs,LayoutParams(-1,context.dp(38)))
  search.addView(chips,FrameLayout.LayoutParams(-2,-1))
  addView(search,LayoutParams(-1,context.dp(42)))
  addView(grid,LayoutParams(-1,0,1f))
  grid.stretchMode=GridView.STRETCH_COLUMN_WIDTH
  grid.selector=round(if(dark)0x33ffffff else 0x22000000,context.dp(10))
  grid.overScrollMode=OVER_SCROLL_NEVER
  grid.adapter=cells
  grid.setOnItemClickListener{_,v,i,_->choose(v,shown[i])}
  grid.setOnItemLongClickListener{_,_,i,_->
   val tones=if(page==kaoIndex)null else EmojiData.toneVariants(shown[i])
   if(tones!=null)showTones(tones)
   tones!=null
  }
  open(if(recent().size<8)1 else 0)
 }
 private fun choose(v:View,s:String){
  if(page!=kaoIndex)prefs.edit().putString("emojiRecents",(listOf(s)+recent()).distinct().take(40).joinToString(" ")).apply()
  pick(v,s)
 }
 private fun tab(s:String,on:Boolean,f:(View)->Unit)=tabs.addView(TextView(context).apply{
  text=s;textSize=if(s.length>3)13f else 19f;gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(ink)
  alpha=if(on)1f else .5f
  if(on)background=android.graphics.drawable.InsetDrawable(round(if(dark)0xff3a3a3d.toInt() else -1,context.dp(12)),context.dp(3))
  setOnClickListener(f)
 },LayoutParams(0,-1,1f))
 private fun showTones(list:List<String>){
  tabs.removeAllViews()
  for(s in list)tab(s,true){choose(it,s);drawTabs()}
  tabs.addView(KeyFace(context,"close",dark).apply{
   label="Đóng";setOnClickListener{drawTabs()}
  },LayoutParams(0,-1,1f))
 }
 private fun drawTabs(){
  tabs.removeAllViews()
  icons.forEachIndexed{i,s->tab(s,i==page){open(i)}}
 }
 private fun open(i:Int){
  page=i
  search.visibility=if(i==findIndex)View.VISIBLE else View.GONE
  shown=when(i){
   0->recent()
   kaoIndex->EmojiData.kaomoji.flatMap{it.items}
   findIndex->{find="";drawChips();searchWords.flatMap{it.third}.distinct()}
   else->groups.getOrNull(i-1)?.emoji.orEmpty()
  }
  grid.columnWidth=context.dp(if(i==kaoIndex)112 else 46)
  grid.numColumns=GridView.AUTO_FIT
  cells.notifyDataSetChanged()
  grid.setSelection(0)
  drawTabs()
 }
 private fun drawChips(){
  chips.removeAllViews()
  for((label,key,emoji) in searchWords){
   val on=key==find
   chips.addView(TextView(context).apply{
    text=label;textSize=13f;gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(ink)
    alpha=if(on)1f else .68f;background=round(if(on)if(dark)0xff3a3a3d.toInt() else -1 else 0x00000000,context.dp(14));minWidth=context.dp(48)
    contentDescription="Tìm emoji $label";setOnClickListener{find=key;shown=emoji;cells.notifyDataSetChanged();grid.setSelection(0);drawChips()}
   },LinearLayout.LayoutParams(-2,-1).apply{marginStart=context.dp(3);marginEnd=context.dp(3)})
  }
 }
 companion object{
  /** Tìm nhanh không cần gõ: các nhóm từ khóa tiếng Việt thường dùng, không phân biệt dấu khi tra. */
  private val searchWords=listOf(
   Triple("cười","cuoi",listOf("😀","😄","😂","🤣","😊","😁","😆","🙂")),
   Triple("buồn","buon",listOf("😢","😭","😞","😔","😟","🥺","😿")),
   Triple("yêu","yeu",listOf("❤️","😍","😘","🥰","💕","💖","💘","💞")),
   Triple("giận","gian",listOf("😡","😠","😤","🤬","💢")),
   Triple("khóc","khoc",listOf("😭","😢","🥲","😿")),
   Triple("cảm ơn","cam on",listOf("🙏","😊","❤️","🤝")),
   Triple("chào","chao",listOf("👋","😊","🙂","🤗")),
   Triple("đồng ý","dong y",listOf("👍","👌","✅","🙆")),
   Triple("không đồng ý","khong dong y",listOf("👎","❌","🙅","🚫")),
   Triple("ngủ","ngu",listOf("😴","🛌","🌙","💤")),
   Triple("mệt","met",listOf("😩","😫","🥱","😪")),
   Triple("vui","vui",listOf("🎉","🥳","😄","🎊","✨")),
   Triple("nóng","nong",listOf("🥵","🔥","☀️","🌡️")),
   Triple("lạnh","lanh",listOf("🥶","❄️","🧊","⛄")),
   Triple("mưa","mua",listOf("🌧️","☔","⛈️","💦")),
   Triple("nắng","nang",listOf("☀️","🌞","🌤️","😎")),
   Triple("đồ ăn","do an",listOf("🍚","🍜","🍛","🍕","🍔","🍟")),
   Triple("cà phê","ca phe",listOf("☕","🥤","🍵")),
   Triple("trà","tra",listOf("🍵","🧋","🫖")),
   Triple("bia","bia",listOf("🍺","🍻","🥂")),
   Triple("hoa","hoa",listOf("🌹","🌸","🌺","💐","🌼")),
   Triple("quà","qua",listOf("🎁","🎀","🎉","💝")),
   Triple("tiền","tien",listOf("💰","💵","💸","🤑","🏦")),
   Triple("điện thoại","dien thoai",listOf("📱","📲","☎️","📞")),
   Triple("máy tính","may tinh",listOf("💻","🖥️","⌨️","🖱️")),
   Triple("nhà","nha",listOf("🏠","🏡","🏘️","🛋️")),
   Triple("xe","xe",listOf("🚗","🏍️","🚲","🚌","🚕")),
   Triple("chúc mừng","chuc mung",listOf("🎉","🥳","🎊","👏","🥂")),
   Triple("sinh nhật","sinh nhat",listOf("🎂","🎉","🎈","🎁","🥳")),
   Triple("Tết","tet",listOf("🧧","🎆","🎇","🏮","🍊")),
   Triple("Giáng sinh","giang sinh",listOf("🎄","🎅","🎁","❄️","⛄")),
   Triple("trái tim","trai tim",listOf("❤️","🧡","💛","💚","💙","💜","🖤","🤍")),
   Triple("ngôi sao","ngoi sao",listOf("⭐","🌟","✨","💫")),
   Triple("lửa","lua",listOf("🔥","💥","✨"))
  )
  fun prepare(){
   val paint=Paint()
   EmojiData.trusted=EmojiData.trustedVersion(android.os.Build.VERSION.SDK_INT)
   EmojiData.glyphCheck={paint.hasGlyph(it)}
  }
 }
}
