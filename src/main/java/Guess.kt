package vn.labansung

/**
 * Đoán từ tiếp theo. Bắt đầu từ dữ liệu chung, rồi chỉnh dần theo thói quen: ngữ cảnh càng dài và
 * càng gặp nhiều thì lời của người dùng càng lấn át dữ liệu chung.
 */
class Guess(private val model:WordModel,private val habits:Habits?=null,private val kind:String="",private val trust:(String)->Boolean={true}) {
 private companion object{
  // Các số dưới đây chọn bằng cách đo số phím bớt được trên văn bản không nằm trong dữ liệu.
  /** Phần tối đa dành cho từ đơn người dùng hay gõ, đạt dần sau vài trăm từ. */
  const val SHARE=.35;const val WARM=300.0
  /** Số lần gặp cần có để ngữ cảnh 1, 2, 3 từ của người dùng cân bằng với mức dưới nó, và phần nhường cho từ chưa gặp. */
  val M=doubleArrayOf(0.0,6.0,2.5,1.2);val D=doubleArrayOf(0.0,.5,.5,.4)
  /** Phần cho những từ vừa gõ, và cho giọng riêng của từng loại ứng dụng. */
  const val FRESH=.12;const val OWN0=.35;const val OWN1=8.0
 }
 /** Mọi thứ cần để chấm điểm các từ đứng sau một ngữ cảnh. */
 private inner class Scene(words:List<String>){
  val clean=words.map{it.lowercase()}
  val base=model.scene(clean.getOrElse(clean.size-1){""},clean.getOrElse(clean.size-2){""})
  val mine=habits?.context(clean).orEmpty()
  val nodes=habits?.let{h->(0..mine.size).map{h.node(mine.takeLast(it).joinToString(" "))}}.orEmpty()
  private val own0=if(kind.isEmpty())null else habits?.node(habits.own(kind,emptyList()))
  private val own1=if(kind.isEmpty() || mine.isEmpty())null else habits?.node(habits.own(kind,mine.takeLast(1)))
  fun prob(word:String):Double{
   val w=model.lower(word)
   var p=base.prob(w)
   val h=habits?:return p
   for(k in nodes.indices){
    val node=nodes[k]?:break
    val sum=h.total(node)
    val n=h.strength(node.next[w])
    if(k==0){val s=SHARE*sum/(sum+WARM);p=(1-s)*p+s*n/sum
     own0?.let{o->val t=h.total(o);val r=OWN0*t/(t+WARM);p=(1-r)*p+r*h.strength(o.next[w])/t}
     p=(1-FRESH)*p+FRESH*h.recent(w)}
    else{
     val cut=minOf(n,D[k])
     p=(n-cut+(M[k]+D[k]*minOf(node.next.size.toDouble(),sum))*p)/(sum+M[k])
     if(k==1)own1?.let{o->p=(h.strength(o.next[w])+OWN1*p)/(h.total(o)+OWN1)}
    }
   }
   return p
  }
  /** Từ có thể đứng tiếp, bắt đầu bằng các chữ [prefix] đã gõ. */
  fun candidates(prefix:String,whole:Boolean=false):Collection<String>{
   val out=LinkedHashMap<String,String>()
   if(whole)model.same(prefix).forEach{out.putIfAbsent(model.lower(it),it)}
   if(clean.isNotEmpty())base.following().forEach{out.putIfAbsent(model.lower(it),it)}
   if(prefix.isNotEmpty() || clean.isEmpty())model.starting(prefix).forEach{out.putIfAbsent(model.lower(it),it)}
   val h=habits
   if(h!=null)for(k in nodes.indices.reversed()){
    if(k==0 && prefix.isEmpty())break
    for((w,c) in nodes[k]?.next.orEmpty())
     if(c.flat.startsWith(prefix) && w !in out && (trust(w) || h.count(w)>=1.5))out[w]=w
   }
   return out.values
  }
 }
 /**
  * Các từ đáng gợi ý nhất, mỗi phím tiếp theo một từ. Có [keys] (các phím Telex đã gõ) thì từ nằm trên phím phải bấm
  * tiếp để gõ ra nó, kể cả phím dấu: gõ "to" thì "tôi" ở phím o, "tới" ở phím w. Không có thì xếp theo chữ cái không dấu.
  */
 @JvmOverloads fun next(words:List<String>,typed:String,limit:Int=if(typed.isEmpty())6 else 4,keys:String=""):Map<Char,String>{
  val prefix=Marks.plain(typed.lowercase())
  if(prefix.any{it !in 'a'..'z'})return emptyMap()
  val scene=Scene(words)
  val best=HashMap<Char,Pair<String,Double>>()
  for(w in scene.candidates(prefix,keys.isNotEmpty())){
   if(w.length>12)continue
   val flat=model.flat(w)
   if(!flat.startsWith(prefix) || !Marks.fits(typed,w))continue
   val way=if(keys.isEmpty())null else model.spell(model.lower(w)).firstOrNull{it.length>keys.length && it.startsWith(keys)}
   val k=if(way!=null)way[keys.length] else flat.getOrNull(prefix.length)?:continue
   if(k !in 'a'..'z' || typed.isEmpty() && w.equals(words.lastOrNull(),true))continue
   val p=scene.prob(w)
   if(p>(best[k]?.second?:0.0))best[k]=w to p
  }
  return best.entries.sortedByDescending{it.value.second}.take(limit).associate{it.key to it.value.first}
 }
 /** Như [next] nhưng trả danh sách xếp hạng không gắn với phím kế tiếp; dùng cho gợi ý từ và đo độ chính xác. */
 @JvmOverloads fun rank(words:List<String>,typed:String="",limit:Int=3,keys:String=""):List<String>{
  val prefix=Marks.plain(typed.lowercase())
  if(prefix.any{it !in 'a'..'z'})return emptyList()
  val scene=Scene(words)
  val scored=HashMap<String,Double>()
  for(w in scene.candidates(prefix,keys.isNotEmpty())){
   if(w.length>12)continue
   val flat=model.flat(w)
   if(!flat.startsWith(prefix) || !Marks.fits(typed,w))continue
   val way=if(keys.isEmpty())null else model.spell(model.lower(w)).firstOrNull{it.length>keys.length && it.startsWith(keys)}
   if(typed.isNotEmpty() && way==null && flat.length<=prefix.length)continue
   scored[w]=scene.prob(w)
  }
  return scored.entries.sortedByDescending{it.value}.take(limit).map{it.key}
 }
 private fun top(words:List<String>,n:Int):List<Pair<String,Double>>{
  val scene=Scene(words)
  // Chỉ cần 1 hoặc 3 từ. Giữ thứ tự gốc khi bằng điểm.
  val best=ArrayList<Pair<String,Double>>(n)
  for(w in scene.candidates("")){
   val score=scene.prob(w)
   var at=best.size
   while(at>0 && score>best[at-1].second)at--
   if(at<n){
    if(best.size==n)best.removeAt(n-1)
    best.add(at,w to score)
   }
  }
  return best
 }
 /** Tối đa bốn chữ gần như chắc đứng sau [words], hoặc null khi còn phân vân. Không dừng ở chữ còn lửng như "các", "của". */
 fun more(words:List<String>,bar:Double=habits?.bar?:Habits.START):List<String>?{
  if(words.isEmpty())return null
  val last=words.last().lowercase()
  val first=top(words,3).filter{it.second>=bar && it.first.all(Char::isLetter)}
  var best:List<String>?=null;var gain=0.0
  for((a,p) in first){
   if(a.equals(last,true))continue
   if(model.ends(a) && p>=bar && p*(a.length+1)>gain){gain=p*(a.length+1);best=listOf(a)}
   val (b,q)=top(words+a,1).firstOrNull()?:continue
   if(p*q>=bar && model.ends(b) && b.all(Char::isLetter) && !b.equals(a,true) && !b.equals(last,true) && p*q*(a.length+b.length+2)>gain){
    gain=p*q*(a.length+b.length+2);best=listOf(a,b)
   }
  }
  // Chỉ nối thêm khi cả chuỗi vẫn đủ chắc chắn, không lặp vòng.
  val seed=best
  if(seed!=null && seed.size==2){
   val chain=seed.toMutableList()
   var confidence=gain/(seed.sumOf{it.length}+2)
   while(chain.size<4){
    val pair=top(words+chain,1).firstOrNull()?:break
    val w=pair.first
    confidence*=pair.second
    if(confidence<bar || pair.second<.75 || w in chain || w==last || !w.all(Char::isLetter))break
    chain.add(w)
    if(model.ends(w))best=chain.toList()
   }
  }
  return best
 }
}
