package vn.labansung

import java.text.Normalizer
import kotlin.math.pow

/**
 * Những gì bàn phím học được từ người dùng: số lần một từ đứng sau tối đa ba từ trước nó.
 * Từ dùng gần đây nặng hơn từ dùng đã lâu. Không lưu giờ giấc, tên ứng dụng hay nội dung ô nhập.
 */
class Habits {
 class Cell(var n:Double,val flat:String)
 class Node{
  var sum=0.0
  val next=LinkedHashMap<String,Cell>()
 }
 private val nodes=HashMap<String,Node>()
 private val kept=LinkedHashSet<String>()
 /** Chữ gõ sai hoặc viết tắt, và chữ người dùng đã đổi nó thành. */
 private val fixes=LinkedHashMap<String,LinkedHashMap<String,Int>>()
 /** Email và tên miền đã gõ trọn, kèm số lần dùng. Mới dùng nằm cuối, nên không cần lưu giờ giấc. */
 private val book=LinkedHashMap<String,Int>()
 /** Số điện thoại gõ đủ trong ô điện thoại, kèm số lần. */
 private val phones=LinkedHashMap<String,Int>()
 private var size=0
 /** Vài trăm từ vừa gõ, chỉ nằm trong bộ nhớ: đang nói chuyện gì thì từ của chuyện đó dễ gặp lại. */
 private val lately=ArrayDeque<String>()
 private val fresh=HashMap<String,Int>()
 /** Mỗi lần học nặng hơn lần trước một chút, nên các lần cũ tự nhẹ dần mà không phải tính lại. */
 private var unit=1.0
 /** Ngưỡng hiện cụm, tự nâng khi đoán sai và tự hạ khi đoán đúng. */
 var bar=START
  private set
 private val valid=Regex("[a-zàáâãèéêìíòóôõùúýăđĩũơưạ-ỹ]{1,12}")
 companion object{
  const val LIMIT=24000
  const val RECENT=120
  const val FLOOR=.12
  const val ORDER=3
  private const val KEPT="="
  private const val BAR="#"
  private const val FIX="~"
  private const val FIXES=600
  private const val BOOK=">"
  const val PLACES=100
  private const val PHONE="+"
  const val PHONES=20
  const val OFTEN=3
  /** Đổi giống nhau chừng này lần thì lần sau tự đổi. */
  private const val SURE=2
  /** Sau chừng này từ thì một lần gõ cũ còn nặng một nửa. */
  const val HALF=3500.0
  const val START=.3
  const val TARGET=.5
  const val STEP=.02
  fun flat(word:String)=Marks.plain(word)
 }
 private fun fine(w:String)=valid.matches(w) && !ClipRules.sensitive(w)
 /** Tối đa ba từ cuối dùng được, dừng ở từ lạ gần nhất. */
 fun context(words:List<String>)=words.map{it.lowercase()}.takeLastWhile(::fine).takeLast(ORDER)
 private fun add(key:String,w:String,n:Double){
  val node=nodes.getOrPut(key){Node()}
  val cell=node.next.getOrPut(w){size++;Cell(0.0,flat(w))}
  cell.n+=n;node.sum+=n
 }
 /**
  * [kind] là loại ứng dụng (một chữ: c trò chuyện, m thư và tài liệu, s tìm kiếm). Mỗi loại có thêm bảng riêng
  * đè nhẹ lên bảng chung, nên nhắn tin và viết thư không lẫn giọng nhau.
  */
 @JvmOverloads fun learn(before:List<String>,word:String,kind:String=""):Boolean{
  val w=word.lowercase()
  if(!fine(w) || w.length<2 && w !in "aàáạảăâeêiíìịỉoóòọỏôơuúùủụưừứýỳỵỷy")return false
  unit*=2.0.pow(1/HALF)
  val c=context(before)
  for(k in 0..c.size)add(c.takeLast(k).joinToString(" "),w,unit)
  if(kind.isNotEmpty())for(k in 0..minOf(1,c.size))add(own(kind,c.takeLast(k)),w,unit)
  lately.addLast(w);fresh.merge(w,1,Int::plus)
  if(lately.size>RECENT)lately.removeFirst().let{if(fresh.merge(it,-1,Int::plus)==0)fresh.remove(it)}
  if(unit>1e6)rescale()
  if(size>LIMIT)prune()
  return true
 }
 fun own(kind:String,c:List<String>)=("@"+kind+" "+c.joinToString(" ")).trim()
 fun learn(previous:String,word:String)=learn(if(previous.isEmpty())emptyList() else listOf(previous),word)
 /** Rút lại một lần học, khi người dùng xóa hoặc sửa từ vừa gõ. */
 fun forget(before:List<String>,word:String,kind:String=""){
  val w=word.lowercase()
  val c=context(before)
  val keys=(0..c.size).map{c.takeLast(it).joinToString(" ")}+if(kind.isEmpty())emptyList() else (0..minOf(1,c.size)).map{own(kind,c.takeLast(it))}
  for(key in keys){
   val node=nodes[key]?:continue
   val cell=node.next[w]?:continue
   val n=minOf(unit,cell.n)
   cell.n-=n;node.sum-=n
   if(cell.n<.02*unit)drop(key,node,w)
  }
 }
 private fun drop(key:String,node:Node,w:String){
  node.sum-=node.next.remove(w)?.n?:0.0;size--
  if(node.next.isEmpty())nodes.remove(key)
 }
 private fun rescale(){
  for(node in nodes.values){node.sum/=unit;for(c in node.next.values)c.n/=unit}
  unit=1.0
 }
 /** Đầy thì bỏ phần nhẹ nhất trước, cụm dài bỏ trước từ đơn. */
 private fun prune(){
  class Item(val key:String,val w:String,val n:Double)
  val all=nodes.flatMap{(k,node)->
   val depth=if(k.isEmpty())0 else k.count{it==' '}+if(k[0]=='@')0 else 1
   node.next.map{(w,c)->Item(k,w,c.n*(1.3-.2*depth))}}.sortedBy{it.n}
  for(i in all.take(size-LIMIT*17/20))nodes[i.key]?.let{drop(i.key,it,i.w)}
 }
 /** Tỉ lệ của [word] trong những từ vừa gõ. */
 fun recent(word:String)=if(lately.isEmpty())0.0 else (fresh[word]?:0)/(lately.size+20.0)
 fun node(key:String)=nodes[key]
 fun strength(cell:Cell?)=(cell?.n?:0.0)/unit
 fun total(node:Node?)=(node?.sum?:0.0)/unit
 /** Số lần đã gõ [word], đã trừ phần cũ đi. */
 fun count(word:String)=strength(nodes[""]?.next?.get(word.lowercase()))
 fun uses(previous:String,word:String)=strength(nodes[previous.lowercase()]?.next?.get(word.lowercase()))>=1.5
 fun score(right:Boolean){bar=(bar+if(right)-STEP*(1-TARGET) else STEP*TARGET).coerceIn(FLOOR,.7)}
 private val phrase=Regex("[a-zàáâãèéêìíòóôõùúýăđĩũơưạ-ỹ]{1,12}( [a-zàáâãèéêìíòóôõùúýăđĩũơưạ-ỹ]{1,12}){0,2}")
 /** Người dùng đã đổi [wrong] thành [right]. */
 fun correct(wrong:String,right:String):Boolean{
  val a=wrong.lowercase();val b=right.lowercase()
  if(a==b || a.length<2 || a in kept || !valid.matches(a) || !phrase.matches(b) || ClipRules.sensitive(a))return false
  val row=fixes.remove(a)?:LinkedHashMap()
  row[b]=((row[b]?:0)+1).coerceAtMost(99)
  fixes[a]=row
  if(fixes.size>FIXES)fixes.remove(fixes.keys.first())
  return true
 }
 /** Cách sửa đã học cho [word]. [sure]: chỉ khi đã lặp lại và gần như luôn sửa thành một chữ. */
 fun fix(word:String,sure:Boolean):String?{
  val row=fixes[word.lowercase()]?:return null
  // Tần suất dùng chỉ phân hạng các gợi ý ngang phiếu. Không hạ ngưỡng tự sửa.
  val best=row.maxWithOrNull(compareBy<Map.Entry<String,Int>>{it.value}.thenBy{count(it.key)})?:return null
  return best.key.takeIf{!sure || best.value>=SURE && best.value>=.7*row.values.sum()}
 }
 fun unfix(word:String){fixes.remove(word.lowercase())}
 fun vocabulary():List<String>{
  val all=linkedSetOf<String>()
  all.addAll(nodes[""]?.next?.keys.orEmpty())
  all.addAll(kept)
  all.addAll(fixes.keys)
  for(row in fixes.values)for(target in row.keys)all.addAll(target.split(' '))
  return all.toList()
 }
 fun forgetEverywhere(word:String){
  val w=word.lowercase()
  if(!valid.matches(w))return
  for(key in nodes.keys.toList()){
   val node=nodes[key]?:continue
   if(w in key.split(' ')){
    size-=node.next.size
    nodes.remove(key)
   }else if(w in node.next)drop(key,node,w)
  }
  lately.removeAll{it==w};fresh.remove(w);kept.remove(w);fixes.remove(w)
  // Nếu chỉ xóa một đích có thể vô tình biến lựa chọn yếu thành tự sửa.
  fixes.entries.removeAll{entry->entry.value.keys.any{w in it.split(' ')}}
 }
 fun learned()=fixes.entries.reversed().mapNotNull{(a,_)->fix(a,true)?.let{a to it}}
 /**
  * Đoán cụm từ chữ cái đầu ("ntn" ra "như thế nào"), chỉ lấy cụm người dùng đã gõ liền nhau ít nhất ba lần.
  */
 fun expand(letters:String):String?{
  val s=Marks.plain(letters.lowercase())
  if(s.length !in 3..4 || s.any{it !in 'a'..'z' || it in "aeiou"})return null
  var best:Pair<List<String>,Double>?=null
  fun walk(done:List<String>,least:Double){
   if(done.size==s.length){if(least>(best?.second?:0.0))best=done to least;return}
   val from=nodes[done.takeLast(2).joinToString(" ")]?:return
   for((w,c) in from.next)if(c.flat[0]==s[done.size] && strength(c)>=2.5)walk(done+w,minOf(least,strength(c)))
  }
  walk(emptyList(),1e9)
  return best?.first?.joinToString(" ")
 }
 fun keep(word:String){if(valid.matches(word.lowercase())){kept.add(word.lowercase());if(kept.size>800)kept.remove(kept.first());unfix(word)}}
 fun kept(word:String)=word.lowercase() in kept
 /** Nhớ thêm một lần dùng địa chỉ. Đầy thì bỏ cái ít dùng nhất, trong số đó bỏ cái lâu không dùng. */
 fun address(a:String):Boolean{
  if(!Address.valid(a))return false
  // Tên miền trông như gõ nhầm: lần đầu chỉ ghi dấu 0, gõ y hệt lần nữa mới tính là đã học.
  val n=book.remove(a)
  book[a]=if(n==null && Address.suspect(a,often()))0 else ((n?:0)+1).coerceAtMost(9999)
  if(book.size>PLACES)book.entries.filter{it.key!=a}.minByOrNull{it.value}?.let{book.remove(it.key)}
  return true
 }
 fun dropAddress(a:String)=book.remove(a)!=null
 /** Dùng nhiều đứng trước, bằng nhau thì mới dùng đứng trước. */
 fun addresses()=book.entries.filter{it.value>0}.map{it.key to it.value}.asReversed().sortedByDescending{it.second}.map{it.first}
 fun phone(n:String):Boolean{
  if(!Handy.valid(n))return false
  phones[n]=((phones.remove(n)?:0)+1).coerceAtMost(9999)
  if(phones.size>PHONES)phones.entries.filter{it.key!=n}.minByOrNull{it.value}?.let{phones.remove(it.key)}
  return true
 }
 fun dropPhone(n:String)=phones.remove(n)!=null
 /** Chỉ những số đã gõ từ hai lần trở lên. */
 fun phones()=phones.entries.filter{it.value>=2}.map{it.key to it.value}.asReversed().sortedByDescending{it.second}.map{it.first}
 /** Địa chỉ dùng đủ nhiều để lấy tên miền làm chuẩn khi bắt lỗi gõ. */
 fun often()=addresses().filter{(book[it]?:0)>=OFTEN}
 fun encode()=copy().encode()
 /** Bản chép nhanh của mọi dữ liệu. Chép thì phải khóa, còn đổi ra chữ (chậm hơn nhiều) làm sau khi đã mở khóa. */
 fun copy():Copy{
  val all=nodes.values.sumOf{it.next.size}
  val froms=arrayOfNulls<String>(all);val words=arrayOfNulls<String>(all);val counts=DoubleArray(all)
  var i=0
  for((k,node) in nodes)for((w,c) in node.next){froms[i]=k;words[i]=w;counts[i]=c.n/unit;i++}
  return Copy(bar,book.entries.map{it.key to it.value},phones.entries.map{it.key to it.value},kept.toList(),fixes.map{(a,row)->a to row.toList()},froms,words,counts,i)
 }
 class Copy internal constructor(private val bar:Double,private val book:List<Pair<String,Int>>,private val phones:List<Pair<String,Int>>,private val kept:List<String>,private val fixes:List<Pair<String,List<Pair<String,Int>>>>,
  private val froms:Array<String?>,private val words:Array<String?>,private val counts:DoubleArray,private val n:Int){
  fun encode()=buildString(n*18+64){
   append(BAR).append('\t').append("%.3f".format(java.util.Locale.ROOT,bar)).append('\n')
   for((a,n) in book)append(BOOK).append(a).append('\t').append(if(n==0)"0.5" else n.toString()).append('\n')
   for((a,n) in phones)append(PHONE).append(a).append('\t').append(n).append('\n')
   kept.forEach{append(KEPT).append(it).append("\t1\n")}
   for((a,row) in fixes)for((b,n) in row)append(FIX).append(a).append('=').append(b).append('\t').append(n).append('\n')
   for(i in 0 until n){
    if(froms[i]!!.isNotEmpty())append(froms[i]).append(' ')
    append(words[i]).append('\t');cents(counts[i]);append('\n')
   }
  }
  /** Hai chữ số sau dấu chấm. Ghi tay vì String.format chậm gấp nhiều lần. */
  private fun StringBuilder.cents(x:Double){
   val c=Math.round(x*100)
   append(c/100).append('.');(c%100).let{if(it<10)append('0');append(it)}
  }
 }
 /** Các tra cứu cần trả lời ngay khi bấm phím, tách riêng để không phải chờ khóa. */
 class Quick(private val kept:Set<String>,private val fixes:Map<String,Pair<String,Boolean>>){
  fun kept(word:String)=word.lowercase() in kept
  fun fix(word:String,sure:Boolean)=fixes[word.lowercase()]?.let{(to,often)->to.takeIf{!sure || often}}
 }
 fun quick()=Quick(kept.toHashSet(),fixes.keys.associateWith{fix(it,false)!! to (fix(it,true)!=null)})
 /** Đọc được cả tệp của các bản trước (mỗi dòng là từ hoặc cặp từ kèm số lần). */
 fun restore(data:String){
  nodes.clear();kept.clear();fixes.clear();book.clear();phones.clear();lately.clear();fresh.clear();size=0;unit=1.0;bar=START
  absorb(data)
 }
 /** Cộng thêm dữ liệu từ bản sao lưu vào những gì đang có. */
 fun absorb(data:String){
  for(line in data.lineSequence().take(LIMIT+3000)){
   val n=line.substringAfter('\t',"").toDoubleOrNull()?.takeIf{it>0 && it<1e6}?:continue
   val key=line.substringBefore('\t')
   if(key==BAR){bar=n.coerceIn(FLOOR,.7);continue}
   if(key.startsWith(BOOK)){
    val a=key.drop(1)
    if(Address.valid(a) && (a in book || book.size<PLACES))book.merge(a,n.toInt().coerceIn(0,9999),::maxOf)
    continue
   }
   if(key.startsWith(PHONE)){
    val a=key.drop(1)
    if(Handy.valid(a) && (a in phones || phones.size<PHONES))phones.merge(a,n.toInt().coerceIn(1,9999),::maxOf)
    continue
   }
   if(key.startsWith(KEPT)){keep(key.drop(1));continue}
   if(key.startsWith(FIX)){
    val a=key.drop(1).substringBefore('=');val b=key.substringAfter('=',"")
    if(valid.matches(a) && phrase.matches(b) && a !in kept)fixes.getOrPut(a){LinkedHashMap()}.merge(b,n.toInt().coerceIn(1,99),::maxOf)
    continue
   }
   val words=key.split(' ')
   if(words.size<=ORDER+1 && words.withIndex().all{(i,w)->valid.matches(w) || i==0 && words.size>1 && (w.length==2 && w[0]=='@' || w.matches(Regex("@p[0-9a-f]{16}")))})add(words.dropLast(1).joinToString(" "),words.last(),n*unit)
  }
  if(size>LIMIT)prune()
 }
}
