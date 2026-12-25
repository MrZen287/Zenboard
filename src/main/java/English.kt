package vn.labansung

/** Gợi ý từ tiếng Anh. [list] xếp theo độ thông dụng, từ hay dùng đứng trước. */
class English(list:List<String>){
 private val rank=HashMap<String,Int>(list.size*2)
 private val starts=HashMap<String,MutableMap<Char,String>>()
 init{
  for(w in list){
   if(w.length<3 || !w.all{it in 'a'..'z'} || w in rank)continue
   rank[w]=rank.size
   // Danh sách đã xếp sẵn nên từ gặp đầu tiên cho mỗi chữ cái kế tiếp là từ hay dùng nhất.
   for(i in 1 until minOf(w.length,9))starts.getOrPut(w.take(i)){linkedMapOf()}.putIfAbsent(w[i],w)
  }
 }
 /** Chữ cái kế tiếp và từ hay dùng nhất đi qua chữ cái đó. */
 fun predictions(raw:String,limit:Int=3):Map<Char,String>{
  val r=raw.lowercase()
  return starts[r]?.entries?.sortedBy{rank[it.value]}?.take(limit)?.associate{it.key to Viet.format(raw,it.value)}.orEmpty()
 }
 /** Từ cách một lỗi gõ: thiếu, thừa, sai hoặc đảo một chữ. Chỉ để gợi ý, không tự thay. */
 fun fix(raw:String):String?{
  val r=raw.lowercase()
  if(r.length !in 4..14 || r in rank || !r.all{it in 'a'..'z'})return null
  var best:String?=null
  var top=Int.MAX_VALUE
  // Đảo và thừa chữ là lỗi hay gặp nên được ưu tiên.
  fun offer(w:String,cost:Int){val k=(rank[w]?:return)*cost+cost;if(k<top){top=k;best=w}}
  for(i in r.indices){
   offer(r.removeRange(i,i+1),2)
   if(i>0)offer(r.take(i-1)+r[i]+r[i-1]+r.drop(i+1),1)
   for(c in 'a'..'z')offer(r.replaceRange(i,i+1,c.toString()),4)
  }
  for(i in 1..r.length)for(c in 'a'..'z')offer(r.take(i)+c+r.drop(i),3)
  return best?.let{Viet.format(raw,it)}
 }
}
