package vn.labansung

/** Các từ vừa học trong ô đang gõ, để rút lại khi người dùng xóa hoặc đổi chúng. */
class Trail {
 class Step(val before:List<String>,val word:String)
 private val steps=ArrayDeque<Step>()
 /** Có phím xóa nào chạm tới chữ đã chốt kể từ lần học trước không. */
 var erased=false
 fun clear(){steps.clear();erased=false}
 fun last()=steps.lastOrNull()
 fun pop()=steps.removeLastOrNull()
 fun add(before:List<String>,word:String){steps.addLast(Step(before,word));if(steps.size>8)steps.removeFirst()}
 /**
  * Trước khi học từ mới đứng sau các chữ [kept] còn lại trong ô: trả về những từ đã bị xóa, từ cuối trước.
  */
 fun removed(kept:List<String>):List<Step>{
  if(!erased)return emptyList()
  erased=false
  val out=ArrayList<Step>()
  while(steps.isNotEmpty() && out.size<4 && !steps.last().word.equals(kept.lastOrNull(),true))out.add(steps.removeLast())
  return out
 }
 companion object{
  /** Hai chữ đủ giống nhau để coi là sửa lỗi, không phải đổi ý. */
  fun alike(a:String,b:String):Boolean{
   val x=Marks.plain(a.lowercase());val y=Marks.plain(b.lowercase())
   if(x==y)return true
   // So sánh cả chuỗi Telex thô khi người dùng xóa rồi gõ lại đúng dấu.
   if(x.length>=3 && x.all{it in 'a'..'z'} && b!=y){
    val keys=Viet.keys(b.lowercase(),Options(english=false))
    if(keys!=null && kotlin.math.abs(x.length-keys.length)<=1 && distance(x,keys)<=1)return true
   }
   if(x.length<3 || kotlin.math.abs(x.length-y.length)>2)return false
   return distance(x,y)<=if(minOf(x.length,y.length)<=4)1 else 2
  }
  /** Số lần thêm, bớt, thay hoặc đảo hai chữ liền nhau. */
  private fun distance(a:String,b:String):Int{
   val d=Array(a.length+1){IntArray(b.length+1)}
   for(i in 0..a.length)d[i][0]=i
   for(j in 0..b.length)d[0][j]=j
   for(i in 1..a.length)for(j in 1..b.length){
    d[i][j]=minOf(d[i-1][j]+1,d[i][j-1]+1,d[i-1][j-1]+if(a[i-1]==b[j-1])0 else 1)
    if(i>1 && j>1 && a[i-1]==b[j-2] && a[i-2]==b[j-1])d[i][j]=minOf(d[i][j],d[i-2][j-2]+1)
   }
   return d[a.length][b.length]
  }
 }
}
