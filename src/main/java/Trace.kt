package vn.labansung

/** Các phím vừa bấm, chỉ nằm trong bộ nhớ. Chỉ được đưa ra ngoài khi người dùng bấm nút báo lỗi rồi tự gửi. */
object Trace{
 private const val LIMIT=90
 private val steps=ArrayDeque<String>()
 /** [key] vừa bấm làm chữ đang gõ thành [shown]. */
 @Synchronized fun add(key:String,shown:String){
  if(steps.size>=LIMIT)steps.removeFirst()
  steps.addLast(if(shown.isEmpty())key else "$key→$shown")
 }
 @Synchronized fun clear()=steps.clear()
 @Synchronized fun text()=steps.joinToString("  ")
 fun report(version:String,device:String,setup:String,wanted:String,keys:String)=
  "Zenboard $version, $device\n$setup\nMuốn ra: ${wanted.ifBlank{"(chưa ghi)"}}\nPhím vừa gõ: ${keys.ifBlank{"(chưa có)"}}"
}
