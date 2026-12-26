package vn.labansung

object InputPolicy {
 fun protectedName(raw:String,previous:String)=raw.drop(1).any{it.isUpperCase()} ||
  (raw.firstOrNull()?.isUpperCase()==true && previous.isNotBlank())

 // Keep the whitespace before the target. A gesture starting just after a space
 // consumes trailing whitespace together with the preceding word.
 private val token=Regex("""\S+\s*""")
 fun eraseLength(text:String,count:Int):Int{
  if(count<=0)return 0
  val matches=token.findAll(text).toList()
  if(matches.isEmpty())return text.length
  return text.length-matches[(matches.size-count).coerceAtLeast(0)].range.first
 }

 fun offset(mean:Float,samples:Int):Float=if(samples<24)0f else mean.coerceIn(-.12f,.12f)
 fun update(mean:Float,samples:Int,sample:Float):Float=
  mean+(sample.coerceIn(-.42f,.42f)-mean)/(samples+1).coerceIn(1,96)
 /** Có bỏ hàng số trên trang chữ không. Gõ VNI cần các phím số để bỏ dấu nên hàng số luôn hiện. */
 fun noDigits(hide:Boolean,vni:Boolean)=hide && !vni
 /** Chữ số của phím [c] khi không có hàng số: q là 1, p là 0. */
 fun digit(c:Char)="qwertyuiop".indexOf(c).let{if(it<0)"" else ((it+1)%10).toString()}
 /** Ô văn bản thường, hoặc ô tự viết khai báo lớp TYPE_NULL nhưng vẫn có cờ văn bản (như ô tìm kiếm Shopee). */
 fun editable(type:Int)=((type and 0xf)==1)||((type and 0xf)==0 && (type and 0xfff000)!=0)
 fun picker(mode:Int,systemButton:Boolean)=mode==1 || (mode==0 && !systemButton)
 fun appId(group:String,app:String):String{
  if(app.isEmpty())return group
  val token=java.security.MessageDigest.getInstance("SHA-256").digest(app.toByteArray())
  return "p"+token.take(8).joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
 }
 /**
  * Dồn bàn phím về một bên bao nhiêu phần trăm bề rộng màn hình: âm là sang trái, dương là sang phải.
  * [side] là bố cục đang dùng, [hand] là tùy chọn Một tay. Một tay chỉ có ở màn hẹp và thay cho [side], không cộng dồn. Bàn phím nổi thì không dồn.
  */
 fun lean(wide:Boolean,floating:Boolean,side:Int,hand:Int)=when{
  floating->0
  !wide && hand==1-> -22
  !wide && hand==2->22
  side==Fold.LEFT-> -20
  side==Fold.RIGHT->20
  else->0
 }
 fun touchZone(wide:Boolean,split:Boolean,right:Boolean,key:String)=
  (if(wide)"inner" else "cover")+(if(split)"Split" else "Full")+(if(right)"R" else "L")+key
 val labels=linkedMapOf("▣" to "Bộ nhớ tạm","snip" to "Mẫu câu","edit" to "Chỉnh văn bản","⚙" to "Cài đặt",
   "float" to "Bàn phím nổi","tone" to "Thêm dấu","⌨" to "Chọn bàn phím")
 fun liveCode(time:Long,now:Long,used:Long)=time>used && now-time in 0L until 60000L
 fun tools(pins:List<String>,tone:Boolean,picker:Boolean,more:Boolean):List<String>{
  val available=labels.keys.filter{(tone || it!="tone") && (picker || it!="⌨")}
  val first=pins.filter{it in available}.ifEmpty{available.take(4)}
  val extra=available-first.toSet()
  return if(extra.isEmpty())first else (if(more)extra else first)+"⋯"
 }
 fun pinned(value:String?)=value?.split(',')?.filter{it in labels}?.distinct()?.take(4)?:labels.keys.take(4)
}

/** Chỉ điều chỉnh độ phân tán trong bộ gợi ý. Không lưu lịch sử gõ. */
class TypingCadence{
 private var last=-1L
 private var average=180f
 fun factor(time:Long):Float{
  val gap=time-last
  average=if(last<0 || gap !in 1..750L)180f else .7f*average+.3f*gap
  last=time
  return (1f+(180f-average)/1500f).coerceIn(.95f,1.06f)
 }
}
