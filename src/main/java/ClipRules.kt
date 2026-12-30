package vn.labansung

object ClipRules {
 val limits=listOf(200,50,100,500)
 val hours=listOf(24,1,168,0)
 private val number=Regex("""(?<![0-9])[0-9]{4,8}(?![0-9])""")
 private val label=Regex("""(?i)\b(otp|verification code|security code|passcode|one.time|mã (?:xác (?:minh|thực|nhận)|bảo mật|đăng nhập|giao dịch))\b""")
 private val privateLink=Regex("""(?i)(?:https?://[^\s/]*@|[?&#;](?:token|access_token|refresh_token|id_token|auth|code|signature|sig|key|session|password|secret|api_key|x-amz-signature)=|/(?:reset-password|magic-link|auth/reset)/)""")
 private val secret=Regex("""(?i)\b(password|passwd|mật khẩu|pin|cvv|cvc|recovery code|private key|bearer|api[_ -]?key|access[_ -]?token)\b|(?:\d[ -]?){13,19}""")
 private val spaced=Regex("""(?<![0-9])[0-9]{3}[\p{Zs}\t-]+[0-9]{3}(?![0-9])""")
 fun otp(s:String):String? {
  val t=s.trim()
  if(number.matches(t))return t
  if(spaced.matches(t))return t.filter(Char::isDigit)
  if(secret.containsMatchIn(t) || !label.containsMatchIn(t))return null
  return number.findAll(spaced.replace(t){it.value.filter(Char::isDigit)}).singleOrNull()?.value
 }
 fun sensitive(s:String):Boolean {
  val t=s.trim()
  return privateLink.containsMatchIn(t) || spaced.containsMatchIn(t) || number.containsMatchIn(t) || label.containsMatchIn(t) || secret.containsMatchIn(t) ||
   (t.length>=8 && t.none{it.isWhitespace()} && t.any{it.isLetter()} && t.any{it.isDigit()} && !t.startsWith("https://"))
 }
 private val site=Regex("""(?i)^(?:https?://|www\.)[^\s/?#]+\S*$""")
 /** Số Việt Nam, tổng đài 1800/1900 và số quốc tế có dấu cộng. */
 private val phone=Regex("""^(?:(?:\+?84|0)[ .-]?\d(?:[ .-]?\d){7,9}|1[89]00(?!\d*000$)(?![ .-]?(?:1[89]|20)\d\d$)(?:[ .-]?\d){4}(?:(?:[ .-]?\d){2})?|\+[1-9](?:[ .-]?\d){7,14})$""")
 private val email=Regex("""(?i)^(?:mailto:)?[a-z0-9._%+-]{1,64}@[a-z0-9-]+(?:\.[a-z0-9-]+)*\.[a-z]{2,24}$""")
 /**
  * Nội dung hiện trên thanh dán, chỉ nằm trong bộ nhớ chừng một phút. Lỏng hơn [sensitive] (dùng khi lưu lâu dài):
  * câu có số năm, giá tiền hay số điện thoại vẫn hiện, còn mật khẩu và khóa thì không.
  */
 fun clip(text:String,time:Long,codes:Boolean=true,others:Boolean=true):Clip?{
  val t=text.trim()
  if(t.isEmpty() || privateLink.containsMatchIn(t))return null
  if(email.matches(t))return if(!others)null else t.replaceFirst(Regex("(?i)^mailto:"),"").let{Clip(it,it,Clip.Kind.EMAIL,time)}
  if(site.matches(t))return if(!others)null else Clip(t,t.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@').removePrefix("www."),Clip.Kind.LINK,time)
  val code=otp(t)
  if(code!=null && (label.containsMatchIn(t) || code.length==6))
   return if(!codes)null else Clip(code,if(code.length==6)code.take(3)+" "+code.drop(3) else code,Clip.Kind.CODE,time)
  if(!others || label.containsMatchIn(t) || secret.containsMatchIn(t))return null
  if(phone.matches(t)){
   val d=t.filter{it.isDigit() || it=='+'}
   return Clip(text,if(d.length==10)d.take(4)+" "+d.substring(4,7)+" "+d.drop(7) else d,Clip.Kind.PHONE,time)
  }
  if(t.length>=8 && t.none{it.isWhitespace()} && t.any{it.isLetter()} && t.any{it.isDigit()})return null
  return Clip(text,t.take(160).replace(Regex("""\s+""")," "),Clip.Kind.TEXT,time)
 }
}
