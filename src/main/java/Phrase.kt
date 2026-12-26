package vn.labansung

/** Câu đang gõ, để thêm dấu cho cả câu một lượt. */
object Phrase{
 const val MOST=300
 private val stop=Regex("""[.!?…]+["”')]*\s+|\n""")
 private val word=Regex("""\p{L}+""")
 /** Câu hiện tại tính tới con trỏ, bỏ khoảng trắng đầu câu. [cut] là [text] đã bị cắt mất phần đầu: bỏ luôn từ có thể bị cụt. */
 fun last(text:String,cut:Boolean=false):String{
  val from=stop.findAll(text).lastOrNull()?.let{it.range.last+1}
  val s=if(from!=null)text.substring(from) else if(cut)text.substringAfter(' ',"") else text
  return s.trimStart()
 }
 /** Phần lớn các chữ là âm tiết tiếng Việt [viet] viết không dấu, để không mời thêm dấu cho câu tiếng Anh. */
 fun viet(line:String,viet:(String)->Boolean):Boolean{
  val words=word.findAll(line).map{it.value.lowercase()}.toList()
  return words.count(viet)*10>=words.size*8
 }
}
