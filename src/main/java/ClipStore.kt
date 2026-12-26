package vn.labansung

import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.*
import android.security.keystore.*
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.Executors
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import org.json.*

data class Entry(val id:String,val text:String,val time:Long,val pinned:Boolean=false,val photo:Boolean=false)
internal object Vault {
 private const val alias="labansung.clips.v1"
 private val key:SecretKey by lazy {
  val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (store.getKey(alias,null) as? SecretKey) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run{
   init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
   generateKey()
  }
 }
 fun read(file:File):ByteArray{
  val data=AtomicFile(file).readFully()
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,data.copyOfRange(0,12)))
  c.updateAAD(file.name.toByteArray())
  return c.doFinal(data,12,data.size-12)
 }
 fun write(file:File,data:ByteArray){
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  c.init(Cipher.ENCRYPT_MODE,key)
  c.updateAAD(file.name.toByteArray())
  val bytes=c.iv+c.doFinal(data)
  val a=AtomicFile(file)
  val out=a.startWrite()
  try{out.write(bytes);a.finishWrite(out)}catch(e:Exception){a.failWrite(out);throw e}
 }
}

class ClipStore private constructor(private val app:Context){
 companion object {
  @Volatile private var instance:ClipStore?=null
  fun get(c:Context)=instance ?: synchronized(this){instance ?: ClipStore(c.applicationContext).also{instance=it}}
 }
 private val worker=Executors.newSingleThreadExecutor()
 private val main=Handler(Looper.getMainLooper())
 private val dir=File(app.noBackupFilesDir,"clips")
 private val index=File(dir,"entries")
 private val prefs=app.prefs()
 @Volatile var items:List<Entry> = emptyList()
  private set
 private val listeners=mutableSetOf<()->Unit>()
 fun watch(f:()->Unit){listeners.add(f);f()}
 fun unwatch(f:()->Unit){listeners.remove(f)}
 private fun notifyViews(){main.post{listeners.toList().forEach{it()}}}
 private val expire=Runnable{prune()}
 private fun ttl()=ClipRules.hours[prefs.getInt("ttl",0)]*3600000L
 private fun trim(list:List<Entry>):List<Entry>{
  val duration=ttl()
  val cutoff=System.currentTimeMillis()-duration
  val ordered=list.sortedByDescending{it.time}
  val recent=ordered.filter{!it.pinned && (duration==0L || it.time>cutoff)}
  return ordered.filter{it.pinned}+recent.take(ClipRules.limits[prefs.getInt("limit",0)])
 }
 private fun schedule(){
  main.removeCallbacks(expire)
  val duration=ttl()
  val oldest=items.lastOrNull{!it.pinned}?:return
  if(duration>0)main.postDelayed(expire,(oldest.time+duration-System.currentTimeMillis()).coerceAtLeast(1000))
 }
 private var ready=false
 init{
  worker.execute{
   try{
    dir.mkdirs()
    val data=if(index.exists())JSONArray(String(Vault.read(index),Charsets.UTF_8)) else JSONArray()
    val loaded=List(data.length()){i->data.getJSONObject(i).run{Entry(getString("id"),getString("text"),getLong("time"),getBoolean("pin"),getBoolean("photo"))}}
    ready=true
    items=trim(loaded)
    if(loaded!=items)persist(items)
    schedule();notifyViews()
    val keep=items.filter{it.photo}.map{it.id}.toSet()
    dir.listFiles()?.filter{it.name.endsWith(".img") && it.nameWithoutExtension !in keep}?.forEach{it.delete()}
   }catch(_:Exception){errorMessage()}
  }
 }
 private fun errorMessage(){main.post{android.widget.Toast.makeText(app,"Không thể mở hoặc lưu bộ nhớ tạm",android.widget.Toast.LENGTH_SHORT).show()}}
 private fun persist(updated:List<Entry>){
  val array=JSONArray()
  for(x in updated)array.put(JSONObject().put("id",x.id).put("text",x.text).put("time",x.time).put("pin",x.pinned).put("photo",x.photo))
  Vault.write(index,array.toString().toByteArray())
 }
 private fun save(list:List<Entry>){
  if(!ready)return
  val updated=trim(list)
  if(items!=updated){
   persist(updated)
   val removed=items.filter{old->old.photo && updated.none{it.id==old.id}}
   items=updated
   removed.forEach{thumbs.remove(it.id);File(dir,it.id+".img").delete()}
  }
  schedule();notifyViews()
 }
 private fun change(stamp:Long=0,done:(()->Unit)?=null,f:(List<Entry>)->List<Entry>){worker.execute{try{
  if(ready && (stamp==0L || stamp>prefs.getLong("lastClip",0L))){
   val updated=f(items)
   save(updated)
   if(stamp>0 && updated.any{it.time==stamp} && items.any{it.time==stamp})
    prefs.edit().putLong("lastClip",stamp).apply()
  }
 }catch(_:Exception){errorMessage()}finally{done?.invoke()}}}
 fun clearRecent()=change{list->list.filter{it.pinned}}
 fun prune()=change{it}
 fun remove(ids:Set<String>)=change{list->list.filterNot{it.id in ids}}
 fun pin(ids:Set<String>,flag:Boolean)=change{list->list.map{if(it.id in ids)it.copy(pinned=flag,time=System.currentTimeMillis()) else it}}
 fun edit(id:String,text:String,result:(Boolean)->Unit){
  if(text.isBlank() || text.length>16000 || ClipRules.sensitive(text)){result(false);return}
  change(done={
   val saved=ready && items.any{it.id==id && it.text==text && !it.photo}
   main.post{result(saved)}
  }){list->val old=list.find{it.id==id && !it.photo}?:return@change list
   list.filterNot{it.id==id || !it.photo && it.text==text}+old.copy(text=text,time=System.currentTimeMillis(),pinned=old.pinned || list.any{it.text==text && it.pinned})}
 }
 fun record(text:String,uri:Uri?,stamp:Long){
  if(!prefs.getBoolean("history",false) || stamp<=prefs.getLong("lastClip",0L))return
  if(uri==null && (text.isBlank() || text.length>16000 || ClipRules.sensitive(text)))return
  if(uri!=null && (!prefs.getBoolean("photos",false) || uri.scheme!="content" || uri.authority=="${app.packageName}.images"))return
  var pending:File?=null
  change(stamp,done={pending?.let{file->if(items.none{it.photo && it.id==file.nameWithoutExtension})file.delete()}}){list->
   if(!prefs.getBoolean("history",false))return@change list
   val bytes=uri?.let{if(!prefs.getBoolean("photos",false))return@change list else photo(it)?:return@change list}
   val value=if(bytes==null)text else android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(bytes),android.util.Base64.NO_WRAP)
   val old=list.firstOrNull{it.text==value && it.photo==(bytes!=null)}
   val id=old?.id?:UUID.randomUUID().toString()
   if(bytes!=null && old==null)Vault.write(File(dir,"$id.img").also{pending=it},bytes)
   list.filterNot{it.id==id}+Entry(id,value,stamp,old?.pinned==true,bytes!=null)
  }
 }
 private fun photo(uri:Uri):ByteArray?=runCatching{
  val bmp=ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver,uri)){decoder,info,_->
   val size=info.size
   val factor=maxOf(size.width,size.height)/1440.0
   if(factor>1)decoder.setTargetSize((size.width/factor).toInt().coerceAtLeast(1),(size.height/factor).toInt().coerceAtLeast(1))
   decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
  }
  val out=java.io.ByteArrayOutputStream()
  try{if(!bmp.compress(Bitmap.CompressFormat.PNG,100,out) || out.size()>6000000)null else out.toByteArray()}finally{bmp.recycle()}
 }.getOrNull()
 fun image(id:String):ByteArray?{
  if(items.none{it.id==id && it.photo})return null
  return runCatching{Vault.read(File(dir,"$id.img"))}.getOrNull()
 }
 private val thumbs=object:android.util.LruCache<String,Bitmap>(3*1024*1024){
  override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
 }
 fun thumbnail(id:String,done:(Bitmap)->Unit){
  worker.execute{
   thumbs.get(id)?.let{main.post{done(it)};return@execute}
   val bytes=image(id)?:return@execute
   val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=4})?:return@execute
   thumbs.put(id,bitmap)
   main.post{done(bitmap)}
  }
 }
}

class ClipImages:ContentProvider(){
 override fun onCreate()=true
 override fun getType(uri:Uri)="image/png"
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor{
  if(mode!="r")throw java.io.FileNotFoundException()
  val bytes=ClipStore.get(requireNotNull(context)).image(uri.lastPathSegment.orEmpty())?:throw java.io.FileNotFoundException()
  return openPipeHelper(uri,"image/png",null,bytes){fd,_,_,_,_->
   runCatching{ParcelFileDescriptor.AutoCloseOutputStream(fd).use{it.write(bytes)}}
  }
 }
 override fun query(u:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,o:String?):android.database.Cursor?=null
 override fun insert(u:Uri,v:ContentValues?):Uri?=null
 override fun delete(u:Uri,s:String?,a:Array<out String>?)=0
 override fun update(u:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
}
