package vn.labansung

/** Mặt cười gõ bằng dấu, như :)) hay :v, và các emoji hợp với nó. */
object Faces{
 /** Phím có thể là phím cuối của một mặt cười. Phím khác thì khỏi phải hỏi ô nhập. */
 private const val LAST=")(DPpvV3oO*^_-T@"
 private fun kind(s:String,vararg icons:String)=Regex("(?:$s)$") to icons.toList()
 // Xét lần lượt từ trên xuống, kiểu cụ thể hơn đứng trước.
 private val kinds=listOf(
  kind("""[:=]'-?\(+""","😭","😢","🥺","😿","💔","😞"),
  kind("""[:=]-?\){2,}""","😂","🤣","😆","😄","😁","😹"),
  kind("""[:=]-?\)""","🙂","😊","☺️","😄","😁","🥰"),
  kind("""[:=]-?\({2,}""","😭","😢","🥲","💔","🥺","😩"),
  kind("""[:=]-?\(""","🙁","😞","😔","🥺","😢","😟"),
  kind(""";-?\)+""","😉","😏","😜","😘","😄","🤭"),
  kind("""(?<!\d)[:=]-?D""","😃","😄","😁","😆","🤩","😂"),
  kind("""(?<!\d)[:=]-?[Pp]""","😛","😜","😝","🤪","😋","🤭"),
  kind("""(?<!\d):[vV]""","😆","😂","🤣","😏","🤪","😜"),
  kind("""(?<!\d):3""","😺","🥰","😚","😸","😽","🐱"),
  kind("""(?<!\d):-?[oO]""","😮","😲","😯","😱","🤯","😳"),
  kind("""[:=]-?\*""","😘","😚","😗","💋","❤️","🥰"),
  kind("""<3+""","❤️","🥰","😍","💕","💖","💞"),
  kind("""\^_*\^""","😊","😄","☺️","🥰","😁","🤗"),
  kind("""T+_+T+""","😭","😢","🥲","💔","🥺","😩"),
  kind("""-_+-""","😑","😒","🙄","😐","😮‍💨","😤"),
  kind("""@_*@""","😵","😵‍💫","🤯","😳","🙃","🥴"))
 fun ends(text:String)=text.isNotEmpty() && text.last() in LAST
 /** Mặt cười nằm ngay cuối [text] cùng các emoji để chọn, hoặc null. */
 fun find(text:String):Pair<String,List<String>>?{
  if(!ends(text))return null
  for((r,icons) in kinds)r.find(text)?.let{return it.value to icons}
  return null
 }
}
