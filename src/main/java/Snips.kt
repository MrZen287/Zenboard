package vn.labansung

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Mẫu câu người dùng tự ghim. Lưu trên máy, đã mã hóa vì hay có số tài khoản và địa chỉ. */
data class Snip(val name:String,val text:String)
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
    items=List(a.length()){i->a.getJSONObject(i).run{Snip(getString("n"),getString("t"))}}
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
    val a=JSONArray();for(s in list.take(MAX))a.put(JSONObject().put("n",s.name).put("t",s.text))
    Vault.write(file(app),a.toString().toByteArray())
    items=list.take(MAX)
   }.isSuccess
   main.post{done(ok)}
  }
 }
}
