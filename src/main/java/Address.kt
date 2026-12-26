package vn.labansung

/**
 * Gợi ý phần còn thiếu của email và địa chỉ web. Chỉ nhìn đoạn chữ sát trước con trỏ, chỉ nối thêm.
 * Tên miền gõ nhầm (gmial.con) thì mời bản đúng để chạm, không bao giờ tự sửa.
 */
object Address{
 /** Đọc tối đa chừng này ký tự trước con trỏ. Dài hơn mà không có khoảng trắng thì không đoán. */
 const val MOST=100
 const val SHOWN=6
 /** Số địa chỉ đã học được đứng trước các đuôi có sẵn. */
 private const val OWN=3
 enum class Field{EMAIL,WEB,TEXT,PHONE}
 /** [add] là phần chữ chèn thêm. [full] là nguyên một địa chỉ đã học, khi đó [label] chính là địa chỉ ấy. */
 data class Tip(val label:String,val add:String,val full:Boolean=false,
  /** Số ký tự ngay trước con trỏ bị thay, chỉ khác 0 khi sửa tên miền gõ nhầm. */
  val cut:Int=0,
  /** Nguồn: a địa chỉ, k chữ tắt, l dòng người dùng nhập, n số điện thoại đã học. */
  val kind:Char='a')

 private val mails=listOf("gmail.com","yahoo.com","outlook.com","icloud.com","hotmail.com","yahoo.com.vn")
 private val webs=listOf("com","vn","com.vn","net","org","edu.vn")
 private val sites=listOf("google.com","facebook.com","youtube.com","tiktok.com","shopee.vn","lazada.vn","vnexpress.net")
 /** Tên miền thư có thật dù trông giống lỗi gõ. */
 private val genuine=setOf("mail","ymail","email","fmail","qmail","tmail","cloud")
 /** Kiểu gõ nhầm hay gặp của .com khi không biết tên miền. */
 private val slips=setOf("con","cmo","ocm","comm","cpm","cim","vom","xom")
 private val offices=listOf("com","vn","com.vn","edu.vn")
 private val groups=setOf("com","vn","net","org","edu")
 /** Đuôi đủ rõ để nhận ra trang web giữa câu chữ thường. */
 private val clear=setOf("com","vn","net","org","edu","gov","info","io","app","dev")
 private val tlds=clear+setOf("biz","ai","me","co","us","uk","jp","kr","cn","tw","hk","sg","th","my","id","in","au","ca","de","fr","eu","ru","tv","cc","xyz",
  "shop","store","online","site","tech","cloud","pro","asia","mobi","vip","top","club","live","news","blog","page","link")
 /** Rời ô nhập khi đuôi mới tới đây thì coi như đang gõ dở .com, .net, .org, .edu, .gov. */
 private val halfway=setOf("co","ne","or","ed","go")
 private val local=Regex("""[A-Za-z0-9](?:[A-Za-z0-9._%+-]{0,63})""")
 private val label=Regex("""[A-Za-z0-9](?:[A-Za-z0-9-]{0,62})""")
 private val scheme=Regex("""^https?://""",RegexOption.IGNORE_CASE)
 private val www=Regex("""^www\.""",RegexOption.IGNORE_CASE)

 /** Đoạn liền trước con trỏ, hoặc null khi không đáng xét. Thanh địa chỉ có khoảng trắng nghĩa là đang tìm kiếm. */
 private fun token(text:String,field:Field):String?{
  val s=text.takeLast(MOST)
  if(field==Field.WEB)return s.trimStart().takeIf{t->s.length<MOST && t.none{it.isWhitespace()}}
  val from=s.indexOfLast{it.isWhitespace() || it in ",;<>()\"'"}
  return if(from<0 && s.length>=MOST)null else s.substring(from+1)
 }
 private fun led(t:String)=scheme.containsMatchIn(t) || www.containsMatchIn(t)
 private fun bare(t:String)=t.replace(scheme,"").replace(www,"")

 /** Sai tối đa một chỗ: thừa, thiếu, nhầm một chữ hoặc đảo hai chữ cạnh nhau. */
 private fun close(a:String,b:String):Boolean{
  if(a==b)return true
  val i=a.zip(b).takeWhile{it.first==it.second}.size
  val x=a.substring(i);val y=b.substring(i)
  return x.drop(1)==y.drop(1) || x.drop(1)==y || x==y.drop(1) ||
   x.length>=2 && y.length>=2 && x[0]==y[1] && x[1]==y[0] && x.drop(2)==y.drop(2)
 }
 /** Tên miền đúng mà [host] có vẻ là bản gõ nhầm, hoặc null. [often] là tên miền người dùng đã dùng nhiều lần. */
 private fun meant(host:String,often:List<String>,mail:Boolean):String?{
  val h=host.lowercase()
  val all=(if(mail)mails else sites)+often
  if(h.endsWith('.') || h in all)return null
  val name=h.substringBefore('.');val end=h.substringAfter('.',"")
  for(d in all){
   val n=d.substringBefore('.');val e=d.substringAfter('.')
   if(name!=n && (n.length<5 || name.length<4 || mail && name in genuine || !close(name,n)))continue
   // Đuôi có thật thì tin là người dùng gõ đúng.
   if(if(end.isEmpty())mail && name!=n else end==e || name.length>=4 && end.length>=2 && end.substringAfterLast('.') !in tlds && close(end,e))return d
  }
  return null
 }
 private fun slip(host:String)=host.substringAfterLast('.',"").takeIf{it.lowercase() in slips}
 private fun repair(host:String,often:List<String>,mail:Boolean):List<Tip>{
  meant(host,often,mail)?.let{return listOf(Tip(it,it,cut=host.length))}
  return slip(host)?.let{listOf(Tip(".com","com",cut=it.length))}?:emptyList()
 }
 private fun hosts(list:List<String>,mail:Boolean)=list.filter{('@' in it)==mail}.map{it.substringAfter('@')}.distinct()
 /** Địa chỉ trọn vẹn [a] có tên miền bị nghi gõ nhầm. */
 fun suspect(a:String,often:List<String>):Boolean{
  val mail='@' in a;val h=a.substringAfter('@')
  return meant(h,hosts(often,mail),mail)!=null || slip(h)!=null
 }

 /** Tối đa [SHOWN] gợi ý cho [text]. [known] là các địa chỉ đã học, hay dùng đứng trước. [often] là phần đã dùng nhiều lần. */
 @JvmOverloads fun find(text:String,field:Field,known:List<String> =emptyList(),often:List<String> =emptyList()):List<Tip>{
  val t=token(text,field)?:return emptyList()
  val found=when(field){
   Field.EMAIL->if(t.isEmpty())(if(text.isBlank())own(t,known,true) else emptyList()) else mail(t,known,often,true)
   Field.WEB->if(t.isEmpty())own(t,known,false) else web(t,known,often)
   Field.TEXT->when{
    t.isEmpty()->emptyList()
    led(t)->web(t,known,often)
    '@' in t->mail(t,known,often,false)
    else->(if(t.length>=3)own(t,known,true) else emptyList())+site(t,often)
   }
   Field.PHONE->emptyList()
  }
  return found.distinctBy{it.add.lowercase() to it.cut}.take(SHOWN)
 }
 private fun own(typed:String,known:List<String>,mail:Boolean)=known.asSequence()
  .filter{('@' in it)==mail && it.length>typed.length && it.startsWith(typed,true)}.take(if(typed.isEmpty())SHOWN else OWN)
  .map{Tip(it,it.substring(typed.length),true)}.toList()

 private fun mail(t:String,known:List<String>,often:List<String>,early:Boolean):List<Tip>{
  val at=t.indexOf('@')
  if(at<0)return if(early && local.matches(t))own(t,known,true)+mails.map{Tip("@$it","@$it")} else emptyList()
  if(t.indexOf('@',at+1)>=0 || !local.matches(t.substring(0,at)))return emptyList()
  val host=t.substring(at+1)
  if(host.isNotEmpty() && !shape(host))return emptyList()
  val mine=known.filter{'@' in it}.map{it.substringAfter('@')}.distinct().filter{it !in mails}.take(OWN)
  val near=(mine+mails).filter{it.length>host.length && it.startsWith(host,true)}.map{name->
   val rest=name.substring(host.length)
   Tip(if(rest[0]=='.' || host.endsWith('.'))rest else name,rest)
  }
  val whole=own(t,known,true)
  if(near.isNotEmpty() || (mine+mails).any{it.equals(host,true)})return whole+near
  // Tên miền lạ: đã có đuôi trọn vẹn thì thôi, gõ một chữ thì chưa đoán.
  val fix=repair(host,hosts(often,true),true)
  if('.' !in host)return whole+fix+if(host.length>=2)offices.map{Tip(".$it",".$it")} else emptyList()
  return whole+fix+tail(host,offices,false)
 }
 private fun web(t:String,known:List<String>,often:List<String>):List<Tip>{
  val host=bare(t)
  if(host.isEmpty() || !shape(host) || !led(t) && host.lowercase() in listOf("www","http","https"))return emptyList()
  val mine=own(host,known,false)
  if('.' !in host)return mine+if(host.length>=2 && host.any{it.isLetter()})webs.map{Tip(".$it",".$it")} else emptyList()
  return mine+repair(host,hosts(often,false),false)+tail(host,webs,true)
 }
 /** Tên miền viết giữa câu: phải có ít nhất một chữ của đuôi, nên dấu chấm cuối câu không gây gợi ý. */
 private fun site(t:String,often:List<String>)=if('.' !in t || t.endsWith('.') || t.indexOf('.')<2 || !shape(t) || t.none{it.isLetter()})emptyList() else repair(t,hosts(often,false),false)+tail(t,webs,true)

 /** Chỉ gồm các nhãn tên miền, cho phép một dấu chấm đang chờ ở cuối. */
 private fun shape(host:String)=host.removeSuffix(".").split('.').all{label.matches(it)}
 /** Phần còn thiếu của đuôi đang gõ dở. [grow]: "abc.com" vẫn mời thêm ".vn". */
 private fun tail(host:String,list:List<String>,grow:Boolean):List<Tip>{
  var dot=host.indexOf('.')
  while(dot>=0){
   val name=host.substring(0,dot)
   val part=host.substring(dot+1)
   if(name.any{it.isLetter()} && name.substringAfterLast('.').lowercase() !in groups){
    val got=list.filter{it.length>part.length && it.startsWith(part,true)}.map{s->
     val rest=s.substring(part.length)
     Tip(if(rest[0]=='.' || part.endsWith('.'))rest else ".$s",rest)
    }.filter{grow || it.add[0]!='.'}
    if(got.isNotEmpty())return got
   }
   dot=host.indexOf('.',dot+1)
  }
  return emptyList()
 }

 /** Ký tự có thể nằm trong địa chỉ. Ký tự khác nghĩa là đã gõ xong. */
 fun glue(c:Char,field:Field)=if(field==Field.PHONE)true else if(field==Field.WEB)!c.isWhitespace() else c.isLetterOrDigit() || c in "@./-_:=&%#+~"
 /** Con trỏ đang ở trong một địa chỉ rõ ràng, chữ gõ tiếp phải giữ nguyên, không bỏ dấu. */
 fun inside(text:String,field:Field):Boolean{
  val t=token(text,field)?:return false
  return when(field){
   Field.EMAIL->true
   Field.PHONE->false
   Field.WEB->t.any{it in "./:@"}
   Field.TEXT->led(t) || t.indexOf('@').let{it>0 && t.indexOf('@',it+1)<0 && local.matches(t.substring(0,it))}
  }
 }
 /** [text] kết thúc bằng một tên miền rõ ràng giữa câu, như shopee.vn. */
 fun site(text:String,field:Field)=field==Field.TEXT && token(text,field)?.let{host(it,clear)}!=null

 private fun host(t:String,ends:Set<String>?):String?{
  val h=t.lowercase()
  if('.' !in h || h.endsWith('.') || h.length>MOST || !shape(h))return null
  val end=h.substringAfterLast('.')
  if(end.length !in 2..24 || end.any{it !in 'a'..'z'} || ends!=null && end !in ends)return null
  return h.takeIf{it.substringBeforeLast('.').any(Char::isLetter)}
 }
 /**
  * Địa chỉ trọn vẹn ở cuối [text] để ghi nhớ: email, hoặc riêng tên miền của trang web. Null khi còn dở.
  * [sure]: người dùng đã bấm cách hay Enter. Chỉ rời ô nhập thì đuôi như .co có thể là .com gõ dở.
  */
 fun whole(text:String,field:Field,sure:Boolean):String?{
  if(field==Field.PHONE)return null
  var t=token(text,field)?:return null
  if(field!=Field.WEB)t=t.trimEnd('.','!','?',':')
  val got=when{
   field==Field.EMAIL || field==Field.TEXT && '@' in t && !led(t)->mailbox(t)
   else->{
    val led=led(t)
    var h=t
    if(scheme.containsMatchIn(t))h=t.replace(scheme,"").substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
    else{h=t.substringBefore('/').substringBefore('?').substringBefore('#');if('@' in h)return null}
    host(h.replace(Regex(""":\d{1,5}$"""),"").replace(www,""),if(led)null else if(field==Field.WEB)tlds else clear)
   }
  }
  return got?.takeIf{sure || it.substringAfterLast('.') !in halfway}
 }
 private fun mailbox(t:String):String?{
  val at=t.indexOf('@')
  if(at<1 || t.length>MOST)return null
  val name=t.substring(0,at)
  if(!local.matches(name) || name.endsWith('.') || ".." in name)return null
  return host(t.substring(at+1),null)?.let{name.lowercase()+"@"+it}
 }
 /** [a] đúng dạng mà [whole] trả về, dùng khi đọc lại tệp. */
 fun valid(a:String)=if('@' in a)mailbox(a)==a else host(a,null)==a
}
