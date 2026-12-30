package vn.labansung

import java.io.InputStream

/**
 * Bảng từ đã nén, đọc từ next-vi.bin do too/nen-bang.cjs tạo từ too/du-lieu/next-vi.txt.
 * Mỗi từ là một số thứ tự, từ hay gặp mang số nhỏ. Hàng của một ngữ cảnh gồm tổng, số mục,
 * rồi từng cặp (số thứ tự, mức giảm so với số đếm trước), tất cả là varint.
 * Cả bảng nằm yên trong một mảng byte, chỉ hàng nào cần mới giải nén.
 */
class WordTable(input:InputStream){
 class Row(private val table:WordTable,val total:Int,private val ids:IntArray,val counts:IntArray){
  /** Khóa thường kèm vị trí, đã xếp, để tìm nhanh trong hàng dài. */
  private val sorted=if(ids.size<=SHORT)null else LongArray(ids.size){table.low(ids[it]).toLong() shl 32 or it.toLong()}.apply{sort()}
  val size get()=ids.size
  val sum=counts.sum()
  /** Số đếm của từ thường mang số [id], 0 nếu không có trong hàng. */
  fun count(id:Int):Int{
   if(id<0)return 0
   if(sorted==null){for(i in ids.indices)if(table.low(ids[i])==id)return counts[i];return 0}
   var a=0;var b=sorted.size-1
   while(a<=b){val m=(a+b) ushr 1;val k=(sorted[m] ushr 32).toInt();if(k<id)a=m+1 else if(k>id)b=m-1 else return counts[sorted[m].toInt()]}
   return 0
  }
  /** Từ đúng kiểu chữ hoa thường khi gợi ý. */
  val words:Sequence<String> get()=ids.asSequence().map{table.words[it]}
  /** Từ viết thường, để tra. */
  val keys:Sequence<String> get()=ids.asSequence().map{table.words[table.low(it)]}
 }
 private val data=input.use{it.readBytes()}
 private var at=0
 private fun next():Int{
  var v=0;var s=0
  while(true){val b=data[at++].toInt();v=v or (b and 127 shl s);if(b>=0)return v;s+=7}
 }
 /** [plain] từ viết thường đứng trước, sau đó là các dạng có chữ hoa. */
 private val plain:Int
 private val words:Array<String>
 private val lows:IntArray
 private val ids:HashMap<String,Int>
 val root:Row
 /** Hàng theo một từ: chỗ bắt đầu, -1 nếu không có. */
 private val one:IntArray
 /** Hàng theo hai từ: [from] trỏ vào [second] và [two], từ thứ hai tăng dần. */
 private val from:IntArray
 private val second:CharArray
 private val two:IntArray
 private val body:Int
 init{
  require(data.size>4 && String(data,0,4,Charsets.US_ASCII)=="ZBT1"){"next-vi.bin"}
  at=4
  plain=next()
  words=Array(plain+next()){val n=next();String(data,at,n,Charsets.UTF_8).also{at+=n}}
  lows=IntArray(words.size-plain){next()}
  ids=HashMap<String,Int>(plain*2).apply{for(i in 0 until plain)put(words[i],i)}
  one=IntArray(plain);from=IntArray(plain+1);second=CharArray(next());two=IntArray(second.size)
  var start=0;var n=0
  val head=next();val rootAt=start;start+=head
  for(i in 0 until plain){val size=next();one[i]=if(size==0)-1 else start;start+=size}
  for(i in 0 until plain){
   from[i]=n;var id=-1
   repeat(next()){id+=next()+1;second[n]=id.toChar();two[n]=start;start+=next();n++}
  }
  from[plain]=n;body=at
  require(body+start==data.size){"next-vi.bin"}
  root=read(rootAt)
  require(root.size==plain){"next-vi.bin"}
 }
 private fun low(id:Int)=if(id<plain)id else lows[id-plain]
 @Synchronized private fun read(offset:Int):Row{
  at=body+offset
  val total=next();val n=next();val w=IntArray(n);val c=IntArray(n);var last=0
  for(i in 0 until n){w[i]=next();val d=next();last=if(i==0)d else last-d;c[i]=last}
  return Row(this,total,w,c)
 }
 /** Số thứ tự của từ viết thường, -1 nếu bảng không có. */
 fun id(word:String)=ids[word]?:-1
 /** Số lần gặp của từ mang số [id]. Hàng gốc xếp đúng theo số thứ tự nên lấy thẳng. */
 fun uses(id:Int)=if(id<0)0 else root.counts[id]
 fun row(previous:Int):Row?=if(previous<0||one[previous]<0)null else read(one[previous])
 fun row(before:Int,previous:Int):Row?{
  if(before<0||previous<0)return null
  var a=from[before];var b=from[before+1]-1
  while(a<=b){val m=(a+b) ushr 1;val k=second[m].code;if(k<previous)a=m+1 else if(k>previous)b=m-1 else return read(two[m])}
  return null
 }
 private companion object{const val SHORT=16}
}
