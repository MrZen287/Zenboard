package vn.labansung

import com.viettelex.keyboard.KeyTrie
import com.viettelex.keyboard.TelexKeyPrior
import com.viettelex.keyboard.TelexSpell
import kotlin.math.ln

/**
 * Chỗ ngón tay đã chạm của từng phím trong từ đang gõ. Chỉ nằm trong bộ nhớ và mất khi xong từ.
 * Mỗi lần chạm là 26 số: chỗ chạm hợp với từng chữ a đến z tới đâu (log, chạm giữa phím là 0).
 */
class Touches private constructor(private val keys:String,val fits:List<FloatArray>){
 /**
  * Phần đang gõ vừa đổi thành [raw], [tap] là lần chạm vừa rồi (nếu có). Xóa bớt thì bỏ các lần chạm cuối.
  * Đổi kiểu khác (gõ tiếp chữ cũ, chọn gợi ý) thì không còn biết chỗ chạm, nên thôi cho tới hết từ.
  */
 fun follow(raw:String,tap:FloatArray?):Touches{
  val r=raw.lowercase()
  return when{
   r==keys->this
   keys.startsWith(r)->Touches(r,fits.take(r.length))
   tap!=null && fits.size==keys.length && r.length==keys.length+1 && r.startsWith(keys)->Touches(r,fits+tap)
   else->Touches(r,emptyList())
  }
 }
 /** Đủ chỗ chạm cho mọi phím của [raw]. */
 fun covers(raw:String)=fits.isNotEmpty() && fits.size==keys.length && raw.equals(keys,true)
 // Cùng những lần chạm thì là một, để [Ask] so sánh được.
 override fun equals(other:Any?)=other is Touches && keys==other.keys && fits.size==other.fits.size && fits.indices.all{fits[it]===other.fits[it]}
 override fun hashCode()=keys.hashCode()
 companion object{
  val NONE=Touches("",emptyList())
  /**
   * Chỗ chạm cách tâm phím một lượng này (dp) là lệch bình thường, khoảng 1,9 mm, nhưng không quá [SHARE] bề rộng phím.
   * Chọn bằng cách gõ lại văn bản không có trong dữ liệu với tay lệch 1,3 và 1,75 mm (10 cũng 0,253 trước đây để lại nhiều lỗi hơn).
   */
  const val SPREAD=12f
  const val SHARE=.33f
  /** [dx], [dy] là khoảng cách tới tâm phím, cùng đơn vị với [spread]. */
  fun fit(dx:Float,dy:Float,spread:Float)=-.5f*(dx*dx+dy*dy)/(spread*spread)
 }
}

/** Mọi cách gõ Telex của mọi âm tiết, để tìm từ hợp nhất với các lần chạm. Bất biến sau khi dựng nên luồng nào đọc cũng được. */
class Speller(private val model:WordModel){
 private class Forms(val size:Int,val words:IntArray,val keys:ByteArray,val shares:FloatArray)
 private val words=model.everyday()
 private val counts=DoubleArray(words.size){model.count(words[it]).toDouble()}
 private val forms:Array<Forms?>
 /** Đoán phím chữ cho VNI: chữ không dấu theo độ thông dụng. */
 val plain:TelexKeyPrior
 val telex:TelexKeyPrior
 fun prior(raw:String)=telex.forRaw(raw)?:plain.forRaw(raw)
 init{
  val lists=Array(LONG+2){ArrayList<Triple<Int,String,Float>>()}
  val b=KeyTrie.Builder()
  val strokes=KeyTrie.Builder()
  words.forEachIndexed{i,w->
   for((k,s) in TelexSpell.variants(w).orEmpty())if(k.length<lists.size){
    lists[k.length].add(Triple(i,k,ln(s)))
    strokes.add(k,counts[i].toFloat()*s)
   }
   b.add(Marks.plain(w),counts[i].toFloat())
  }
  forms=Array(lists.size){n->lists[n].takeIf{it.isNotEmpty()}?.let{l->
   Forms(l.size,IntArray(l.size){l[it].first},ByteArray(l.size*n){(l[it/n].second[it%n]-'a').toByte()},FloatArray(l.size){l[it].third})}}
  plain=TelexKeyPrior(b.build())
  telex=TelexKeyPrior(strokes.build())
 }
 /**
  * Từ hợp với các lần chạm và hai từ đứng trước hơn hẳn chữ đang hiện, hoặc null để giữ nguyên.
  * [known]: chữ đang hiện là từ có thật nên phải chắc hơn nhiều mới đổi. [foreign]: giống từ tiếng Anh.
  */
 fun read(touches:Touches,raw:String,shown:String,previous:String,before:String,known:Boolean,foreign:Boolean):String?{
  val g=touches.fits;val n=g.size
  if(n !in 2..LONG || !touches.covers(raw) || raw.any{it.lowercaseChar() !in 'a'..'z'})return null
  val typed=IntArray(n){raw[it].lowercaseChar()-'a'}
  val chance=model.chances(words,counts,previous.lowercase(),before.lowercase())
  val now=if(known)words.indexOf(Marks.classic(shown.lowercase())) else -1
  var best=-1;var top=-1e9;var own=-1e9
  fun offer(word:Int,share:Float,fit:Double){
   val x=ln(chance[word])+share+fit
   if(word==now){if(x>own)own=x}
   else if(x>top){top=x;best=word}
  }
  val left=DoubleArray(n+1)
  forms[n]?.let{f->for(i in 0 until f.size){
   val at=i*n;var sum=0.0
   for(j in 0 until n)sum+=g[j][f.keys[at+j].toInt()]
   offer(f.words[i],f.shares[i],sum)
   // Hai phím liền nhau bấm ngược thứ tự.
   for(j in 0 until n-1){
    val a=f.keys[at+j].toInt();val b=f.keys[at+j+1].toInt()
    if(a!=b && typed[j]==b && typed[j+1]==a)offer(f.words[i],f.shares[i],sum-g[j][a]-g[j+1][b]+g[j][b]+g[j+1][a]+SLIP)
   }
  }}
  // Thừa một lần chạm.
  forms[n-1]?.let{f->for(i in 0 until f.size){
   val at=i*(n-1)
   for(j in 0 until n-1)left[j+1]=left[j]+g[j][f.keys[at+j].toInt()]
   var right=0.0;var most=left[n-1]
   for(j in n-2 downTo 0){right+=g[j+1][f.keys[at+j].toInt()];most=maxOf(most,left[j]+right)}
   offer(f.words[i],f.shares[i],most+SLIP)
  }}
  // Thiếu một phím.
  if(n>=3)forms[n+1]?.let{f->for(i in 0 until f.size){
   val at=i*(n+1)
   for(j in 0 until n)left[j+1]=left[j]+g[j][f.keys[at+j].toInt()]
   var right=0.0;var most=left[n]
   for(j in n-1 downTo 0){right+=g[j][f.keys[at+j+1].toInt()];most=maxOf(most,left[j]+right)}
   offer(f.words[i],f.shares[i],most+SLIP)
  }}
  if(best<0)return null
  // Chữ có thật mà mọi lần chạm đều gần giữa phím thì người gõ đã nhắm đúng, giữ nguyên.
  if(known && typed.indices.all{g[it][typed[it]]>CENTER})return null
  var literal=0.0
  for(j in 0 until n)literal+=g[j][typed[j]]
  // Chữ lạ dài thì hiếm khi là chữ lóng hay viết tắt nên dễ đổi hơn. Chữ lạ hai ba phím ("dm", "bs", "on") thì giữ chặt hơn.
  val stay=if(known)maxOf(own,literal+RARE)+SURE else literal+ODD-LONGER*maxOf(0,n-4)+(if(n<=3)SHORT else 0.0)+(if(foreign)FOREIGN else 0.0)
  return if(top>stay)words[best] else null
 }
 private companion object{
  const val LONG=11
  // Chọn bằng cách đo số từ sai còn lại và số từ đúng bị sửa hỏng trên bình luận thật, tay lệch 1,0 đến 1,9 mm.
  /** Trừ điểm cho đảo, thừa, thiếu phím. */
  const val SLIP=-8.5
  /** Phần cộng cho từ có thật đang hiện, và điểm của chữ không có trong từ điển. */
  const val SURE=7.0;const val ODD=-14.0;const val FOREIGN=7.0
  /** Phần trừ thêm cho mỗi phím quá bốn của chữ lạ, và phần cộng cho chữ lạ ngắn. */
  const val LONGER=4.0;const val SHORT=4.0
  /** Lần chạm hợp với phím đã gõ hơn mức này là gần giữa phím (khoảng một phần tư bề rộng). */
  const val CENTER=-.5
  val RARE=ln(1e-7)
 }
}
