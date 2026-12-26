package vn.labansung

import java.io.InputStream

/** Xác suất từ theo hai từ đứng trước. Dữ liệu ở next-vi.txt. */
class WordModel(open:(String)->InputStream) {
 private class Row(val total:Int,val words:List<String>,val counts:IntArray){
  val index=HashMap<String,Int>().apply{words.forEachIndexed{i,w->put(w.lowercase(),counts[i])}}
  /** Bảng chỉ giữ các từ hay gặp, phần đếm đã bị cắt dành cho từ khác. */
  private val sum=counts.sum()
  fun mix(w:String,p:Double):Double{
   val rest=maxOf(0,total-sum)+.5*counts.size+5
   return (maxOf(0.0,(index[w]?:0)-.5)+rest*p)/(sum+rest)
  }
 }
 private val variants=HashMap<String,MutableList<String>>()
 private val rows=HashMap<String,String>()
 private val parsed=object:LinkedHashMap<String,Row?>(64,.75f,true){
  override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,Row?>)=size>200
 }
 private val common:Row
 private val prefixes=HashMap<String,MutableMap<Char,MutableList<String>>>()
 private fun parse(line:String):Row{
  val i=line.indexOf('\t')
  val words=ArrayList<String>()
  val counts=ArrayList<Int>()
  for(item in line.substring(i+1).split(' ')){
   val j=item.lastIndexOf(':')
   if(j>0){words.add(item.substring(0,j));counts.add(item.substring(j+1).toInt())}
  }
  return Row(line.substring(0,i).toInt(),words,counts.toIntArray())
 }
 private fun row(key:String):Row?=synchronized(parsed){
  if(key.isBlank())null else parsed.getOrPut(key){rows[key]?.let(::parse)}
 }
 init {
  open("next-vi.txt").bufferedReader().useLines{lines->
   for(line in lines){val i=line.indexOf('\t');if(i>=0)rows[line.substring(0,i)]=line.substring(i+1)}
  }
  common=parse(requireNotNull(rows.remove("")))
  open("am-tiet.txt").bufferedReader().useLines{lines->lines.map{it.trim()}.filter{it.length>1}.groupByTo(variants){Marks.plain(it)}}
  for(word in common.words){
   val flat=Marks.plain(word.lowercase())
   for(i in 1 until flat.length){
    val bucket=prefixes.getOrPut(flat.take(i)){linkedMapOf()}.getOrPut(flat[i]){mutableListOf()}
    if(bucket.size<14)bucket.add(word)
   }
  }
 }
 fun chance(word:String,previous:String,before:String=""):Double{
  val w=word.lowercase()
  val b=previous.lowercase()
  var p=.15*(common.index[w]?:0)/common.total
  if(b.isEmpty())return p
  row(b)?.let{p+=.35*(it.index[w]?:0)/(it.total+5.0)}
  if(before.isNotEmpty())row(before.lowercase()+" "+b)?.let{p+=.5*(it.index[w]?:0)/(it.total+2.0)}
  return p
 }
 /** Hai từ đã từng đi liền nhau trong dữ liệu. */
 fun follows(previous:String,word:String):Boolean{
  val b=previous.lowercase()
  return row(b)?.index?.containsKey(word.lowercase())==true
 }
 private fun candidates(previous:String,before:String):Sequence<String> = sequence{
  if(before.isNotEmpty())row(before.lowercase()+" "+previous.lowercase())?.let{yieldAll(it.words)}
  row(previous.lowercase())?.let{yieldAll(it.words)}
 }
 /** Các âm tiết có số đếm, chữ thường, từ hay gặp đứng trước. */
 fun everyday()=common.words.map{it.lowercase()}.distinct()
 fun count(word:String)=common.index[word]?:0
 /** Xác suất của mọi từ trong [words] sau [before] [previous], giống [Scene.prob] nhưng tính một lượt. */
 fun chances(words:List<String>,counts:DoubleArray,previous:String,before:String):DoubleArray{
  val scene=Scene(previous,before)
  val rest=scene.rest/common.total
  val out=DoubleArray(words.size){maxOf(counts[it],1e-3)*rest}
  scene.near().forEach{w->places[w]?.let{out[it]=maxOf(scene.prob(w),out[it])}}
  return out
 }
 private val places by lazy{HashMap<String,Int>().apply{everyday().forEachIndexed{i,w->put(w,i)}}}
 /** Các cách gõ Telex của [word], cách hay dùng đứng trước. */
 private val spells=java.util.concurrent.ConcurrentHashMap<String,List<String>>()
 fun spell(word:String)=spells.getOrPut(word){com.viettelex.keyboard.TelexSpell.variants(word).orEmpty().sortedByDescending{it.second}.map{it.first}}
 /** Các từ viết không dấu đúng bằng [key]. */
 fun same(key:String):List<String> =variants[key].orEmpty()
 /** Các chữ viết không dấu đúng bằng [key], kể cả từ một chữ cái như ở, ạ, à. */
 fun marked(key:String):List<String> =if(key.length==1)single[key].orEmpty() else same(key)
 private val single by lazy{everyday().filter{it.length==1 && it[0].isLetter()}.groupBy{Marks.plain(it)}}
 /** Xác suất của [word] sau [before] [previous], để chọn dấu cho cả câu. Mọi chữ đều viết thường. */
 fun fit(word:String,previous:String,before:String):Double{
  var p=maxOf((common.index[word]?:0).toDouble(),.2)/common.total
  if(previous.isEmpty())return p
  row(previous)?.let{p=it.mix(word,p)}
  if(before.isNotEmpty())row("$before $previous")?.let{p=it.mix(word,p)}
  return p
 }
 fun rank(key:String,previous:String,before:String=""):List<String>{
  val words=variants[key].orEmpty()
  return if(previous.isEmpty())words else words.sortedByDescending{chance(it,previous,before)}
 }
 /** Chữ thường còn từ đi sau ("các", "của"), gợi ý dừng ở đó thì cụt. */
 private val open=runCatching{open("open-vi.txt").bufferedReader().readText().split(Regex("\\s+")).toHashSet()}.getOrDefault(hashSetOf())
 fun ends(word:String)=word.lowercase() !in open
 fun starting(prefix:String):Sequence<String> = if(prefix.isEmpty())common.words.asSequence().take(60) else prefixes[prefix]?.values?.asSequence()?.flatten().orEmpty()
 /** Xác suất đã chuẩn hóa: bảng hai từ trước lùi dần về một từ rồi về từ đơn. */
 private val lows=java.util.concurrent.ConcurrentHashMap<String,String>()
 private val flats=java.util.concurrent.ConcurrentHashMap<String,String>()
 fun lower(w:String)=lows.getOrPut(w){w.lowercase()}
 fun flat(w:String)=flats.getOrPut(w){Marks.plain(w.lowercase())}
 inner class Scene(private val previous:String,private val before:String){
  private val one=row(previous)
  private val two=if(before.isEmpty())null else row("$before $previous")
  fun prob(w:String):Double{
   var p=(common.index[w]?:0).toDouble()/common.total
   if(previous.isEmpty())return p
   p=((one?.index?.get(w)?:0)+K1*p)/((one?.total?:0)+K1)
   if(two!=null)p=((two.index[w]?:0)+K2*p)/(two.total+K2)
   return p
  }
  fun following()=candidates(previous,before)
  /** Phần xác suất còn lại cho từ không có trong bảng của ngữ cảnh. */
  val rest get()=if(previous.isEmpty())1.0 else K1/((one?.total?:0)+K1)*(if(two==null)1.0 else K2/(two.total+K2))
  fun near()=if(previous.isEmpty())emptySet() else one?.index?.keys.orEmpty()+two?.index?.keys.orEmpty()
 }
 fun scene(previous:String,before:String)=Scene(previous,before)
 private companion object{const val K1=60.0;const val K2=20.0}
}
