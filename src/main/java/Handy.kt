package vn.labansung

/**
 * Gợi ý những thứ người dùng tự nhập: chữ tắt ra nội dung, và dòng hay dùng như số điện thoại, địa chỉ nhà.
 * Chỉ mời để chạm. Chạm thì thay đúng phần đã gõ, bấm xóa ngay sau đó thì trả lại.
 */
object Handy{
 const val MOST=500
 const val PHONE="p"
 const val HOME="a"
 const val OTHER="o"
 private const val SHOWN=6
 /** Gõ chừng này ký tự đầu mới mời cả dòng. */
 private const val LEAST=3
 private fun edge(c:Char)=!c.isLetterOrDigit()
 fun label(s:String)=s.trim().replace(Regex("""\s+""")," ").let{if(it.length>40)it.take(39)+"…" else it}
 fun digits(s:String)=s.filter{it.isDigit() || it=='+'}

 /**
  * [text] là chữ trước con trỏ, [raw] là các phím của từ đang ghép (chữ tắt "as" đã bị đổi thành "á" vẫn khớp).
  * [phones] là số đã học trong ô điện thoại.
  */
 fun find(text:String,field:Address.Field,items:List<Snip>,phones:List<String> =emptyList(),raw:String=""):List<Address.Tip>{
  if(field==Address.Field.PHONE)return phone(text,items,phones)
  val found=ArrayList<Address.Tip>()
  val word=text.takeLastWhile{!edge(it)}
  if(word.isNotEmpty() && (text.length<Address.MOST || word.length<text.length))for(s in items)
   if(s.key.isNotEmpty() && (s.key.equals(word,true) || raw.isNotEmpty() && s.key.equals(raw,true)) && s.text!=word)
    found.add(Address.Tip(label(s.text),s.text,cut=word.length,kind='k'))
  if(field==Address.Field.TEXT)for(s in items)if(s.kind.isNotEmpty()){
   val n=if(s.kind==PHONE)number(text,digits(s.text)) else line(text,s.flat)
   if(n>0)found.add(Address.Tip(label(s.text),s.text,cut=n,kind='l'))
  }
  return found.distinctBy{it.add}.take(SHOWN)
 }
 /** Số ký tự cuối của [text] trùng với phần đầu của [flat], bỏ dấu và không kể hoa thường. 0 là không khớp. */
 private fun line(text:String,flat:String):Int{
  val t=Marks.plain(text.lowercase())
  if(t.length!=text.length)return 0
  for(i in maxOf(0,t.length-flat.length+1)..t.length-LEAST){
   if(i>0 && !edge(t[i-1]) || edge(t[i]) || i==0 && t.length>=Address.MOST)continue
   val n=t.length-i
   if(n<flat.length && t.substring(i).count{!edge(it)}>=LEAST && flat.startsWith(t.substring(i)))return n
  }
  return 0
 }
 private fun number(text:String,want:String):Int{
  val s=text.takeLastWhile{it.isDigit() || it in "+ .-"}.trimStart(' ','.','-')
  if(s.length<text.length && text[text.length-s.length-1].isLetter())return 0
  val d=digits(s)
  return if(d.length>=LEAST && d.length<want.length && want.startsWith(d))s.length else 0
 }
 private fun phone(text:String,items:List<Snip>,phones:List<String>):List<Address.Tip>{
  if(text.length>=Address.MOST)return emptyList()
  val d=digits(text)
  val own=items.filter{it.kind==PHONE}.map{digits(it.text)}
  return (own.map{it to 'l'}+phones.map{it to 'n'}).filter{(n,_)->n.length>d.length && n.startsWith(d)}
   .distinctBy{it.first}.take(SHOWN).map{(n,k)->Address.Tip(n,n,cut=text.length,kind=k)}
 }
 /** Số điện thoại đủ chữ số trong ô điện thoại, hoặc null. Số thẻ và mã ngắn không lọt qua. */
 fun whole(text:String):String?{
  if(text.any{!it.isDigit() && it !in "+ .-()"})return null
  return digits(text).takeIf(::valid)
 }
 private val full=Regex("""0\d{8,10}|\+[1-9]\d{8,12}""")
 fun valid(n:String)=full.matches(n)
}
