package vn.labansung

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

object Personal:Own {
 private val worker=Executors.newSingleThreadScheduledExecutor()
 private val habits=Habits()
 @Volatile private var ready=false
 @Volatile private var started=false
 private var failures=0
 /** Từ đã giữ và cách sửa đã học, đọc được ngay cả khi luồng khác đang giữ [habits]. */
 @Volatile private var quick=Habits.Quick(emptySet(),emptyMap())
 /** Địa chỉ đã học, hay dùng đứng trước. */
 @Volatile private var book=emptyList<String>()
 @Volatile var often=emptyList<String>()
  private set
 @Volatile var phones=emptyList<String>()
  private set
 private fun report(){
  android.util.Log.w("Zenboard","Không thể đọc hoặc ghi dữ liệu học cá nhân")
 }
 private lateinit var file:File
 private var pending:ScheduledFuture<*>?=null
 fun start(ctx:Context){
  if(started)return
  started=true
  file=File(ctx.noBackupFilesDir,"word-counts.v1")
  worker.execute{
   val saved=if(!file.exists() && !File(file.path+".bak").exists())"" else read()?:return@execute
   synchronized(habits){habits.restore(saved);quick=habits.quick();places();ready=true}
  }
 }
 /** Kho khóa có thể chưa sẵn sàng lúc vừa mở máy nên thử lại. Không ghi đè tệp nếu chưa đọc được. */
 private fun read():String?{
  var lost=false
  for(wait in longArrayOf(0,1000,4000)){
   if(wait>0)Thread.sleep(wait)
   val data=runCatching{Vault.read(file).decodeToString()}
   data.onSuccess{return it}
   // Khóa đọc được nhưng không giải mã được tệp thì thử lại cũng vậy. Cất ngay để không bỏ mất việc học mới.
   if(data.exceptionOrNull() is javax.crypto.AEADBadTagException){lost=true;break}
  }
  // Khóa đọc được mà tệp không khớp khóa (dữ liệu chép từ máy khác) thì không bao giờ mở lại được. Cất tệp sang bên rồi học lại từ đầu.
  if(lost){
   var n=0
   var to=File(file.path+".bad")
   while(to.exists()){n++;to=File(file.path+".bad."+n)}
   if(file.renameTo(to)){
    android.util.Log.w("Zenboard","Dữ liệu học cá nhân không khớp khóa, đã cất vào "+to.name)
    return ""
   }
  }
  report()
  started=false
  return null
 }
 private fun later(){if(pending==null)pending=worker.schedule({save()},20,TimeUnit.SECONDS)}
 private inline fun change(crossinline f:()->Unit){worker.execute{synchronized(habits){f()};later()}}
 /** Như [change], cho những việc đổi từ đã giữ hoặc cách sửa. */
 private inline fun alter(crossinline f:()->Unit)=change{f();quick=habits.quick();places()}
 private fun places(){book=habits.addresses();often=habits.often();phones=habits.phones()}
 fun phone(n:String){worker.execute{synchronized(habits){habits.phone(n);places()};save()}}
 fun dropPhone(n:String){phones=phones-n;worker.execute{synchronized(habits){habits.dropPhone(n);places()};save()}}
 // Cụm bàn phím sẽ gợi ý sau từ vừa học, chờ các từ kế tiếp để tự chấm đúng sai.
 private var due:List<String>?=null
 private var hit=0
 fun learn(before:List<String>,word:String,kind:String,model:WordModel?,trust:(String)->Boolean){
  worker.execute{
   // Gộp các lần ghi, tránh mã hóa lại toàn bộ tệp sau từng từ.
   if(!synchronized(habits){habits.learn(before,word,kind)})return@execute
   later()
   val wait=due
   if(wait!=null){
    val right=before.isNotEmpty() && word.equals(wait[hit],true)
    if(right && ++hit<wait.size)return@execute
    synchronized(habits){habits.score(right)}
   }
   hit=0
   due=model?.let{synchronized(habits){Guess(it,habits,kind,trust).more(before+word)}}
  }
 }
 fun addresses()=if(ready)book else emptyList()
 /** Địa chỉ hiếm khi học nên ghi ngay, không chờ gộp như từ. */
 fun address(a:String){worker.execute{synchronized(habits){habits.address(a);places()};save()}}
 fun dropAddress(a:String){book=book-a;worker.execute{synchronized(habits){habits.dropAddress(a);places()};save()}}
 fun forget(before:List<String>,word:String,kind:String)=change{habits.forget(before,word,kind)}
 fun correct(wrong:String,right:String)=alter{habits.correct(wrong,right)}
 fun unfix(word:String)=alter{habits.unfix(word)}
 override fun fix(word:String,sure:Boolean)=if(!ready)null else quick.fix(word,sure)
 override fun expand(letters:String)=if(!ready)null else synchronized(habits){habits.expand(letters)}
 fun vocabulary(done:(List<String>,Int)->Unit){
  worker.execute{
   val snapshot=synchronized(habits){habits.vocabulary() to habits.learned().size}
   val sorted=snapshot.first.sorted()
   android.os.Handler(android.os.Looper.getMainLooper()).post{if(ready)done(sorted,snapshot.second)}
  }
 }
 fun forgetEverywhere(word:String,done:()->Unit){
  worker.execute{
   synchronized(habits){habits.forgetEverywhere(word);quick=habits.quick()}
   save()
   android.os.Handler(android.os.Looper.getMainLooper()).post{done()}
  }
 }
 fun learned()=if(!ready)emptyList() else synchronized(habits){habits.learned()}
 /** Đoán với dữ liệu đã học. [own] tắt thì chỉ dùng dữ liệu chung. */
 override fun <T> guess(model:WordModel,own:Boolean,kind:String,trust:(String)->Boolean,f:(Guess)->T):T=
  if(!own || !ready)f(Guess(model,null,"",trust)) else synchronized(habits){f(Guess(model,habits,kind,trust))}
 /** Chờ đọc xong tệp đã học rồi mới chép, null khi không đọc được. Không gọi ở luồng giao diện hay luồng học. */
 fun export():String?=worker.submit(java.util.concurrent.Callable{if(ready)synchronized(habits){habits.copy()}.encode() else null}).get()
 /** Gộp dữ liệu từ tệp sao lưu và ghi ngay. Trả về false khi chưa lưu được. */
 fun absorb(data:String):Boolean=worker.submit(java.util.concurrent.Callable{
  if(!ready)return@Callable false
  synchronized(habits){habits.absorb(data);quick=habits.quick();places()}
  save()
  failures==0
 }).get()
 /** Runs on the worker only. */
 private fun save(){
  pending?.cancel(false);pending=null
  // Chỉ khóa lúc chép. Đổi ra chữ, mã hóa và ghi tệp thì bàn phím vẫn dùng dữ liệu bình thường.
  val data=synchronized(habits){habits.copy()}.encode().encodeToByteArray()
  if(!ready)return
  runCatching{Vault.write(file,data)}.onSuccess{failures=0}.onFailure{
   report()
   if(++failures<=3)later()
  }
 }
 fun flush(){worker.execute{if(pending!=null)save()}}
 /** Cụm người dùng đã gõ và giữ ít nhất hai lần thì không sửa theo ngữ cảnh nữa. */
 override fun uses(previous:String,word:String)=ready && previous.isNotEmpty() && synchronized(habits){habits.uses(previous,word)}
 /** Người dùng đã bấm xóa để lấy lại từ này, từ nay không tự sửa nó nữa. */
 fun keep(word:String){
  alter{habits.keep(word)}
 }
 override fun kept(word:String)=ready && quick.kept(word)
 fun reset(ctx:Context){
  start(ctx)
  ready=false;book=emptyList();often=emptyList();phones=emptyList()
  worker.execute{
   pending?.cancel(false);pending=null
   synchronized(habits){habits.restore("");quick=habits.quick();places();AtomicFile(file).delete();ready=true}
  }
 }
}
