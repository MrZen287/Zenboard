package vn.labansung

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Tệp sao lưu: cài đặt, gõ tắt và những gì đã học, khóa bằng mật khẩu người dùng tự đặt. */
object Backup {
 private const val MARK="ZENBOARD1"
 private const val ROUNDS=150_000
 /** Chỉ dùng trên máy đang chạy, không đem sang máy khác. */
 private val local=setOf("photo","foldGeometry","fold2","guide")
 class Content(val prefs:Map<String,Any>,val habits:String,val snips:List<Snip> =emptyList())
 private fun wrap(s:String)=s.replace("\\","\\\\").replace("\r","").replace("\n","\\n").replace("\t","\\t")
 private fun open(s:String)=Regex("""\\(.)""").replace(s){when(val c=it.groupValues[1]){"n"->"\n";"t"->"\t";else->Regex.escapeReplacement(c).let{_->c}}}
 @JvmOverloads fun pack(prefs:Map<String,*>,habits:String,snips:List<Snip> =emptyList())=buildString{
  // Bản cũ bỏ qua các dòng có loại lạ nên vẫn đọc được tệp này.
  for(s in snips)append("m\tsnip\t${wrap(s.name)}\t${wrap(s.text)}\t${wrap(s.key)}\t${wrap(s.kind)}\t\n")
  for((k,v) in prefs)if(k !in local)when(v){
   is Boolean->append("b\t$k\t$v\n")
   is Int->append("i\t$k\t$v\n")
   is String->append("s\t$k\t${v.replace("\\","\\\\").replace("\n","\\n")}\n")
  }
  append("---\n").append(habits)
 }
 fun unpack(text:String):Content{
  val prefs=LinkedHashMap<String,Any>()
  val snips=ArrayList<Snip>()
  for(line in text.substringBefore("---\n").lineSequence()){
   val part=line.split('\t',limit=3)
   if(part.size<3 || part[1] in local)continue
   when(part[0]){
    "m"->part[2].split('\t').map(::open).let{if(it.size>=4 && it[1].isNotBlank())snips.add(Snip(it[0],it[1].take(4000),it[2].take(20),it[3].take(1)))}
    "b"->prefs[part[1]]=part[2]=="true"
    "i"->part[2].toIntOrNull()?.let{prefs[part[1]]=it}
    "s"->prefs[part[1]]=Regex("""\\(.)""").replace(part[2]){if(it.groupValues[1]=="n")"\n" else it.groupValues[1]}
   }
  }
  return Content(prefs,text.substringAfter("---\n",""),snips)
 }
 private fun key(password:String,salt:ByteArray)=SecretKeySpec(
  SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(),salt,ROUNDS,256)).encoded,"AES")
 fun seal(text:String,password:String):ByteArray{
  val salt=ByteArray(16).also(SecureRandom()::nextBytes)
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.ENCRYPT_MODE,key(password,salt))
  c.updateAAD(MARK.toByteArray())
  return MARK.toByteArray()+salt+c.iv+c.doFinal(text.toByteArray())
 }
 /** Ném lỗi khi sai mật khẩu hoặc tệp hỏng, trả về null khi không phải tệp của Zenboard. */
 fun open(data:ByteArray,password:String):String?{
  val n=MARK.length
  if(data.size<n+44 || String(data,0,n)!=MARK)return null
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.DECRYPT_MODE,key(password,data.copyOfRange(n,n+16)),GCMParameterSpec(128,data,n+16,12))
  c.updateAAD(MARK.toByteArray())
  return String(c.doFinal(data,n+28,data.size-n-28))
 }
}
