package vn.labansung

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Tính biểu thức gõ ngay trước dấu bằng, ví dụ "250k x 3 =" ra "750k". Số viết kiểu Việt Nam: chấm ngăn nghìn, phẩy thập phân.
 * Chỗ nào hiểu được hai cách thì trả null, không đoán.
 */
object Calc{
 const val MOST=60
 /** [tier] là số lần đơn vị nghìn, triệu góp vào: 250k có tier 1, 250k chia 50k còn 0. */
 private class Value(val n:BigDecimal,val tier:Int)
 private class Stop:Exception(){override fun fillInStackTrace():Throwable=this}
 private val number=Regex("""\d[\d.,]*""")
 private val unit=Regex("""k(?!\p{L})|\s?tr(?!\p{L})|\s?triệu(?!\p{L})""",RegexOption.IGNORE_CASE)
 private val percent=Regex("""\s?%\s*(?:của(?!\p{L})|[x×*](?!\p{L}))""",RegexOption.IGNORE_CASE)
 private val grouped=Regex("""[1-9]\d{0,2}(?:\.\d{3})+(?:,\d+)?""")
 private val simple=Regex("""(?:0|[1-9]\d*)(?:[.,]\d+)?""")
 private val english=Regex("""[1-9]\d{0,2},\d{3}""")
 private fun amount(s:String):BigDecimal?=when{
  s.count{it.isDigit()}>15->null
  grouped.matches(s)->BigDecimal(s.replace(".","").replace(',','.'))
  // "1,500" là một phẩy năm hay một nghìn rưỡi thì không biết chắc.
  english.matches(s)->null
  simple.matches(s)->BigDecimal(s.replace(',','.'))
  else->null
 }
 private class Reader(val s:String){
  var i=0
  var steps=0
  /** Đơn vị lớn nhất đã gặp, viết đúng như người dùng gõ. */
  var name="";var size=BigDecimal.ONE
  fun space(){while(i<s.length && s[i].isWhitespace())i++}
  fun sum():Value{
   var a=product()
   while(true){
    space()
    val c=s.getOrNull(i)?:return a
    if(c!='+' && c!='-')return a
    i++;steps++
    val b=product()
    // "250k + 50" có thể là 300k hoặc 250.050.
    if(a.tier!=b.tier && a.n.signum()!=0 && b.n.signum()!=0)throw Stop()
    a=Value(if(c=='+')a.n+b.n else a.n-b.n,maxOf(a.tier,b.tier))
   }
  }
  fun product():Value{
   var a=factor()
   while(true){
    space()
    val c=s.getOrNull(i)?:return a
    val times=c in "*×" || c in "xX" && s.getOrNull(i+1)?.isLetter()!=true
    if(!times && c !in "/÷:")return a
    i++;steps++
    val b=factor()
    if(times)a=Value(a.n*b.n,a.tier+b.tier)
    else{
     if(b.n.signum()==0)throw Stop()
     a=Value(a.n.divide(b.n,MathContext(30)),a.tier-b.tier)
    }
   }
  }
  fun factor():Value{
   space()
   val c=s.getOrNull(i)?:throw Stop()
   if(c=='-' && s.getOrNull(i+1)?.let{it.isDigit() || it=='('}==true){i++;return factor().let{Value(it.n.negate(),it.tier)}}
   if(c=='('){
    i++
    val v=sum();space()
    if(s.getOrNull(i)!=')')throw Stop()
    i++;return v
   }
   val m=number.matchAt(s,i)?:throw Stop()
   val n=amount(m.value)?:throw Stop()
   i=m.range.last+1
   percent.matchAt(s,i)?.let{
    i=it.range.last+1;steps++
    val of=factor()
    return Value(n.movePointLeft(2)*of.n,of.tier)
   }
   val u=unit.matchAt(s,i)?:return Value(n,0)
   i=u.range.last+1
   val scale=BigDecimal(if(u.value.trim().equals("k",true))1_000 else 1_000_000)
   if(scale>size){size=scale;name=u.value}
   return Value(n*scale,1)
  }
 }
 private fun eval(s:String):String?=try{
  val r=Reader(s)
  val v=r.sum();r.space()
  if(r.i<s.length || r.steps==0 || v.tier !in 0..1)null
  else if(v.tier==0)show(v.n) else show(v.n.divide(r.size,MathContext(30)))?.plus(r.name)
 }catch(_:Stop){null}catch(_:ArithmeticException){null}
 private fun show(v:BigDecimal):String?{
  val n=v.setScale(4,RoundingMode.HALF_UP)
  if(n.signum()==0 && v.signum()!=0 || n.precision()-n.scale()>18)return null
  if(n.signum()==0)return "0"
  val s=n.abs().stripTrailingZeros().toPlainString()
  val whole=s.substringBefore('.').reversed().chunked(3).joinToString(".").reversed()
  return (if(n.signum()<0)"-" else "")+whole+(if('.' in s)","+s.substringAfter('.') else "")
 }
 /** Kết quả của biểu thức dài nhất nằm ngay trước dấu bằng ở cuối [text], hoặc null. [cut] là [text] đã bị cắt mất phần đầu. */
 fun find(text:String,cut:Boolean=false):String?=if(text.endsWith('='))seek(text,cut)?.second else null
 /** Phép tính vừa gõ xong mà chưa có dấu bằng, kèm kết quả. Ngày tháng, số điện thoại, khoảng số thì không tính. */
 fun early(text:String,cut:Boolean=false):Pair<String,String>?{
  if(text.lastOrNull()?.let{it.isDigit() || it==')'}!=true)return null
  val got=seek(text+"=",cut)?:return null
  val work=got.first
  if(!clear.containsMatchIn(work))return null
  return when{
   // Có nhân, cộng hoặc phần trăm thì chắc là phép tính, trừ khi dính giờ phút.
   strong.containsMatchIn(work)->got.takeIf{':' !in work}
   // "8 - 10", "tầng 2 - 3" là khoảng số. Chỉ tính khi số trước lớn hơn và không có ngày giờ.
   work.dropWhile{it=='-'}.contains('-')->got.takeIf{work.none{c->c in "/:"} && !it.second.startsWith("-")}
   // Chia hết mới hiện sớm, "10 / 12" có thể là ngày tháng.
   else->got.takeIf{':' !in work && ',' !in it.second}
  }
 }
 private val strong=Regex("""[*×÷+%]|[\d)k]\s?x\s?[\d(]""",RegexOption.IGNORE_CASE)
 private val clear=Regex("""[\d)k%]\s?[*×÷+]\s?[\d(]|[\d)k]\s?[xX]\s?[\d(]|[\d)k]\s[-/:]\s[\d(]|%\s?(?:của|x)""",RegexOption.IGNORE_CASE)
 private fun seek(text:String,cut:Boolean):Pair<String,String>?{
  val s=text.dropLast(1).trimEnd()
  for(i in maxOf(0,s.length-MOST) until s.length){
   val c=s[i]
   if(!c.isDigit() && c!='(' && c!='-')continue
   if(i==0 && cut || i>0 && !s[i-1].isWhitespace())continue
   // Trước đó còn phép tính dở thì đây chỉ là khúc đuôi. Gạch đầu dòng thì được.
   val lead=s.substring(0,i).substringAfterLast('\n').trimEnd()
   if(lead.isNotEmpty() && lead!="-" && (lead.last() in "+-*×/÷=(.," || lead.last() in "xX" && lead.getOrNull(lead.length-2)?.isLetter()!=true))continue
   if(lead.lastOrNull()?.isDigit()==true || unitAtEnd.containsMatchIn(lead))continue
   val work=s.substring(i)
   eval(work)?.let{return work to it}
  }
  return null
 }
 private val unitAtEnd=Regex("""\d\s?(?:k|tr|triệu|%)$""",RegexOption.IGNORE_CASE)
}
