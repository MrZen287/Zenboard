package vn.labansung

data class Options @JvmOverloads constructor(val mode:Int=0,val enhanced:Boolean=false,val initial:Boolean=false,
 val finalFast:Boolean=false,val modern:Boolean=false,val english:Boolean=true,
 /** Gõ dấu bằng số: 1 đến 5 là thanh, 6 mũ, 7 móc, 8 trăng, 9 đ, 0 bỏ thanh. */
 val vni:Boolean=false)

object Viet {
 private val groups="aáàảãạ ăắằẳẵặ âấầẩẫậ eéèẻẽẹ êếềểễệ iíìỉĩị oóòỏõọ ôốồổỗộ ơớờởỡợ uúùủũụ ưứừửữự yýỳỷỹỵ".split(" ")
 private val vowels=groups.map{it[0]}
 private val pairs=mapOf("cc" to "ch","gg" to "gi","kk" to "kh","nn" to "ng","qq" to "qu","pp" to "ph","tt" to "th")
 private val en="windows window password facebook google english android samsung hello email message system file files test text keyboard laptop mouse apps app screen office word excel skype work web website browser code java kotlin server search open source download internet user users name number address phone good morning today thanks thank yes no ok hi how are you this is was has as for from with your our their here there where when why please link drive online bank best fast first last time right left settings next song news video music photo show share save love games game big home school student team chat book food free copy paste delete cloud apple microsoft twitter instagram youtube login account order wifi zoom support fold smart new update running photos world data wifi notes play store input typing vietnam vietnamese".split(" ").toSet()
 // Trùng cách gõ Telex của thí, há, hơ, thể, lát. Chỉ giữ tiếng Anh khi từ đứng trước cũng là tiếng Anh.
 private val cues="the a an my your our their its his her in on at to by from for of we they he she it is are be been have had do does did can could will would should what where when why that very just about".split(" ").toSet()
 private val ambiguous=setOf("this","has","how","there","last")
 fun english(s:String)=s in en
 private fun keepEnglish(s:String,after:String)=s.length>=3 && s in en &&
  (s !in ambiguous || after.lowercase() in en || after.lowercase() in cues)
 fun format(raw:String,word:String)=when {
  raw.length>1 && raw.all{it.isUpperCase() || it.isDigit()} -> word.uppercase()
  raw.firstOrNull()?.isUpperCase()==true -> word.replaceFirstChar{it.uppercase()}
  else -> word
 }
 private val engine=com.viettelex.telexcore.TelexEngine().apply{freeMarking=true;autoCircumflex=true}
 private val cluster=Regex("((?:[^aeiouyqw]|(?<=g)i)*u)([sfrxjz]*o[^w]*w)([^w]*)w(.*)",RegexOption.IGNORE_CASE)
 /**
  * Cặp "ươ" có hai chữ mang móc nên bấm w hai lần sau chữ o là để đủ cả hai (duoww, duowcw, duocww → dươ, dươc),
  * bấm lần thứ ba mới là bỏ dấu.
  */
 private fun hooks(raw:String):String{
  val m=cluster.matchEntire(raw)?:return raw
  val (start,first,middle,rest)=m.destructured
  return if(rest.none{it=='w' || it=='W'})start+"w"+first+middle+rest else start+first+middle+rest
 }
 /** Bộ gõ VietTelex: dấu gõ ở đâu trong từ cũng được, thiếu dấu mũ thì tự thêm khi vần bắt buộc có (vietj → việt). */
 private fun telex(raw:String,opt:Options)=synchronized(engine){
  engine.reset();engine.modernTone=opt.modern
  hooks(raw).forEach{engine.feed(it)}
  engine.composed
 }
 private val keys=mapOf('đ' to "dd",'â' to "aa",'ê' to "ee",'ô' to "oo",'ă' to "aw",'ơ' to "ow",'ư' to "uw")
 /** Cùng chữ và cùng thanh, không kể thanh đặt kiểu cũ hay kiểu mới (hòa, hoà). */
 private fun same(a:String,b:String)=a==b || Marks.tone(a)==Marks.tone(b) && Marks.untoned(a)==Marks.untoned(b)
 /** Preserve a partial accented syllable even when it cannot stand alone.
  * Only re-enter composition once the new key gives a plausible continuation. */
 fun continuePartial(prefix:String,key:Char,opt:Options):String?{
  if(prefix==Marks.plain(prefix) || !prefix.all{it.isLetter()})return null
  val change=if(opt.vni)"012345".indexOf(key) else "zsfrxj".indexOf(key.lowercaseChar())
  val extended=if(change<0)prefix+key else prefix
  val base=java.text.Normalizer.normalize(Marks.untoned(extended),java.text.Normalizer.Form.NFC)
  val tone=if(change>=0)change else " \u0301\u0300\u0309\u0303\u0323".indexOf(Marks.tone(prefix)?:' ')
  val k=keys(base,opt)?:return null
  val candidate=if(tone>0)k+(if(opt.vni)"012345" else "zsfrxj")[tone] else k
  val result=render(candidate,opt.copy(english=false))
  return candidate.takeIf{Marks.untoned(result)==Marks.untoned(extended) && (tone<=0 || Marks.tone(result)==" \u0301\u0300\u0309\u0303\u0323"[tone])}
 }
 /** Phím Telex gõ ra đúng chữ [word], hoặc null nếu không gõ lại được. Dùng để sửa tiếp chữ đã viết. */
 fun keys(word:String,opt:Options):String?{
  if(opt.vni)return vniKeys(word,opt)
  var tone=' '
  val out=StringBuilder()
  for(c in word){
   val low=c.lowercaseChar()
   val g=groups.firstOrNull{low in it}
   val base=if(g==null)low else{g.indexOf(low).let{if(it>0)tone=" sfrxj"[it]};g[0]}
   val k=keys[base]?:base.toString()
   out.append(if(c.isUpperCase())k.uppercase() else k)
  }
  if(tone!=' ')out.append(if(word.length>1 && word.all{it.isUpperCase()})tone.uppercaseChar() else tone)
  // Chữ có hai chữ o liền nhau như xoong, goòng gõ bằng ba phím o.
  val k=if("oo" in word.lowercase().map{c->groups.firstOrNull{c in it}?.get(0)?:c}.joinToString(""))out.toString().replace(Regex("oo",RegexOption.IGNORE_CASE)){it.value+it.value.last()} else out.toString()
  return k.takeIf{same(render(it,opt.copy(english=false)),word)}
 }
 private const val HATS="â6ê6ô6ơ7ư7ă8đ9"
 private fun vniKeys(word:String,opt:Options):String?{
  var tone=0
  val out=StringBuilder()
  for(c in word){
   val low=c.lowercaseChar()
   val g=groups.firstOrNull{low in it}
   val base=if(g==null)low else{g.indexOf(low).let{if(it>0)tone=it};g[0]}
   if(base.isDigit())return null
   val at=HATS.indexOf(base)
   val letter=if(at<0)base else "aeoouad"[at/2]
   out.append(if(c.isUpperCase())letter.uppercaseChar() else letter)
   // Một số 7 móc cho cả ươ.
   if(at>=0 && !(base=='ơ' && out.length>1 && out[out.length-2]=='7'))out.append(HATS[at+1])
  }
  if(tone>0)out.append(tone)
  return out.toString().takeIf{same(render(it,opt.copy(english=false)),word)}
 }
 /**
  * Đổi phím VNI sang phím Telex tương đương. Trả về phần Telex và phần đuôi giữ nguyên (sau khi gõ trùng số để bỏ dấu),
  * hoặc null nếu số không có tác dụng lên chữ này.
  */
 private fun vni(raw:String):Pair<String,String>?{
  val letters=StringBuilder()
  var tone=' ';var mark=' ';var stroke=false
  var hooked=0
  var sevens=0
  var tail=""
  for((i,c) in raw.withIndex()){
   if(!c.isDigit()){letters.append(c);continue}
   val now=letters.toString().lowercase()
   fun has(s:String)=now.any{it in s}
   val undo=when(c){
    '9'->{if(!now.startsWith("d"))return null;stroke.also{stroke=!it}}
    '6'->{if(!has("aeo"))return null;(mark==c).also{mark=if(it)' ' else c}}
    // Gõ 7 hai lần cho ư rồi ơ (tu7o7ng) không phải là bỏ dấu.
    '7'->{if(!has("uo"))return null;
     // Hai số 7 sau "uo" là móc cho cả hai chữ, số thứ ba mới là bỏ dấu.
     val pair="uo" in now && !now.startsWith("qu") && sevens==1
     (mark==c && letters.length==hooked && !pair).also{mark=if(it)' ' else c;hooked=letters.length;sevens++}}
    '8'->{if('a' !in now)return null;(mark==c).also{mark=if(it)' ' else c}}
    '0'->{if(tone==' ')return null;tone=' ';false}
    else->{if(!has("aeiouy"))return null;(tone==c).also{tone=if(it)' ' else c}}
   }
   if(undo){tail=raw.substring(i);break}
  }
  var base=letters.toString()
  if(telex(base,Options())!=base){
   return null
  }
  if(stroke)base+="d"
  if(mark=='6')base+=letters.last{it.lowercaseChar() in "aeo"}.lowercaseChar()
  if(mark=='7' || mark=='8')base+=if(sevens==2 && "uo" in base.lowercase())"ww" else "w"
  if(tone!=' ')base+="sfrxj"[tone-'1']
  return base to tail
 }
 /** Phím Telex tương đương để dùng chung phần sửa lỗi. Null khi chữ này không quy đổi được. */
 fun telexKeys(raw:String,opt:Options):String?=if(!opt.vni)raw else vni(raw)?.takeIf{it.second.isEmpty()}?.first
 /** Vừa gõ trùng số để bỏ dấu, ví dụ a11 ra a1. */
 // Chỉ bảo vệ thao tác lặp phím thực sự gỡ dấu. Giữ nguyên kết quả bộ gõ,
 // kể cả khi từ tiếng Anh cần hai chữ giống nhau.
 fun escaped(raw:String,shown:String,opt:Options):Boolean{
  if(opt.vni || raw.length<3)return false
  val k=raw.last().lowercaseChar()
  if(k!=raw[raw.lastIndex-1].lowercaseChar() || k !in "sfrxjaeowd")return false
  if(shown.lastOrNull()?.lowercaseChar()!=k)return false
  val before=render(raw.dropLast(1),opt.copy(english=false))
  return before!=Marks.plain(before) && shown==Marks.plain(shown)
 }
 fun undone(raw:String,opt:Options)=opt.vni && raw.any{it.isDigit()} && vni(raw)?.second?.isNotEmpty()==true
 private val longO=Regex("([bcdghklmnpqrstvx]{0,2})(ooo)([sfrxj]?)(ng|c)([sfrxj]?)",RegexOption.IGNORE_CASE)
 private val long=Regex("([bcdghklmnpqrstvxBCDGHKLMNPQRSTVX]{0,2})(9?)([oO])([1-5]?)([oO])([1-5]?)(ng|c|NG|C|n|N|)([1-5]?)(9?)")
 private fun renderVni(raw:String,opt:Options):String{
  if(raw.none{it.isDigit()})return raw
  // goòng, soóc: thanh nằm ở chữ o thứ hai.
  long.matchEntire(raw)?.let{m->
   val (head,d1,o,t1,o2,t2,coda,t3,d2)=m.destructured
   val t=t1+t2+t3
   val stroke=d1+d2
   if(t.length==1 && (stroke.isEmpty() || stroke.length==1 && head.equals("d",true)))
    return format(raw,(if(stroke.isEmpty())head else "đ")+o+groups[vowels.indexOf('o')][t[0]-'0'].let{if(o2[0].isUpperCase())it.uppercaseChar() else it}+coda)
  }
  val (keys,tail)=vni(raw)?:return raw
  return format(raw.filter{!it.isDigit()},telex(keys,opt))+tail
 }
 @JvmOverloads fun render(raw:String,opt:Options=Options(),after:String=""):String {
  if(opt.vni)return renderVni(raw,opt)
  var s=raw.lowercase()
  if(s.isEmpty() || opt.english && keepEnglish(s,after))return raw
  longO.matchEntire(raw)?.let{m->
   val (head,o,t1,coda,t2)=m.destructured
   val t=t1+t2
   // Ba phím o là hai chữ o thật (xoong, moóc), thanh nằm ở chữ thứ hai.
   if(t.length==1)return format(raw,(if(head.equals("dd",true))"đ" else head.lowercase())+"o"+groups[vowels.indexOf('o')]["zsfrxj".indexOf(t[0].lowercaseChar())].let{if(o[2].isUpperCase())it.uppercaseChar() else it}+coda)
  }
  if(!opt.enhanced && !opt.initial && !opt.finalFast && opt.mode!=1 && s.all{it in 'a'..'z'})return telex(raw,opt)
  if(opt.initial)s=when(s.first()){'f'->"ph";'j'->"gi";'w'->"qu";else->s.take(1)}+s.drop(1)
  if(opt.enhanced)pairs[s.take(2)]?.let{s=it+s.drop(2)}
  var b=""
  var tone=0
  for(c in s){
   val t="zsfrxj".indexOf(c)
   if(t==0 && b=="đ"){b="d";continue}
   if(t>=0 && b.any{it in vowels} && (t!=0 || tone!=0 || b.any{it in "ăâêôơưđ"})){
    if(t==0)b=b.map{val i="ăâêôơưđ".indexOf(it);if(i<0)it else "aaeooud"[i]}.joinToString("")
    if(t==tone && t>0){tone=0;b+=c}else tone=t
    continue
   }
   if(c=='d' && (b.startsWith("d")||b.startsWith("đ"))){
    b=if(b[0]=='d')"đ"+b.drop(1) else "d"+b.drop(1)+c
    continue
   }
   if(opt.enhanced && c=='u' && b.endsWith("u")){b=b.dropLast(1)+"ươ";continue}
   val horn=c=='w'
   if(horn && !b.startsWith("qu") && (b.contains("uo") || b.contains("ưo") || b.contains("uô"))){
    b=b.replace("uo","ươ").replace("ưo","ươ").replace("uô","ươ");continue
   }
   val marks=when(c){
    'a'->"aâăâ";'e'->"eê";'o'->"oôơô";'w'->"uưoơaăâăôơ";else->""
   }
   val undo=when(c){'a'->"âa";'e'->"êe";'o'->"ôo";'w'->"ưuơoăa";else->""}
   if(marks.isNotEmpty()){
    fun swap(table:String,ch:Char)=table.indices.step(2).firstOrNull{table[it]==ch}?.let{table[it+1]}
    var i=b.indexOfLast{it in vowels}
    // Gõ dấu móc sau âm cuối i hoặc y, ví dụ guiwr → gửi.
    if(horn && i>0 && b[i] in "iy" && (swap(marks,b[i-1])?:swap(undo,b[i-1]))!=null)i--
    if(i==1 && b.startsWith("qu") && horn){b+=c;continue}
    if(i>=0){
     val on=swap(marks,b[i])
     val off=if(on==null)swap(undo,b[i]) else null
     if(on!=null || off!=null){
      b=b.replaceRange(i,i+1,(on?:off).toString())
      if(off!=null)b+=c
      continue
     }
    }
   }
   b+=if(c=='w' && opt.mode!=1)"ư" else c
  }
  // Dấu móc gõ sau cùng: cuaw → cưa, huuw → hưu, muwoon → muôn.
  if(!b.startsWith("qu")){
   if(b.endsWith("uă"))b=b.dropLast(2)+"ưa"
   b=b.replace("uư","ưu").replace("ưô","uô")
  }

  if(opt.finalFast && b.any{it in vowels} && !b.endsWith("nh") && !b.endsWith("ch") && !b.endsWith("ng"))
   b=b.dropLast(1)+when(b.last()){'h'->"nh";'k'->"ch";'g'->"ng";else->b.takeLast(1)}
  if(b.contains("ưo") && b.last() !in vowels)b=b.replace("ưo","ươ")
  // Âm tiết mở không có "ươ": thuở, huơ, khuơ.
  if(b.length>2 && b.endsWith("ươ"))b=b.dropLast(2)+"uơ"
  var ids=b.indices.filter{b[it] in vowels}
  if(ids.size>1 && (b.startsWith("qu")||b.startsWith("gi")))ids=ids.drop(1)
  if(tone!=0 && ids.isNotEmpty()){
   val cluster=ids.map{b[it]}.joinToString("")
   val pos=ids.lastOrNull{b[it] in "ăâêôơư"} ?: when{
    ids.size>=3 -> ids[1]
    ids.last()!=b.lastIndex || opt.modern && cluster in listOf("oa","oe","uy")->ids.last()
    else->ids.first()
   }
   b=b.replaceRange(pos,pos+1,groups[vowels.indexOf(b[pos])][tone].toString())
  }
  return format(raw,b)
 }
}
