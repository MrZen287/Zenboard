package vn.labansung

import java.text.Normalizer

/** Chữ cái tách thành chữ gốc, dấu mũ/móc và thanh. */
object Marks {
 private val flat=Regex("\\p{M}+")
 fun plain(s:String)=if(s.all{it<'\u0080'})s else Normalizer.normalize(s,Normalizer.Form.NFD).replace(flat,"").replace('đ','d').replace('Đ','D')
 private const val TONES="\u0300\u0301\u0303\u0309\u0323"
 fun untoned(s:String)=Normalizer.normalize(s,Normalizer.Form.NFD).filter{it !in TONES}
 fun tone(s:String)=Normalizer.normalize(s,Normalizer.Form.NFD).firstOrNull{it in TONES}
 private fun shape(c:Char)=Normalizer.normalize(c.toString(),Normalizer.Form.NFD).filter{it !in TONES}
 /** Từ [word] còn gõ tiếp được từ phần [typed] mà không phải bỏ dấu đã gõ. */
 fun fits(typed:String,word:String):Boolean{
  if(typed.isEmpty())return true
  if(word.length<typed.length)return false
  val a=typed.lowercase();val b=word.lowercase()
  for(i in a.indices){
   if(a[i]==b[i])continue
   if(plain(a[i].toString())!=plain(b[i].toString()))return false
   val s=shape(a[i])
   if((s.length>1 || s=="đ") && s!=shape(b[i]))return false
  }
  val t=tone(a)?:return true
  return t==tone(b)
 }
 private val open=mapOf("òa" to "oà","óa" to "oá","ỏa" to "oả","õa" to "oã","ọa" to "oạ","òe" to "oè","óe" to "oé","ỏe" to "oẻ","õe" to "oẽ","ọe" to "oẹ","ùy" to "uỳ","úy" to "uý","ủy" to "uỷ","ũy" to "uỹ","ụy" to "uỵ")
 /** Cách đặt dấu kiểu mới của cùng một chữ (hòa thành hoà), hoặc null khi hai kiểu như nhau. */
 fun modern(w:String)=open[w.takeLast(2)]?.takeIf{w.length>1}?.let{w.dropLast(2)+it}
 /** Ngược lại với [modern], để tra bảng. */
 fun classic(w:String):String{val end=w.takeLast(2);if(w.startsWith("qu"))return w;return open.entries.firstOrNull{it.value==end}?.let{w.dropLast(2)+it.key}?:w}
 /** Đổi hỏi thành ngã và ngược lại. */
 fun swapHook(s:String)=Normalizer.normalize(Normalizer.normalize(s,Normalizer.Form.NFD).map{when(it){'\u0309'->'\u0303';'\u0303'->'\u0309';else->it}}.joinToString(""),Normalizer.Form.NFC)
}

class Lexicon @JvmOverloads constructor(words:List<String>,english:Collection<String> = emptyList(),berry:List<String> = emptyList()){
 private val berryRank=berry.withIndex().associate{it.value to it.index}
 private val dict=words.map{it.lowercase()}.filter{it.isNotEmpty()}.toHashSet().also{all->all.addAll(all.mapNotNull(Marks::modern))}
 private val extra=berry.filterNot{it in dict}.groupBy{Marks.plain(it)}
 private val foreign=english.toHashSet()
 private val sorted=english.toTypedArray().apply{sort()}
 /** Phần đầu của một từ tiếng Anh có trong bảng. */
 private fun starts(s:String):Boolean{
  val r=s.lowercase()
  val i=sorted.binarySearch(r)
  return i>=0 || sorted.getOrNull(-i-1)?.startsWith(r)==true
 }
 private val prefixWords=dict.sorted()
 private val accents=dict.groupBy{Marks.plain(it)}
 companion object {
  private const val INSERTS="nghctmpaeiouyăâêôơưáàảãạắằẳẵặấầẩẫậéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ"
  private const val KEYS="abcdefghijklmnopqrstuvwxyz"
  // Phím kề nhau trên QWERTY, cả hàng trên và dưới.
  private val near=mapOf('q' to "wa",'w' to "qeas",'e' to "wrsd",'r' to "etdf",'t' to "ryfg",'y' to "tugh",'u' to "yihj",'i' to "uojk",'o' to "ipkl",'p' to "ol",
   'a' to "qwsz",'s' to "adwezx",'d' to "sferxc",'f' to "dgrtcv",'g' to "fhtyvb",'h' to "gjyubn",'j' to "hkuinm",'k' to "jliom",'l' to "kop",
   'z' to "xas",'x' to "zcsd",'c' to "xvdf",'v' to "cbfg",'b' to "vngh",'n' to "bmhj",'m' to "njk")
  // Viết tắt và tiếng cười, không tự sửa.
  private val slang="ko kg hok hong hem khum dc đc vs cx cg cũg bt bth bjo j z zị zậy ntn nma nhma mn mng mk mik mjk ck vk ny bn bff ib fb zl zalo tiktok app sdt sđt stk ctv tphcm hcm hn vnd vnđ kkk lol wtf omg haha hihi hehe hoho huhu hic hix uhm uhuh ukm uki oke okie okela oki yep yup nope pls thks tks ty btw idk đt đtdđ đk dk tk mk nt cmt rep sml vl vcl vãi ad admin shop ship cod gmail email web wifi sim data".split(" ").toHashSet()
 }
 fun words():Collection<String> =dict
 fun known(s:String)=s.lowercase() in dict
 fun supplemental(s:String)=s.lowercase() in berryRank && !known(s)
 fun foreign(s:String)=s.lowercase() in foreign
 fun slang(s:String)=s.lowercase() in slang

 fun keepEnglish(raw:String,history:List<String>,preferred:Boolean):Boolean{
  if(raw.length<2 || raw.any{it.lowercaseChar() !in 'a'..'z'})return false
  if(raw.drop(1).any{it.isUpperCase()} && raw.any{it.isLowerCase()})return true
  if(!foreign(raw) && !Viet.english(raw.lowercase()))return false
  val recent=history.takeLast(3)
  val last=recent.lastOrNull()?.lowercase().orEmpty()
  if(last.any{it.code>127})return false
  val evidence=recent.count{foreign(it) && !known(it)}
  return evidence>=2 || (preferred && foreign(last) && !known(raw)) ||
   (last in englishCues && !known(raw) && raw.length>=3)
 }
 private val englishCues=setOf("the","in","this","my","your","our","their","to","from","please","hello","with","have","are")
 fun suggest(value:String)=suggest(value,null,"")
 @JvmOverloads fun suggest(value:String,model:WordModel?,previous:String,before:String=""):List<String>{
  val w=value.lowercase()
  val out=linkedSetOf<String>()
  val close=hashSetOf<String>()
  val p=Marks.plain(w)
  val ranked=linkedSetOf<String>()
  if(model!=null && w.length in 2..10 && w==p){
   ranked.addAll(model.rank(p,previous,before))
   if(w !in dict && ranked.isEmpty() && p.length>=4){
    for(i in 1 until p.length){
     val swap=p.take(i-1)+p[i]+p[i-1]+p.drop(i+1)
     model.rank(swap,previous,before).firstOrNull()?.let{ranked.add(it)}
    }
   }
  }
  if(w !in dict && w.length in 3..9){
   for(i in 1 until w.length)out.add(w.take(i-1)+w[i]+w[i-1]+w.drop(i+1))
   for(i in w.indices)out.add(w.removeRange(i,i+1))
   close.addAll(out)
   for(i in 0..w.length)for(c in if(model==null)"nghctmaeiouy" else INSERTS)out.add(w.take(i)+c+w.drop(i))
   for(i in w.indices)near[w[i]]?.forEach{out.add(w.replaceRange(i,i+1,it.toString()))}
   for((a,b) in listOf("ch" to "tr","s" to "x","l" to "n","d" to "gi","r" to "d","ngh" to "ng","gh" to "g","c" to "k")){
    if(w.startsWith(a))out.add(b+w.drop(a.length))
    if(w.startsWith(b))out.add(a+w.drop(b.length))
   }
  }
  out.addAll(accents[p].orEmpty())
  if(w.length>=2 && w !in dict){
   val pos=prefixWords.binarySearch(w).let{if(it<0)-it-1 else it}
   for(i in pos until minOf(prefixWords.size,pos+3)){
    val word=prefixWords[i]
    if(!word.startsWith(w))break
    out.add(word)
   }
  }
  // Đảo chữ và thừa chữ là lỗi thường gặp nhất nên đứng trước, phần còn lại xếp theo ngữ cảnh.
  // A missing letter plus one adjacent-key slip is a suggestion only.
  if(model!=null && w !in dict && ranked.isEmpty() && p.length in 4..7 && out.none{it in dict}){
   for(i in p.indices)for(c in near[p[i]].orEmpty()){
    val changed=p.replaceRange(i,i+1,c.toString())
    for(j in 0..changed.length)for(extra in "aeiouynghct"){
     val candidate=changed.take(j)+extra+changed.drop(j)
     accents[candidate]?.let{out.addAll(it)}
    }
   }
  }
  val found=out.filter{it in dict}
  val (first,rest)=found.partition{it in close}
  val ordered=if(model==null)rest else rest.sortedWith(compareByDescending<String>{model.chance(it,previous,before)}.thenBy{berryRank[it]?:Int.MAX_VALUE})
  return (ranked+first+ordered+extra[p].orEmpty())
   .filter{it!=w}.take(5).map{Viet.format(value,it)}
 }

 /**
  * Sửa ở mức phím đã bấm: chạm nhầm phím kề, đảo, thừa hoặc thiếu một phím, rồi mới bỏ dấu.
  * Nhờ vậy "bkr" ra "bỏ". Trả về null khi không đủ chắc chắn.
  */
 @JvmOverloads fun repair(raw:String,shown:String,opt:Options,model:WordModel,previous:String,before:String="",bold:Boolean=false,spelling:Boolean=false):String?{
  val r=raw.lowercase()
  val s=shown.lowercase()
  if(r.length !in 3..10 || (supplemental(s) && previous.isEmpty()) || s in dict || s in slang || r in slang || r in foreign || Viet.english(r))return null
  if(!r.all{it in 'a'..'z'})return null
  if(raw.drop(1).any{it.isUpperCase()} || raw[0].isUpperCase() && previous.isNotEmpty())return null
  if(r.toSet().size<=2 && r.length>=4)return null
  // A duplicated final consonant has a strong structural signal even for rare words.
  if(r.length>=5 && r.last() in "gh" && r[r.lastIndex-1]==r[r.lastIndex-2] && r[r.lastIndex-1] in "nc"){
   val shorter=r.removeRange(r.lastIndex-1,r.lastIndex)
   val clean=Viet.render(shorter,opt.copy(english=false))
   if(clean in dict && clean.endsWith(shorter.takeLast(2)))return Viet.format(raw,clean)
  }
  val best=HashMap<String,Double>()
  fun offer(word:String,weight:Double){
   val w=word.lowercase()
   if(w in dict){
    val support=if(w in berryRank && previous.isNotEmpty() && model.follows(previous,w))1.04 else 1.0
    best.merge(w,weight*model.chance(w,previous,before)*support,::maxOf)
   }
  }
  val plainOnly=r.none{it in "aeiouy"}
  fun key(k:String,weight:Double){
   val w=Viet.render(k,opt.copy(english=false))
   if(plainOnly && w==k)return
   offer(w,weight)
  }
  // Lỗi chính tả trên chữ đã có dấu.
  offer(Marks.swapHook(s),1.0)
  for((a,b) in listOf("ngh" to "ng","gh" to "g","k" to "c")){
   if(s.startsWith(a))offer(b+s.drop(a.length),1.0)
   else if(s.startsWith(b))offer(a+s.drop(b.length),1.0)
  }
  for(v in accents[Marks.plain(s)].orEmpty())if(s!=Marks.plain(s))offer(v,.6)
  // Lỗi trên từng phím. Đã xét bằng chỗ chạm rồi ([spelling]) thì bỏ qua.
  fun pick():String?{
   val top=best.maxByOrNull{it.value}?:return null
   if(supplemental(s) && !model.follows(previous,top.key))return null
   var second=0.0
   for((k,v) in best)if(k!=top.key && v>second)second=v
   if(top.value<(if(bold)2e-5 else 5e-5) || top.value<second*(if(bold)1.5 else 3.0))return null
   return Viet.format(raw,top.key)
  }
  if(spelling){
   // Tọa độ đúng vẫn có thể đi kèm thứ tự gõ sai. Chỉ xét đảo cặp liền kề.
   if(!supplemental(s) && !foreign(s) && !plausible(s)){
    for(i in 1 until r.length)if(r[i]!=r[i-1])
     key(r.take(i-1)+r[i]+r[i-1]+r.drop(i+1),1.0)
   }
   return pick()
  }
  for(i in r.indices){
   val cut=r.removeRange(i,i+1)
   key(cut,if(i>0 && r[i]==r[i-1])1.0 else .35)
   if(i>0 && r[i]!=r[i-1])key(r.take(i-1)+r[i]+r[i-1]+r.drop(i+1),1.0)
   near[r[i]]?.forEach{key(r.replaceRange(i,i+1,it.toString()),if(i==0).25 else .6)}
  }
  if(r.length in 4..8)for(i in 1..r.length)for(c in KEYS)key(r.take(i)+c+r.drop(i),.12)
  // A duplicated vowel or coda plus one transposition. Avoid an exhaustive two-edit search.
  if(r.length in 5..10 && r.zipWithNext().any{it.first==it.second}){
   for(i in 1 until r.length)if(r[i]==r[i-1]){
    val cut=r.removeRange(i,i+1)
    for(j in 1 until cut.length)if(cut[j-1]!=cut[j])
     key(cut.take(j-1)+cut[j]+cut[j-1]+cut.drop(j+1),.28)
   }
  }
  // Misplaced Telex modifiers, including one duplicate adjacent key.
  if(r.length>=5 && best.isEmpty()){
   val forms=linkedSetOf(r)
   for(i in 1 until r.length)if(r[i]==r[i-1])forms.add(r.removeRange(i,i+1))
   for(form in forms)for(i in 1 until form.length)if(form[i] in "wsfrxj"){
    val cut=form.removeRange(i,i+1)
    key(cut+form[i],.35)
    if(form[i]=='w')for(j in cut.indices)if(cut[j] in "auo")key(cut.take(j+1)+"w"+cut.drop(j+1),.35)
   }
  }
  return pick()
 }

 /** "xinchaof", "xinbchaof" → "xin chào": quên dấu cách hoặc chạm nhầm phím sát dấu cách. */
 fun split(raw:String,shown:String,opt:Options,model:WordModel,previous:String,before:String=""):Pair<String,String>?{
  val r=raw.lowercase()
  if(r.length !in 6..14 || known(shown) || r in foreign || Viet.english(r) || !r.all{it in 'a'..'z'} || raw.drop(1).any{it.isUpperCase()})return null
  val plainOpt=opt.copy(english=false)
  var best:Pair<String,String>?=null
  var top=0.0
  for(i in 2..r.length-2){
   val a=Viet.render(r.take(i),plainOpt)
   if(a !in dict)continue
   for(skip in 0..1){
    if(skip==1 && (r[i] !in "cvbnm" || i>r.length-3))continue
    val b=Viet.render(r.drop(i+skip),plainOpt)
    if(b !in dict || !model.follows(a,b))continue
    val score=model.chance(a,previous,before)*model.chance(b,a,previous)*(if(skip==1).3 else 1.0)
    if(score>top){top=score;best=a to b}
   }
  }
  if(top<3e-7)return null
  return best?.let{Viet.format(raw.take(1),it.first) to it.second}
 }

 private val confused=object:LinkedHashMap<String,List<Pair<String,Double>>>(64,.75f,true){
  override fun removeEldestEntry(e:MutableMap.MutableEntry<String,List<Pair<String,Double>>>)=size>300
 }
 /** Các âm tiết hay bị lẫn với [word]: hỏi/ngã, s/x, tr/ch, d/gi/r, l/n, âm cuối, thiếu dấu. */
 /** Chữ tục nhưng người ta gõ có chủ ý, không tự đổi thành chữ gần giống. */
 private val blunt="đĩ lồn cặc buồi địt đụ đéo đếch đít cứt ỉa đái dâm vú chó".split(" ").toHashSet()
 private fun confusions(word:String)=synchronized(confused){confused.getOrPut(word){
  if(word in blunt)return@getOrPut emptyList()
  val out=HashMap<String,Double>()
  fun add(w:String,p:Double){if(w!=word && w in dict)out.merge(w,p,::maxOf)}
  fun both(w:String,p:Double){add(w,p);add(Marks.swapHook(w),p*.5)}
  add(Marks.swapHook(word),1.0)
  for((a,b) in listOf("s" to "x","tr" to "ch","d" to "gi","d" to "r","gi" to "r","l" to "n","v" to "d","d" to "đ","ng" to "ngh","g" to "gh","c" to "k")){
   if(word.startsWith(a) && !(a=="s" && word.startsWith("sh")))both(b+word.drop(a.length),if(a=="d" && b=="đ").3 else .6)
   if(word.startsWith(b))both(a+word.drop(b.length),if(a=="d" && b=="đ").3 else .6)
  }
  for((a,b) in listOf("n" to "ng","t" to "c","n" to "nh","t" to "ch","i" to "y","o" to "u")){
   if(word.endsWith(a))both(word.dropLast(a.length)+b,.4)
   if(word.endsWith(b))both(word.dropLast(b.length)+a,.4)
  }
  // Thiếu hoặc nhầm dấu mũ, móc và thanh: hai chữ chỉ khác một lần gõ dấu.
  for(w in accents[Marks.plain(word)].orEmpty())add(w,if(Marks.fits(word,w)).35 else .12)
  out.toList()
 }}
 /** Từ có nghĩa nhưng sai ngữ cảnh, xét theo hai từ đứng trước. */
 fun context(word:String,model:WordModel,previous:String,before:String="",ratio:Double=400.0):String?{
  val w=word.lowercase()
  if(previous.isEmpty() || w !in dict)return null
  val own=model.chance(w,previous,before)+1e-9
  val (best,score)=confusions(w).filter{model.follows(previous,it.first)}
   .map{it.first to it.second*model.chance(it.first,previous,before)}.maxByOrNull{it.second}?:return null
  return if(score>own*ratio && score>.004)Viet.format(word,best) else null
 }
 /** Xem lại từ trước khi đã biết từ sau: "củng không" → "cũng không". */
 fun review(word:String,following:String,model:WordModel,previous:String="",ratio:Double=400.0):String?{
  val w=word.lowercase()
  val f=following.lowercase()
  if(w !in dict || f !in dict)return null
  fun joint(x:String)=(model.chance(x,previous)+1e-8)*(model.chance(f,x,previous)+1e-8)
  val own=joint(w)
  val (best,score)=confusions(w).filter{model.follows(it.first,f)}
   .map{it.first to it.second*joint(it.first)}.maxByOrNull{it.second}?:return null
  return if(score>own*ratio && score>2e-7)Viet.format(word,best) else null
 }

 private val form=Regex("(?:ngh|ng|nh|gh|gi|kh|ph|qu|th|tr|ch|[bcdđghklmnpqrstvx])?[aeiouy]{1,3}(?:ng|nh|ch|[cmnpt])?")
 private val onset=Regex("^(?:ngh|ng|nh|gh|gi|kh|ph|qu|th|tr|ch|[bcdghklmnpqrstvx])?")
 private fun rime(s:String)=s.replace(onset,"")
 // Mọi phần đầu của vần có trong từ điển, để không đổi hiển thị khi đang gõ dở.
 private val rimes=accents.keys.filter{form.matches(it)}.flatMapTo(hashSetOf()){w->rime(w).let{r->(0..r.length).map(r::take)}}
 fun plausible(s:String):Boolean{
  if(known(s))return true
  val p=Marks.plain(s.lowercase())
  return form.matches(p) && rime(p) in rimes || p.none{it in "aeiouy"}
 }
 /** Phần đang gõ là tiếng Anh: không thể là âm tiết tiếng Việt, hoặc từ trước chỉ có trong tiếng Anh. */
 fun sounds(raw:String,shown:String,previous:String):Boolean{
  val r=raw.lowercase()
  if(r.length<2 || !r.all{it in 'a'..'z'})return false
  if(previous.length>2 && foreign(previous) && !known(previous))return true
  // Chữ w đứng đầu rồi tới a, e, i, h, o hầu như luôn là từ tiếng Anh (work, week, what).
  if(r.length>=3 && r[0]=='w' && r[1] in "aeiho")return true
  return r.length>=3 && shown.equals(raw,true) && !plausible(r)
 }
 /**
  * Xóa đúng một chữ đang thấy. Trả về phím còn lại và cờ báo giữ nguyên văn: true nghĩa là phần còn lại
  * không có cách gõ tương ứng nên phải hiện y như thế.
  */
 fun erase(raw:String,shown:String,opt:Options,previous:String="",strict:Boolean=true):Pair<String,Boolean>{
  val rest=shown.dropLast(1)
  if(rest.isEmpty())return "" to false
  val cut=raw.dropLast(1)
  if(show(cut,opt,previous,strict)==rest)return cut to false
  val typed=Viet.keys(rest,opt)
  return if(typed!=null && show(typed,opt,previous,strict)==rest)typed to false else rest to true
 }
 /** Kiểm tra bằng cùng ngữ cảnh và chế độ chính tả với ô nhập. */
 fun resumePartial(prefix:String,key:Char,opt:Options,previous:String,strict:Boolean):String?{
  val keys=Viet.continuePartial(prefix,key,opt)?:return null
  val candidate=show(keys,opt,previous,strict)
  val appended=key.isLetter() && (opt.vni || key.lowercaseChar() !in "zsfrxj")
  val expected=Marks.plain(prefix)+(if(appended)key.toString() else "")
  return keys.takeIf{Marks.plain(candidate)==expected}
 }
 /** Chữ hiển thị khi đang gõ. */
 @JvmOverloads fun show(raw:String,opt:Options,previous:String="",strict:Boolean=true):String{
  if(!opt.vni && opt.english && raw.lowercase() in setOf("last","this","has","there","how") &&
    previous.isNotBlank() && foreign(previous) && !known(previous))return raw
  val word=Viet.render(raw,opt,previous)
  if(!strict || word==raw || Viet.undone(raw,opt))return word
  // Gõ trùng phím để bỏ dấu rồi thì từ đó về sau mỗi phím thêm đúng một chữ (ooo → oo, oooo → ooo).
  if(!opt.vni && word.length<raw.length && word==Marks.plain(word) && !(opt.english && foreign(raw))){
   val shown=show(raw.dropLast(1),opt,previous,strict)
   return if(shown==Marks.plain(shown))shown+raw.last() else word
  }
  if(!plausible(word)){
   // Chữ đã đủ mũ và thanh mà lỡ chạm thêm một phím: giữ chữ đó, chỉ thêm phím vừa chạm thay vì bung hết ra.
   val shown=show(raw.dropLast(1),opt,previous,strict)
   val kept=known(shown) && raw.length-1-shown.length>=2 || shown!=raw.dropLast(1) && !plausible(shown)
   return if(kept && raw.last().isLetter() && !starts(raw))shown+raw.last() else raw
  }
  if(opt.english && !known(word) && foreign(raw))return raw
  return word
 }
}
