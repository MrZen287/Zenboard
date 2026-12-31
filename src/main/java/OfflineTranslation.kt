package vn.labansung

import android.os.Handler
import android.os.Looper
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.*
import java.util.Locale

internal object LanguagePacks {
 fun installed()=RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java)
 val codes by lazy { listOf("vi","en") + (TranslateLanguage.getAllLanguages()-setOf("vi","en")).sortedBy(::name) }
 fun name(code:String)=Locale.forLanguageTag(code).getDisplayLanguage(Locale.forLanguageTag("vi")).replaceFirstChar{it.uppercase()}
 fun model(code:String)=TranslateRemoteModel.Builder(code).build()
 val pending=mutableMapOf<String,com.google.android.gms.tasks.Task<Void>>()
 fun change(code:String,remove:Boolean):com.google.android.gms.tasks.Task<Void>{
  pending[code]?.let{return it}
  val manager=RemoteModelManager.getInstance()
  val task=if(remove)manager.deleteDownloadedModel(model(code)) else manager.download(model(code),DownloadConditions.Builder().build())
  pending[code]=task
  task.addOnCompleteListener{pending.remove(code)}
  return task
 }
}

// One client per active direction. Discard late work after edits or an editor switch.
internal class OfflineTranslation(val from:String,val to:String,
 private val changed:()->Unit,private val deliver:(String,Int)->Unit) {
 private val handler=Handler(Looper.getMainLooper())
 private val translator=Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
 private var ready=false
 private var closed=false
 private var busy=false
 private var waiting=false
 var revision=0;private set
 var status="Đang kiểm tra gói…";private set
 var failed=false;private set
 private var word=""
 private var wordStart=0
 private var options=Options()
 var draft=TranslationDraft();private set
 val source get()=draft.text
 var upper=false;private set
 private var waitingResult:List<DraftPart>?=null
 private var lastCommitted=listOf<DraftPart>()
 var dirty=false;private set
 fun restore(saved:TranslationDraft,newPair:Boolean=false){
  draft=if(newPair)saved.forNewPair() else saved
  lastCommitted=saved.pieces
  word=""
  dirty=draft.pieces.any{!it.direct && it.target.isEmpty()}
 }
 val erase=TranslationErase()
 fun deleteGesture(count:Int,restore:Boolean):Boolean{
  if(upper)return false
  val now=android.os.SystemClock.uptimeMillis()
  val ok=if(restore)erase.restore(draft,now) else erase.cut(draft,count,now)
  if(ok){word="";revision++;schedule()}
  return ok
 }
 fun cursor(pos:Int,end:Int=pos){
  erase.clear()
  upper=false;word="";draft.select(pos,end);changed()
 }
 fun focusTop(){
  if(upper)return
  erase.clear()
  upper=true;word="";changed()
 }
 fun mirror(new:String,cleared:Boolean=false){
  erase.clear()
  revision++;handler.removeCallbacks(request);waiting=false;dirty=false
  word="";waitingResult=null
  if(cleared){draft.reset();upper=false}
  else{
   upper=true
   if(draft.output!=lastCommitted.joinToString(""){it.target})draft.commit(lastCommitted)
   draft.mirror(new)
  }
  lastCommitted=draft.pieces
  changed()
 }
 fun landed(id:Int){
  if(id!=revision)return
  waitingResult?.let{draft.commit(it)}
  lastCommitted=draft.pieces;waitingResult=null;dirty=false
 }
 fun prediction(base:Ask):Ask{
  val left=source.take(draft.left)
  val shown=left.takeLastWhile{it.isLetterOrDigit()}
  val history=left.dropLast(shown.length).takeLast(180).trim().split(' ').filter{it.isNotEmpty()}.takeLast(3)
  return base.copy(raw=word.ifEmpty{shown},shown=shown,previous=history.lastOrNull().orEmpty(),before=history.getOrNull(history.size-2).orEmpty(),
   context=history,english=from=="en",foreign=from=="en" || base.foreign,literal=false,next=shown.isEmpty() && left.endsWith(' '),
   predict=!upper && base.predict && from in listOf("vi","en"),bar=false,touches=Touches.NONE,rejected=false)
 }
 fun accept(text:String){
  val left=source.take(draft.left)
  draft.select(left.length-left.takeLastWhile{it.isLetterOrDigit()}.length,draft.right)
  paste(text+" ")
 }
 fun start(){
  failed=false
  if(ready){schedule();return}
  status="Đang tải gói dịch…";changed()
  translator.downloadModelIfNeeded().addOnCompleteListener{
   if(!closed){
    ready=it.isSuccessful;failed=!ready
    status=if(ready)"" else "Lỗi tải · chạm thử lại"
    changed()
    if(ready && dirty)schedule()
   }
  }
 }
 fun paste(text:String){
  erase.clear()
  word="";draft.edit(text);revision++;schedule()
 }
 fun input(s:String,opt:Options){
  erase.clear()
  options=opt
  if(s=="⌫" && word.isEmpty()){
   if(draft.left==draft.right && draft.left>0)draft.select(source.offsetByCodePoints(draft.left,-1),draft.right)
   paste("");return
  }
  if(s=="⌫" || s.length==1 && (s[0].isLetter() || opt.vni && s[0].isDigit() && word.isNotEmpty()) && word.length<80){
   if(word.isEmpty())wordStart=draft.left
   else draft.select(wordStart,draft.right)
   word=if(s=="⌫")word.dropLast(1) else word+s
   draft.edit(if(from=="vi" && word.isNotEmpty())Viet.render(word,options) else word)
   revision++;schedule()
  }else paste(s)
 }
 fun move(dir:String,byWord:Boolean){
  val text=source
  val backward=dir=="left" || dir=="up"
  var n=draft.caret
  if(byWord || dir=="up" || dir=="down"){
   if(backward){
    while(n>0 && text[n-1].isWhitespace())n--
    while(n>0 && !text[n-1].isWhitespace())n--
   }else{
    while(n<text.length && !text[n].isWhitespace())n++
    while(n<text.length && text[n].isWhitespace())n++
   }
  }else if(backward && n>0 || !backward && n<text.length)n=text.offsetByCodePoints(n,if(backward)-1 else 1)
  cursor(n)
 }
 private fun schedule(){
  handler.removeCallbacks(request)
  dirty=true;waiting=false;waitingResult=null
  if(ready){failed=false;status=""}
  if(source.isBlank())draft.reset()
  changed()
  if(source.isEmpty())deliver("",revision)
  else if(ready)handler.postDelayed(request,350)
 }
 private val request=Runnable{runLatest()}
 private fun runLatest(){
  if(closed)return
  if(busy){waiting=true;return}
  val id=revision
  val parts=draft.pieces.toMutableList()
  busy=true
  fun next(start:Int){
   if(closed)return
   if(id!=revision){busy=false;if(waiting){waiting=false;runLatest()};return}
   var i=start
   while(i<parts.size && (parts[i].direct || parts[i].target.isNotEmpty()))i++
   if(i==parts.size){
    busy=false;waitingResult=parts
    deliver(parts.joinToString(""){it.target},id);return
   }
   val src=parts[i].source
   if(src.isBlank()){parts[i]=parts[i].copy(target=src);next(i+1);return}
   val at=i
   translator.translate(src.trim()).addOnCompleteListener{
    if(closed)return@addOnCompleteListener
    if(id!=revision){next(at);return@addOnCompleteListener}
    if(it.isSuccessful && it.result.isNotBlank()){
     val prefix=src.takeWhile{ch->ch.isWhitespace()}
     val suffix=if(at<parts.lastIndex)src.takeLastWhile{ch->ch.isWhitespace()} else ""
     parts[at]=parts[at].copy(target=prefix+it.result+suffix)
     next(at+1)
    }else{busy=false;failed=true;status="Lỗi dịch · chạm thử lại";changed()}
   }
  }
  next(0)
 }
 fun close(){closed=true;handler.removeCallbacks(request);translator.close()}
}

// Corrections update the editor quietly. Animate only the extra words.
internal fun addedTranslation(old:String,new:String):String{
 if(old.isBlank())return new
 if(new.startsWith(old) && old.last().code>=0x3000)return new.drop(old.length).trim()
 val words=Regex("""\S+""")
 val previous=words.findAll(old).map{it.value}.toList()
 val items=words.findAll(new).toList()
 val extra=items.size-previous.size
 if(extra<=0)return ""
 var end=items.size
 while(end>extra && items[end-1].value.equals(previous[end-extra-1],true))end--
 return new.substring(items[end-extra].range.first,items[end-1].range.last+1)
}
