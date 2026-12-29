package vn.labansung

import java.text.Normalizer
import kotlin.math.ln

/** Thêm dấu cho cả đoạn gõ không dấu: chọn chuỗi từ hợp nhau nhất theo [WordModel]. Hàm thuần, chạy được ở luồng nền. */
class Restore(private val model:WordModel){
 private class Path(val score:Double,val word:String,val before:String,val from:Path?)
 private companion object{
  const val WIDTH=16
  /** Địa chỉ, tên tài khoản, thẻ và chữ dính số thì để nguyên. */
  val skip=Regex("""\S*(?:://|www\.|@|#|\d)\S*|\S+\.\p{L}{2,}\S*""")
  val words=Regex("""\p{L}+""")
  val stop=Regex("""[.!?…\n]""")
 }
 /** Chữ có ít nhất [least] từ và gần như không có dấu, đáng để mời thêm dấu. */
 fun bare(text:String,least:Int=3):Boolean{
  val all=words.findAll(clean(text)).map{it.value.lowercase()}.toList()
  return all.size>=least && all.count{Marks.plain(it)!=it}*5<=all.size
 }
 private fun clean(text:String)=skip.replace(text){" ".repeat(it.value.length)}
 /** Cả [text] sau khi thêm dấu, giữ hoa thường, dấu câu, khoảng trắng và từ đã có dấu. Null nếu không đổi gì. */
 fun mixed(text:String):String?{
  // Chỉ dùng khi người gõ yêu cầu sửa cả câu. Không đổi mã, tên miền, email.
  val masked=clean(text)
  val base=StringBuilder(text)
  for(m in words.findAll(masked).toList().asReversed()){
   val w=m.value
   if(w.drop(1).any{it.isUpperCase()})continue
   val replacement=when(w.lowercase()){
    "ddang"->"đang"
    "haowcj","thươgn","đwuọc","homnay","khongbiet"->Fixes.words[w.lowercase()]
    else->null
   }?:continue
   base.replace(m.range.first,m.range.last+1,Viet.format(w,replacement))
  }
  val normalized=base.toString()
  return line(normalized)?:normalized.takeIf{it!=text}
 }
 fun line(text:String):String?{
  if(!Normalizer.isNormalized(text,Normalizer.Form.NFC))return null
  val out=StringBuilder(text)
  val found=words.findAll(clean(text)).toList()
  var i=0
  while(i<found.size){
   var j=i+1
   while(j<found.size && !stop.containsMatchIn(text.substring(found[j-1].range.last+1,found[j].range.first)))j++
   val part=found.subList(i,j)
   best(part.map{it.value.lowercase()}).forEachIndexed{n,w->
    val old=part[n]
    if(w.length==old.value.length)w.forEachIndexed{k,c->out.setCharAt(old.range.first+k,if(old.value[k].isUpperCase())c.uppercaseChar() else c)}
   }
   i=j
  }
  return out.toString().takeIf{it!=text}
 }
 private fun best(line:List<String>):List<String>{
  var top=listOf(Path(0.0,"","",null))
  for(w in line){
   val options=if(Marks.plain(w)!=w)listOf(w) else model.marked(w).map{it.lowercase()}.filter{it.length==w.length}.distinct().ifEmpty{listOf(w)}
   top=top.flatMap{p->options.map{Path(p.score+ln(model.fit(it,p.word,p.before)),it,p.word,p)}}
    .sortedByDescending{it.score}.distinctBy{it.word+" "+it.before}.take(WIDTH)
  }
  val out=ArrayList<String>()
  var p:Path?=top.first()
  while(p?.from!=null){out.add(p.word);p=p.from}
  return out.asReversed()
 }
}
