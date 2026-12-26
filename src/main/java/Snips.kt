package vn.labansung

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Mẫu câu người dùng tự ghim. Lưu trên máy, đã mã hóa vì hay có số tài khoản và địa chỉ. */
data class Snip(val name:String,val text:String,
 /** Chữ tắt: gõ đúng chữ này thì bàn phím mời [text]. */
 val key:String="",
 /** Rỗng là mẫu câu thường. Dòng hay dùng thì xem [Handy.PHONE], [Handy.HOME], [Handy.OTHER]. */
 val kind:String=""){
 val flat by lazy{Marks.plain(text.trim().lowercase())}
}
/** Gộp hai danh sách: bỏ mục trùng, chữ tắt đã có thì giữ của danh sách [now]. */
internal fun joined(now:List<Snip>,more:List<Snip>):List<Snip>{
 val out=now.toMutableList()
 for(s in more){
  if(out.size>=60 || out.any{it.text==s.text && it.kind==s.kind && it.name==s.name})continue
  out.add(if(s.key.isNotEmpty() && out.any{it.key.equals(s.key,true)})s.copy(key="") else s)
 }
 return out
}
object Snips{
 const val MAX=60
 private val worker=Executors.newSingleThreadExecutor()
 private val main=Handler(Looper.getMainLooper())
 @Volatile var items:List<Snip> = emptyList()
  private set
 @Volatile private var ready=false
 private fun file(c:Context)=File(c.noBackupFilesDir,"mau-cau")
 /** Đọc một lần rồi gọi [done] ở luồng giao diện. */
 fun load(c:Context,done:()->Unit={}){
  val app=c.applicationContext
  worker.execute{
   if(!ready)runCatching{
    val f=file(app)
    val a=if(f.exists())JSONArray(String(Vault.read(f),Charsets.UTF_8)) else JSONArray()
    items=List(a.length()){i->a.getJSONObject(i).run{Snip(getString("n"),getString("t"),optString("k"),optString("g"))}}
    ready=true
   }.onFailure{android.util.Log.w("Zenboard","Snippets unavailable",it)}
   main.post(done)
  }
 }
 /** Ghi đè danh sách. [done] nhận false khi không lưu được, lúc đó danh sách cũ còn nguyên. */
 fun save(c:Context,list:List<Snip>,done:(Boolean)->Unit){
  val app=c.applicationContext
  worker.execute{
   val ok=ready && runCatching{
    val a=JSONArray();for(s in list.take(MAX))a.put(JSONObject().put("n",s.name).put("t",s.text).put("k",s.key).put("g",s.kind))
    Vault.write(file(app),a.toString().toByteArray())
    items=list.take(MAX)
   }.isSuccess
   main.post{done(ok)}
  }
 }
 /** Đọc xong mới trả về, chỉ gọi ở luồng nền. */
 fun all(c:Context):List<Snip>{
  val wait=java.util.concurrent.CountDownLatch(1)
  load(c);worker.execute{wait.countDown()};wait.await()
  check(ready){"Snippets unavailable"}
  return items
 }
 fun drop(c:Context,text:String,done:()->Unit){
  val left=items.filterNot{it.kind.isNotEmpty() && (it.text==text || it.kind==Handy.PHONE && Handy.digits(it.text)==text)}
  items=left
  save(c,left){done()}
 }
 /** Gộp mẫu từ tệp sao lưu, không ghi đè cái đang có. */
 fun merge(c:Context,more:List<Snip>):Boolean{
  val now=all(c)
  val next=joined(now,more)
  if(next==now)return true
  val wait=java.util.concurrent.ArrayBlockingQueue<Boolean>(1)
  save(c,next){wait.add(it)}
  return wait.poll(10,java.util.concurrent.TimeUnit.SECONDS)?:false
 }
}
