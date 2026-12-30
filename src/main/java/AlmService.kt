package vn.labansung

import java.io.File
import android.app.Service
import android.content.*
import android.os.*
import com.blackberry.nuanceshim.NuanceSDK
import java.text.Normalizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

// Private process, same UID as the keyboard. Only this process loads XT9.
class AlmService:Service(){
 private val api by lazy{NuanceSDK()}
 private var handle=0L

 private var active=""
 private var correction:String?=null
 private fun detach(){
  if(active.isNotEmpty()){check(api.detachDLMFile(handle));active=""}
 }
 @Synchronized private fun process(profile:Int,epoch:Long,ctx:String,prefix:String,learn:Boolean,newWord:Boolean):List<String>{
  correction=null
  if(handle==0L || profile !in 0..2)return emptyList()
  val file=if(profile==0)"" else "zen-$profile-$epoch.bin"
  if(active!=file || profile!=0 && epoch!=Dlm.epoch(this)){
   detach()
   if(file.isNotEmpty()){
    Dlm.locked(this){
     if(epoch==Dlm.epoch(this) && api.attachDLMFile(handle,file)){
      active=file
      api.setExplicitLearning(handle,true)
     }
    }
   }
  }
  if(learn){
   if(active==file && active.isNotEmpty() && prefix.length in 2..20 && prefix.all(Char::isLetter)){
    api.clear(handle)
    if(newWord)api.addWord(handle,prefix)
    if(ctx.isNotEmpty())api.scanBuffer(handle,ctx+prefix+" ")
   }
   return emptyList()
  }
  return predict(ctx,prefix)
 }
 private val binder=object:Binder(){
  override fun onTransact(code:Int,data:Parcel,reply:Parcel?,flags:Int):Boolean{
   if(code !in FIRST_CALL_TRANSACTION..FIRST_CALL_TRANSACTION+1 || reply==null)return super.onTransact(code,data,reply,flags)
   synchronized(this@AlmService){
    val result=runCatching{process(data.readInt(),data.readLong(),data.readString().orEmpty(),data.readString().orEmpty(),code!=FIRST_CALL_TRANSACTION,code!=FIRST_CALL_TRANSACTION && data.readInt()==1)}.getOrDefault(emptyList())
    reply.writeString(correction.takeIf{result.isNotEmpty()})
    reply.writeStringList(result)
   }
   return true
  }
 }
 override fun onBind(i:Intent)=binder
 override fun onCreate(){
  super.onCreate()
  runCatching {
   val h=api.init(assets,noBackupFilesDir.absolutePath,noBackupFilesDir.absolutePath)
   check(h!=0L)
   handle=h
   check(api.setLanguage(h,arrayOf("vi","VN")))
   check(api.loadKeyboardLayout(h,false,""))
   check(api.setKeyboardSize(h,1000,400))
   api.setExplicitLearning(h,false)
   // Fixed synthetic input only. Never log user text.
   check("giờ" in predict("bây ",""))
   android.util.Log.i("Zenboard","ALM3 vi ready")
  }.onFailure{
   release()
   android.util.Log.w("Zenboard","ALM3 unavailable, local predictions only")
  }
 }
 // Nuance represents tone marks separately from Vietnamese vowel letters.
 private fun input(s:String):String=buildString{
  for(c in s){
   val tone=Marks.tone(c.toString())
   if(tone==null)append(c) else{
    append(Normalizer.normalize(Marks.untoned(c.toString()),Normalizer.Form.NFC))
    append(tone)
   }
  }
 }
 @Synchronized private fun predict(ctx:String,prefix:String):List<String>{
  val h=handle
  if(h==0L || ctx.length>100 || prefix.length>24)return emptyList()
  api.clear(h)
  if(!api.setContextBuffer(h,input(ctx)))return emptyList()
  if(prefix.isNotEmpty() && !api.setSymbols(h,input(prefix)))return emptyList()
  if(api.buildSelectionList(h)<0)return emptyList()
  return (0 until api.getSelectionListSize(h).coerceIn(0,16)).mapNotNull{
   val info=api.getSelectionListWord(h,it)?:return@mapNotNull null
   val w=Normalizer.normalize(info.word?:return@mapNotNull null,Normalizer.Form.NFC)
   if(prefix.isNotEmpty() && correction==null && info.isSpellCorrected && (it<=1 || info.shouldAutoAccept) && !w.equals(prefix,true))correction=w
   w
  }
 }
 @Synchronized private fun release(){
  if(handle!=0L){runCatching{detach()};runCatching{api.dispose(handle)}}
  handle=0
 }
 override fun onDestroy(){release();super.onDestroy()}
}

internal object Dlm{
 private fun marker(c:Context)=File(c.noBackupFilesDir,"xt-generation")
 @Volatile private var cached:Long?=null
 fun epoch(c:Context)=cached?:marker(c).lastModified().also{if(c !is AlmService)cached=it}
 fun locked(c:Context,action:()->Unit){
  java.io.RandomAccessFile(File(c.noBackupFilesDir,"xt-lock"),"rw").use{f->f.channel.lock().use{action()}}
 }
 fun reset(c:Context)=runCatching{
  locked(c){
   marker(c).writeText("reset")
   cached=marker(c).lastModified()
   val dir=File(c.noBackupFilesDir,"nuance")
   if(dir.exists())check(dir.listFiles()!!.filter{it.name.startsWith("zen-")}.all{it.delete()})
  }
 }.isSuccess
}

internal class AlmClient(private val ctx:Context):ServiceConnection{
 private val pool=Executors.newSingleThreadExecutor()
 private val latest=AtomicReference<Runnable?>()
 @Volatile private var remote:IBinder?=null
 private var pending:Runnable?=null
 private var bound=false
 private var stopped=false
 override fun onServiceConnected(name:ComponentName,b:IBinder){
  if(stopped)return
  remote=b
  pending?.run()
  pending=null
 }
 override fun onServiceDisconnected(name:ComponentName){remote=null;close()}
 override fun onBindingDied(name:ComponentName){close()}
 fun cancel(){pending=null;latest.set(null)}
 fun close(){
  if(stopped)return
  stopped=true
  cancel()
  if(bound)runCatching{ctx.unbindService(this)}
  remote=null
  pool.shutdownNow()
 }
 fun learn(profile:Int,epoch:Long,context:String,word:String,newWord:Boolean){
  if(stopped || profile==0)return
  val b=remote?:return
  pool.execute{
   val data=Parcel.obtain()
   val reply=Parcel.obtain()
   try{
    data.writeInt(profile);data.writeLong(epoch);data.writeString(context);data.writeString(word);data.writeInt(if(newWord)1 else 0)
    b.transact(IBinder.FIRST_CALL_TRANSACTION+1,data,reply,0)
   }catch(_:RemoteException){}finally{reply.recycle();data.recycle()}
  }
 }
 fun request(a:Ask,profile:Int,done:(List<String>,String?)->Unit){
  if(stopped || a.shown.length>12 || !a.shown.all(Char::isLetter))return
  val words=a.context.takeLast(3).takeLastWhile{it.length in 1..20 && it.all(Char::isLetter)}
  if(words.isEmpty() && a.shown.isEmpty())return
  val context=if(words.isEmpty())"" else words.joinToString(" ",postfix=" ").lowercase()
  val prefix=a.shown.lowercase()
  val job=Runnable{
   val b=remote?:return@Runnable
   val data=Parcel.obtain()
   val reply=Parcel.obtain()
   try{
    data.writeInt(profile);data.writeLong(Dlm.epoch(ctx))
    data.writeString(context)
    data.writeString(prefix)
    if(b.transact(IBinder.FIRST_CALL_TRANSACTION,data,reply,0)){
     val candidate=reply.readString()
     val result=reply.createStringArrayList().orEmpty()
     ctx.mainExecutor.execute{if(!stopped)done(result,candidate)}
    }
   }catch(_:RemoteException){}finally{reply.recycle();data.recycle()}
  }
  fun enqueue(){
   if(latest.getAndSet(job)==null)pool.execute{
    while(true){val next=latest.getAndSet(null)?:break;runCatching{next.run()}}
   }
  }
  if(remote!=null){enqueue();return}
  pending=Runnable{enqueue()}
  if(!bound){
   bound=runCatching{ctx.bindService(Intent(ctx,AlmService::class.java),this,Context.BIND_AUTO_CREATE)}.getOrDefault(false)
   if(!bound)close()
  }
 }
}
