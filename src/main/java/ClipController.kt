package vn.labansung

import android.content.*
import android.os.*
import android.text.InputType.*
import android.view.inputmethod.EditorInfo

class ClipController(private val ctx:Context,private val redraw:()->Unit){
 private val manager=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
 private val p=ctx.prefs()
 private val handler=Handler(Looper.getMainLooper())
 private var active=false
 private var privateField=false
 private var listening=false
 private var expires=0L
 private val period=60000L
 // Chỉ nằm trong bộ nhớ, mất khi bàn phím bị tắt.
 private val recent=mutableListOf<Clip>()
 private val removed=hashSetOf<String>()
 private var seen=0L
 /** Người dùng vuốt gọi thanh lên: cho thấy cả đoạn cũ và đoạn đã đóng trước đó. */
 var called=false
  private set
 /** Gọi thanh lên bằng tay. Trả về false khi không có gì để dán. */
 fun summon():Boolean{
  if(!active || privateField)return false
  called=true;peek();extend(period)
  if(shown.isEmpty()){called=false;expires=0L;handler.removeCallbacks(expire);return false}
  return true
 }
 /** Đang gõ chữ mới thì trả thanh cho từ gợi ý. */
 fun rest(){called=false;expires=0L;handler.removeCallbacks(expire)}
 /** Đọc đoạn đang nằm trong bộ nhớ tạm của máy dù đã chép từ lâu. */
 private fun peek(){
  val clip=runCatching{manager.primaryClip}.getOrNull()?:return
  if(clip.itemCount!=1 || clip.description.hasMimeType("image/*") || clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE",false)==true)return
  val time=clip.description.timestamp
  val text=clip.getItemAt(0).text?.takeIf{it.length<=16000}?.toString().orEmpty()
  if(time<=p.getLong("privateUntil",0) || text.isBlank() || text in removed || recent.any{it.text==text})return
  recent.add(0,ClipRules.clip(text,time,false)?:return)
 }
 /** Nội dung đang hiện trên thanh dán, mới nhất đứng trước. */
 val shown:List<Clip> get(){
  if(!active || privateField || SystemClock.elapsedRealtime()>=expires)return emptyList()
  val cut=p.getLong("dismissed",0)
  val saved=if(p.getBoolean("history",false) && (called || p.getBoolean("recent",true)))
   ClipStore.get(ctx).items.filter{!it.photo && it.text !in removed}.mapNotNull{ClipRules.clip(it.text,it.time,false)} else emptyList()
  return (recent+saved).filter{(called || it.time>cut) && (it.kind!=Clip.Kind.CODE || validCode(it))}
   .sortedByDescending{it.time}.distinctBy{it.text}.take(12)
 }
 /** Phần thời gian còn lại trước khi thanh tự ẩn, từ 1 về 0. */
 fun left()=((expires-SystemClock.elapsedRealtime())/period.toFloat()).coerceIn(0f,1f)
 fun validCode(c:Clip)=active && !privateField && c in recent && p.getBoolean("otp",true) &&
  InputPolicy.liveCode(c.time,System.currentTimeMillis(),p.getLong("usedOtp",0))
 private val expireCodes=object:Runnable{
  override fun run(){
   recent.removeAll{it.kind==Clip.Kind.CODE && !InputPolicy.liveCode(it.time,System.currentTimeMillis(),0)}
   scheduleCodes()
   if(active)redraw()
  }
 }
 private fun scheduleCodes(){
  handler.removeCallbacks(expireCodes)
  val first=recent.filter{it.kind==Clip.Kind.CODE}.minOfOrNull{it.time}?:return
  handler.postDelayed(expireCodes,(first+period-System.currentTimeMillis()).coerceIn(1L,period))
 }
 private val expire=Runnable{called=false;redraw()}
 private fun extend(ms:Long){
  expires=SystemClock.elapsedRealtime()+ms
  handler.removeCallbacks(expire);handler.postDelayed(expire,ms+20)
 }
 private val listener=ClipboardManager.OnPrimaryClipChangedListener{read();if(active)redraw()}
 private val prefsChanged=SharedPreferences.OnSharedPreferenceChangeListener{_,key->
  when(key){
   "history","otp","recent","photos"->{
    if(!p.getBoolean("otp",true)){recent.removeAll{it.kind==Clip.Kind.CODE};scheduleCodes()}
    listen();read();if(active)redraw()
   }
   "ttl","limit"->ClipStore.get(ctx).prune()
  }
 }
 init{p.registerOnSharedPreferenceChangeListener(prefsChanged);listen()}
 private fun listen(){
  val need=active && !privateField && (p.getBoolean("history",false) || p.getBoolean("otp",true)||p.getBoolean("recent",true))
  if(need==listening)return
  if(need)manager.addPrimaryClipChangedListener(listener) else manager.removePrimaryClipChangedListener(listener)
  listening=need
 }
 fun start(info:EditorInfo){
  if(active && privateField)stop()
  active=true
  privateField=protectedField(info) || info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING!=0
  listen();read()
 }
 fun stop(){
  if(active && privateField)p.edit().putLong("privateUntil",System.currentTimeMillis()).apply()
  active=false;called=false;listen()
 }
 fun destroy(){
  p.unregisterOnSharedPreferenceChangeListener(prefsChanged)
  if(listening)manager.removePrimaryClipChangedListener(listener)
  handler.removeCallbacks(expireCodes);handler.removeCallbacks(expire);recent.clear()
 }
 /** Đóng thanh: các nội dung này không hiện lại trên thanh nữa, lịch sử không đổi. */
 fun dismiss(){
  p.edit().putLong("dismissed",maxOf(System.currentTimeMillis(),recent.maxOfOrNull{it.time}?:0L)).apply()
  recent.clear();rest()
 }
 /** Ẩn thanh nhưng còn nhớ trong bộ nhớ, kể cả mã xác thực còn hạn, để [summon] gọi lại. */
 fun tuck(){
  p.edit().putLong("dismissed",maxOf(System.currentTimeMillis(),recent.maxOfOrNull{it.time}?:0L)).apply();rest()
 }
 fun remove(c:Clip){recent.removeAll{it.text==c.text};if(c.kind!=Clip.Kind.CODE)removed.add(c.text)}
 /** Vừa dán xong thì giữ thanh thêm một phút để dán tiếp. */
 fun used(c:Clip){
  if(c.kind==Clip.Kind.CODE){
   recent.removeAll{it.kind==Clip.Kind.CODE && it.time<=c.time}
   p.edit().putLong("usedOtp",maxOf(c.time,p.getLong("usedOtp",0))).apply()
   handler.post{if(active)redraw()}
  }else if(expires>0)extend(period)
 }
 private fun read(){
  if(!listening || !active || privateField)return
  val clip=runCatching{manager.primaryClip}.getOrNull()?:return
  if(clip.itemCount!=1 || clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE",false)==true)return
  val time=clip.description.timestamp
  val age=System.currentTimeMillis()-time
  if(time<=p.getLong("privateUntil",0) || age<0)return
  val item=clip.getItemAt(0)
  val photo=clip.description.hasMimeType("image/*")
  val text=item.text?.takeIf{it.length<=16000}?.toString().orEmpty()
  if(p.getBoolean("history",false) && !ClipRules.sensitive(text) && time>p.getLong("historySince",Long.MAX_VALUE) && time>p.getLong("lastClip",0)){
   if(photo && item.uri!=null)ClipStore.get(ctx).record("",item.uri,time)
   else if(!photo && item.uri==null)ClipStore.get(ctx).record(text,null,time)
  }
  if(!active || photo || text.isBlank() || age>=period || time<=p.getLong("dismissed",0))return
  if(time<=seen)return
  val made=ClipRules.clip(text,time,p.getBoolean("otp",true),p.getBoolean("recent",true))?:return
  if(made.kind==Clip.Kind.CODE && time<=p.getLong("usedOtp",0))return
  seen=time
  recent.removeAll{it.text==made.text};removed.remove(made.text)
  recent.add(0,made);while(recent.size>12)recent.removeAt(recent.lastIndex)
  scheduleCodes()
  extend(period-age)
 }
 companion object{
  fun protectedField(info:EditorInfo):Boolean{
   val t=info.inputType
   val v=t and TYPE_MASK_VARIATION
   return info.packageName.orEmpty().let{it=="vn.labansung" || it=="vn.labansung.preview" || it=="vn.labansung.trial" || it=="vn.labansung.dynamic"} && info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING!=0 ||
    when(t and TYPE_MASK_CLASS){
     TYPE_CLASS_NUMBER->v==TYPE_NUMBER_VARIATION_PASSWORD
     TYPE_CLASS_TEXT->v in listOf(TYPE_TEXT_VARIATION_PASSWORD,TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,TYPE_TEXT_VARIATION_WEB_PASSWORD)
     else->t==TYPE_NULL
    }
  }
 }
}
