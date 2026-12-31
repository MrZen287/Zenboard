package vn.labansung
import com.viettelex.keyboard.EmojiData
import android.inputmethodservice.InputMethodService
import android.content.*
import android.content.res.Configuration
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import android.text.InputType.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.viettelex.keyboard.*

class Board:InputMethodService(){
 private val p by lazy {prefs()}
 private fun enabled(key:String,d:Boolean=true)=p.getBoolean(key,d)
 private fun idx(key:String)=p.getInt(key,0)
 private val lex by lazy {Lexicon(assets.open("am-tiet.txt").bufferedReader().use{it.readLines()},
  assets.open("en-common.txt").bufferedReader().use{it.readLines()})}
 private val english by lazy {English(assets.open("en-common.txt").bufferedReader().use{it.readLines()})}
 private val fixes=Fixes.words
 private var skin=Skin(0,false,null,0f,.5f)
 private val haptics by lazy {Haptics(this)}
 // Từ người dùng đã bấm xóa để hoàn tác, không sửa lại nữa.
 private val rejected=hashSetOf<String>()
 private var before=""
 private var earlier=""
 private val trail=Trail()
 /** Loại ứng dụng đang gõ, một chữ cái, xem [Habits.learn]. */
 private var kind=""
 private var selection=-1
 private var systemPicker=false
 private var englishWord=false
 // Chữ dài nhất đã thấy trước khi bấm xóa trong từ đang gõ.
 private var slip=""
 private var shortcuts=mapOf<String,String>()
 private var raw=""
 /** Phần đang gõ giữ nguyên từng chữ vì không có cách gõ dấu tương ứng. */
 private var literal=false
 @Volatile private var model:WordModel?=null
 private var previous=""
 private var shown=""
 private var undo:Pair<String,String>?=null
 private var symbols=false
 private var berrySwipe=false
 /** Trang ký hiệu mở bằng cú vuốt xuống: gõ một ký hiệu xong thì tự về chữ. */
 private var quickSymbols=false
 /** Mép trên của phím nhường cho thanh kim loại, 0 ở các giao diện khác. */
 private var crown=0f
 /** Từ vừa xóa và chỗ nó từng đứng trên màn hình ([box] là con trỏ ở mép phải, [edge] là mép trái), chỉ giữ trong bộ nhớ. */
 private class Removed(val text:String,val left:String,val right:String,val box:RectF?=null,val base:Float=0f,val edge:Float=-1f)
 /** Xóa mấy từ liền nhau thì vuốt phải lấy lại từng từ một, từ mới nhất trước. */
 private val removed=ArrayDeque<Removed>()
 private val expireRemoved=Runnable{removed.clear()}
 private fun remember(r:Removed){
  removed.addLast(r);if(removed.size>8)removed.removeFirst()
  timer.removeCallbacks(expireRemoved);if(coach==null)timer.postDelayed(expireRemoved,20000)
 }
 /** Từ có thể lấy lại, chỉ khi chữ hai bên con trỏ vẫn đúng như lúc xóa. */
 private fun restorable():Removed?{
  val saved=removed.lastOrNull()?:return null
  val conn=ic?:return null
  if(conn.getSelectedText(0).isNullOrEmpty() && conn.getTextBeforeCursor(48,0)?.toString()==saved.left && conn.getTextAfterCursor(24,0)?.toString()==saved.right)return saved
  removed.clear();return null
 }
 private fun restoreWord(){
  val saved=restorable()?:return
  removed.removeLast()
  if(ic?.commitText(saved.text,1)==true){clear();resetWords();toolbar()}
 }
 // Vuốt xuống: lần đầu luôn mở trang ký hiệu thứ nhất, lần hai sang trang hai, lần ba về chữ.
 private fun changeSymbols(){
  end();horizontalDigits=false
  if(!symbols){symbols=true;symbolPage=0}
  else if(symbolPage==0)symbolPage=1 else symbols=false
  quickSymbols=symbols
  drawBoard()
  if(symbols)taught(Act.SYMBOLS)
 }
 private var shift=false
 private var locked=false
 private var lastShift=0L
 private var lastSpace=0L
 private var languageAllowed=false
 private var latin=false
 private var direct=false
 private var numeric=false
 private var emoji=false
 private var wide=false
 private var split=false
 private var dark=false
 private var more=false
 private var manualTools=false
 private var languages=false
 private val spaces=mutableListOf<KeyFace>()
 private var eraseKey:KeyFace?=null
 private var dotKey:KeyFace?=null
 private fun toggleTools(){
  if(!manualTools && !enabled("tools"))return
  languages=false
  manualTools=!manualTools
  more=false
  toolbar();showClips()
 }
 private var navInset=0
 private fun px(reference:Int)=kotlin.math.round(reference*resources.displayMetrics.density/2.7125f).toInt()
 /** Chỗ phải chừa khi bàn phím hạ sát đáy: thanh ba nút nếu có, hoặc vạch vuốt. */
 private var lowest=0
 private var lowered=false
 /** Hạ sát đáy thì ẩn hàng nút ẩn/đổi bàn phím mà Android vẽ dưới phím (từ Android 14), để phím dùng được chỗ đó. */
 private fun dock(){
  if(android.os.Build.VERSION.SDK_INT<34)return
  val low=idx("dock")==1 && !floating
  if(low==lowered)return
  lowered=low
  window?.window?.insetsController?.let{if(low)it.hide(WindowInsets.Type.captionBar()) else it.show(WindowInsets.Type.captionBar())}
 }
 /** Đáy bàn phím thuộc cửa sổ IME; tắt lớp phủ tương phản của hệ thống và đổi màu biểu tượng theo giao diện đang dùng. */
 @Suppress("DEPRECATION")
 private fun bars(dark:Boolean){
  val w=window?.window?:return
  w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
  w.navigationBarColor=0
  w.isNavigationBarContrastEnforced=false
  w.insetsController?.setSystemBarsAppearance(if(dark)0 else WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
 }
 /** Khoảng trống dưới phím khi chưa nâng. */
 private fun floor()=if(floating)dp(8) else if(idx("dock")==1)lowest else maxOf(navInset,px(if(wide)170 else 145))
 private fun safeBottom(){
  val padding=floor()+if(floating)0 else lift
  if(root.paddingBottom!=padding)root.setPadding(root.paddingLeft,0,root.paddingRight,padding)
 }
 private lateinit var root:SwipeRoot
 private var hints:HintLayer?=null
 private var fx:PressLayer?=null
 private var flight:WordFlight?=null
 private var press=0
 /** Từ gợi ý ở đâu: 0 trên phím, 1 trên thanh, 2 cả hai, -1 ẩn hết mà vẫn tự sửa. */
 private var place=0
 private var words=listOf<Clip>()
 private var shineAt=0L;private var shineX=0f
 private val sounds by lazy{KeySounds(this)}
 private var motion=true
 private lateinit var bar:LinearLayout
 private var closing:CloseEffect?=null
 private var shiftKey:TextView?=null
 private val letters=mutableListOf<KeyFace>()
 // Phím đang giữ mà chưa thành chữ. Chạm phím kế tiếp thì chốt ngay để không đảo thứ tự khi gõ hai ngón.
 private var waiting:(()->Unit)?=null
 @Volatile private var speller:Speller?=null
 /** Chỗ chạm của từ đang gõ, và của phím sắp được nhận. */
 private var touches=Touches.NONE
 private var struck:FloatArray?=null
 private var options=Options()
 // Vừa xong một từ: gợi ý từ kế tiếp dù chưa gõ chữ nào.
 private var next=false
 private lateinit var clips:ClipController
 /** Trang đang thay chỗ các phím: "" là không có, clip, edit, snip, voice. */
 private var panel=""
 private var panelOpen get()=panel.isNotEmpty()
  set(on){panel=if(on)"clip" else ""}
 private var secureField=false
 private var noLearn=false
 // Ô không muốn bị tự sửa: vẫn có dấu và gợi ý.
 private var quiet=false
 private var address=false
 private var horizontalDigits=false
 private var symbolPage=0
 /** Hàng vuốt sang trái để mở emoji: hàng số, hoặc hàng phím trên cùng khi hàng số đang ẩn. */
 private var numberRow:View?=null
 /** Trang chữ đang không có hàng số, xem [InputPolicy.noDigits]. */
 private var bare=false
 private var canSwipe=false
 private var inlineEpoch=0
 private val inlineViews=mutableListOf<View>()
 override fun onCreate(){
  super.onCreate()
  Guide.prime(p)
  if(enabled("photo",false))kotlin.concurrent.thread(name="Photo",isDaemon=true){Photo.get(this)}
  kotlin.concurrent.thread(name="WordModel",isDaemon=true){
   try { model=WordModel{assets.open(it)};lex.known("a");english.predictions("a");mainExecutor.execute{if(isInputViewShown){toolbar();refresh()}};speller=model?.let(::Speller) }
   catch(e:java.io.IOException){android.util.Log.w("Zenboard","Word data unavailable",e)}
  }
  Personal.start(this);Snips.load(this)
  EmojiPanel.prepare()
  KeyboardData.install{name->assets.open(name).use{java.nio.ByteBuffer.wrap(it.readBytes())}}
  if(!p.contains("foldGeometry")){
   val edit=p.edit().putBoolean("foldGeometry",true)
   if(idx("layout")==2)edit.putInt("layout",0)
   edit.apply()
  }
  // Người đã tự ghim nút từ trước cũng thấy nút chỉnh cỡ, trừ khi thanh đã đủ chỗ.
  if(!p.contains("sizeTool")){
   val edit=p.edit().putBoolean("sizeTool",true)
   p.getString("pinnedTools",null)?.let{old->val now=InputPolicy.pinned(old);if("size" !in now)edit.putString("pinnedTools",(now+"size").joinToString(","))}
   edit.apply()
  }
  Fold.migrate(p)
  clips=ClipController(this){showClips()}
 }
 // Sau khi gập/mở máy, Android có thể giữ cửa sổ bàn phím trong suốt. Ẩn rồi hiện lại một lần khi đã ổn định.
 private val timer=android.os.Handler(android.os.Looper.getMainLooper())
 private var healing=false
 private var host:String?=null
 private var tries=0
 private var steady=0
 // Lệnh hiện có thể bị nuốt khi ứng dụng cũng đang đổi cỡ, nên kiểm lại vài lần cho tới khi bàn phím đứng yên trên màn hình.
 private val showAgain=object:Runnable{override fun run(){
  if(!healing)return
  steady=if(tries>0 && isInputViewShown)steady+1 else 0
  if(steady>=2 || tries>=12){healing=false;confirm();return}
  if(steady==0 && currentInputStarted && (currentInputEditorInfo?.inputType?:0)!=TYPE_NULL)requestShowSelf(0)
  tries++
  timer.postDelayed(this,200L+60*tries)
 }}
 private val heal=Runnable{
  if(isInputViewShown && currentInputStarted){healing=true;tries=0;steady=0;host=currentInputEditorInfo?.packageName;requestHideSelf(0);timer.postDelayed(showAgain,140)}
 }
 private fun stopHealing(){healing=false;timer.removeCallbacks(heal);timer.removeCallbacks(showAgain);timer.removeCallbacks(check);unwatch()}
 // Cửa sổ cao hết màn (đang chỉnh cỡ, bàn phím nổi) có thể vẫn trong suốt nếu ẩn hiện lại trước khi Android đổi màn xong,
 // trong khi isInputViewShown vẫn đúng. Từ Android 15 hỏi được bàn phím có thật sự lên hình không, chưa thì chữa lại.
 private var seen=false
 private var rounds=0
 private var until=0L
 private var watcher:java.util.function.Consumer<Boolean>?=null
 private fun watch(){
  seen=false;rounds=0;until=android.os.SystemClock.uptimeMillis()+5000
  if(android.os.Build.VERSION.SDK_INT<35)return
  val token=window?.window?.decorView?.windowToken?:return
  val on=java.util.function.Consumer<Boolean>{seen=it}
  runCatching{
   getSystemService(WindowManager::class.java).registerTrustedPresentationListener(token,android.window.TrustedPresentationThresholds(.5f,.1f,100),mainExecutor,on)
   watcher=on
  }
 }
 private fun unwatch(){
  val on=watcher?:return
  watcher=null
  if(android.os.Build.VERSION.SDK_INT>=35)runCatching{getSystemService(WindowManager::class.java).unregisterTrustedPresentationListener(on)}
 }
 private fun confirm(){
  if(watcher==null)return
  timer.removeCallbacks(check)
  if(!isInputViewShown || rounds>=5 || seen && android.os.SystemClock.uptimeMillis()>until){unwatch();return}
  // Đang hiện cũng chưa chắc: Android có thể làm trong suốt lúc đổi màn xong, nên xem thêm vài giây.
  if(seen)timer.postDelayed(check,300) else{rounds++;timer.postDelayed(heal,150L*rounds)}
 }
 private val check=Runnable{confirm()}
 override fun onConfigurationChanged(newConfig:Configuration){
  val visible=isInputViewShown || healing
  super.onConfigurationChanged(newConfig)
  stopHealing()
  if(visible){watch();timer.postDelayed(heal,420)}
 }
 override fun onDestroy(){stopTranslation();sounds.close();tintHost=null;stopHealing();timer.removeCallbacks(backToWords);thinker.shutdown();marker.shutdown();clips.destroy();super.onDestroy()}
 override fun onFinishInputView(finishingInput:Boolean){
  stopTranslation()
  resetAlm()
  closing?.clear();stopSizing(false);stopCoach()
  voiceEnd();settleNow();shut=false;genie?.cancel();genie=null;veil?.drop()
  cancelErase();clearDust();FixBurst.clear();flight?.clear();waiting=null
  // Android đã chốt chữ đang gõ khi ẩn bàn phím, giữ lại sẽ gõ lặp.
  if(raw.isNotEmpty()){ic?.finishComposingText();clear()}
  val had=panelOpen;panelOpen=false
  clips.stop();Personal.flush();saveTouch()
  if(::bar.isInitialized)bar.removeAllViews()
  clipBar?.drop()
  if(::root.isInitialized && had)root.removeAllViews()
  inlineEpoch++;inlineViews.clear()
  super.onFinishInputView(finishingInput)
 }
 override fun onCreateInlineSuggestionsRequest(uiExtras:android.os.Bundle):InlineSuggestionsRequest?{
  if(!enabled("inline") || currentInputEditorInfo?.packageName==packageName)return null
  val spec=android.widget.inline.InlinePresentationSpec.Builder(android.util.Size(dp(44),dp(32)),
   android.util.Size(dp(260),dp(40)))
   .setStyle(androidx.autofill.inline.UiVersions.newStylesBuilder()
    .addStyle(androidx.autofill.inline.v1.InlineSuggestionUi.newStyleBuilder().build()).build()).build()
  return InlineSuggestionsRequest.Builder(listOf(spec)).setMaxSuggestionCount(4).build()
 }
 override fun onInlineSuggestionsResponse(response:InlineSuggestionsResponse):Boolean{
  val epoch=++inlineEpoch
  inlineViews.clear()
  toolbar()
  if(!enabled("inline") || currentInputEditorInfo?.packageName==packageName)return false
  for(s in response.inlineSuggestions.take(4)){
   s.inflate(this,android.util.Size(-2,-2),mainExecutor){view->
    if(view!=null && epoch==inlineEpoch){inlineViews.add(view);toolbar()}
   }
  }
  return true
 }
 private fun pasteEntry(e:Entry,item:View){
  settleNow()
  val at=IntArray(2);item.getLocationOnScreen(at)
  val box=RectF(at[0].toFloat(),at[1].toFloat(),(at[0]+item.width).toFloat(),(at[1]+item.height).toFloat())
  pour(box,if(e.photo)"" else e.text,{runCatching{Bitmap.createBitmap(item.width,item.height,Bitmap.Config.ARGB_8888).also{item.draw(Canvas(it))}}.getOrNull()}){pasteNow(e)}
 }
 private fun pasteNow(e:Entry){
  val conn=ic?:return
  val pasted=if(!e.photo)conn.commitText(e.text,1) else {
   val accepts=currentInputEditorInfo?.contentMimeTypes?.any{ClipDescription.compareMimeTypes("image/png",it)}==true
   accepts && runCatching{
    val uri=android.net.Uri.parse("content://$packageName.images/"+e.id)
    val content=InputContentInfo(uri,ClipDescription("Zenboard",arrayOf("image/png")),null)
    conn.commitContent(content,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null)
   }.getOrDefault(false)
  }
  // Đóng bảng làm bàn phím đổi chiều cao, nên chờ hình bay xong.
  if(pasted){if(genie?.live==true)shut=true else{panelOpen=false;drawBoard()}}
  else Toast.makeText(this,"Ô nhập không hỗ trợ nội dung này",Toast.LENGTH_SHORT).show()
 }
 /** Việc đang chờ hiệu ứng. Bấm phím nào hay đóng ô nhập thì làm ngay, chữ không bao giờ tới sau phím mới. */
 private var pending:(()->Unit)?=null
 private var aimed:((RectF?)->Unit)?=null
 private var genie:Genie?=null
 private var shut=false
 private val late=Runnable{settleNow()}
 private fun dropPending(){pending=null;aimed=null;timer.removeCallbacks(late)}
 private fun settleNow(){val job=pending;dropPending();job?.invoke()}
 private fun defer(ms:Long,job:()->Unit){settleNow();pending=job;timer.postDelayed(late,ms)}
 /** Khung ô nhập trên màn hình nếu ứng dụng có báo (từ Android 13). */
 private var aimedField:RectF?=null
 /** Giữa đoạn [text] khi nó đã nằm trong ô, tính từ con trỏ [caret]. Hình ảnh thì vào chính con trỏ. */
 private fun landing(text:String,caret:RectF,from:RectF):RectF{
  if(text.isBlank())return caret
  val field=aimedField?.takeIf{it.width()>dp(40) && it.left<=caret.left+dp(4) && it.right>=caret.left-dp(4) && it.top<=caret.centerY() && it.bottom>=caret.centerY()}
  val side=dp(16).toFloat()
  val left=field?.left?:minOf(side,caret.left);val right=field?.right?:(resources.displayMetrics.widthPixels-side)
  val type=currentInputEditorInfo?.inputType?:0
  val wrap=type and TYPE_MASK_CLASS!=TYPE_CLASS_TEXT || type and (TYPE_TEXT_FLAG_MULTI_LINE or TYPE_TEXT_FLAG_IME_MULTI_LINE)!=0
  val pen=android.graphics.Paint().apply{textSize=caret.height()*.76f}
  val widths=text.trimEnd().lineSequence().take(60).map{pen.measureText(it)}.toList()
  val (x,y)=PasteSpot.middle(caret.left,caret.top,caret.height(),widths,left,right,minOf(field?.bottom?:from.top,from.top),wrap)
  val at=x.coerceIn(left,maxOf(left,right));val half=caret.height()/2
  return RectF(at,y-half,at+1,y+half)
 }
 /** Hút [picture] từ [box] vào giữa chỗ [text] sẽ nằm rồi mới dán. Không biết con trỏ ở đâu thì dán ngay. */
 private fun pour(box:RectF?,text:String,picture:()->Bitmap?,paste:()->Unit){
  val conn=ic
  if(box==null || conn==null || !motion || secureField || !android.animation.ValueAnimator.areAnimatorsEnabled()){paste();return}
  genie?.cancel();genie=null
  defer(100,paste)
  aimed={cursor->
   aimed=null
   val host=window?.window?.decorView as? ViewGroup
   if(pending===paste){
    val image=if(host!=null && cursor!=null && seen(cursor,host))picture() else null
    var made:Genie?=null
    if(image!=null)made=Genie(host!!,image,box,landing(text,RectF(cursor!!),box),if(dark)0xff8fb8ff.toInt() else 0xff4f86f7.toInt(),{if(pending===paste)settleNow()}){
     if(genie===made)genie=null
     if(shut){shut=false;if(panelOpen){panelOpen=false;drawBoard()}}
    }
    if(made?.open()==true){genie=made;timer.removeCallbacks(late);timer.postDelayed(late,made.limit)}
    else settleNow()
   }
  }
  aimedField=null
  val now=InputConnection.CURSOR_UPDATE_IMMEDIATE
  // Hỏi thêm khung ô nhập; ứng dụng không hiểu thì chỉ hỏi con trỏ như cũ.
  val rich=android.os.Build.VERSION.SDK_INT>=33 && conn.requestCursorUpdates(now or InputConnection.CURSOR_UPDATE_FILTER_INSERTION_MARKER or InputConnection.CURSOR_UPDATE_FILTER_EDITOR_BOUNDS)
  if(!rich && !conn.requestCursorUpdates(now))aimed?.invoke(null)
 }
 private fun seen(box:RectF,host:ViewGroup):Boolean{
  val at=IntArray(2);host.getLocationOnScreen(at)
  return box.top>=0 && box.left>=0 && box.height() in 1f..dp(120).toFloat() && box.bottom<at[1]+host.height
 }
 private val ic get()=currentInputConnection
 override fun onEvaluateFullscreenMode()=false
 override fun onCreateInputView():View{
  lowered=false;sizer=null;hold=-1;stopCoach()
  root=SwipeRoot(this,{_,y->
   val row=numberRow
   canSwipe=translation==null && !numeric && !direct && !secureField && !panelOpen && (emoji || row!=null && y>=row.top && y<row.bottom)
   canSwipe
  },{left->canSwipe && left!=emoji},{left->end();emoji=left;symbols=false;drawBoard();if(coach!=null)timer.postDelayed({if(emoji==left)taught(if(left)Act.EMOJI else Act.LETTERS)},450)}).apply{orientation=LinearLayout.VERTICAL}
  hints=HintLayer(root);fx=PressLayer(root);veil=KeyFade(root).also{it.hints=hints}
  root.setOnApplyWindowInsetsListener{_,insets->
   navInset=insets.getInsets(WindowInsets.Type.navigationBars()).bottom
   val buttons=insets.getInsets(WindowInsets.Type.tappableElement()).bottom
   val strip=insets.getInsets(WindowInsets.Type.captionBar()).bottom
   lowest=when{
    buttons>0->maxOf(buttons,navInset)
    // Máy vẫn vẽ hàng nút dưới bàn phím thì không đè lên.
    strip>0 || android.os.Build.VERSION.SDK_INT<34->maxOf(strip,navInset)
    else->minOf(navInset,dp(16)).coerceAtLeast(dp(4))
   }
   safeBottom()
   insets
  }
  clipBar=ClipBar(this,{c->
   // Vừa gõ thêm mà gợi ý mới chưa tới thì từ trên thanh là của chữ cũ, không dùng.
   if(c.kind==Clip.Kind.WORD){if(fresh)pick(c.text);return@ClipBar true}
   if(c.kind==Clip.Kind.ICON){if(fresh || place<=0 || stay)addIcon(c.text);return@ClipBar true}
   if(c.kind==Clip.Kind.TONE){mark(false);return@ClipBar true}
   if(c.kind==Clip.Kind.ADDRESS){tails.firstOrNull{it.label==c.label && it.add==c.text}?.let(::putTail);return@ClipBar true}
   if(c.kind==Clip.Kind.CODE && !clips.validCode(c)){showClips();return@ClipBar false}
   settleNow();end()
   if(ic==null)return@ClipBar false
   if(c===samplePhone)return@ClipBar false
   if(c===sampleClip){pour(clipBar?.spot(c),c.text,{clipBar?.picture(c)}){if(ic?.commitText(c.text+" ",1)==true)taught(Act.PASTE)};return@ClipBar true}
   pour(clipBar?.spot(c),c.text,{clipBar?.picture(c)}){if(ic?.commitText(c.text,1)==true){clips.used(c);lastSpace=0}}
   true
  },{if(it!==samplePhone && it!==sampleClip)clips.remove(it);if(clips.shown.isEmpty()){clips.dismiss();showClips()}},::startTranslation,::tuckClips,{c->
   settleNow();end();clipBar?.let{buzz(it,Haptics.Event.KEY)}
   if(c===samplePhone){Toast.makeText(this,"Đúng rồi. Số thật thì chạm là gọi luôn",Toast.LENGTH_SHORT).show();taught(Act.CALL);return@ClipBar}
   if(c.kind==Clip.Kind.PHONE)Reach.call(this,c.text) else Reach.mail(this,c.text)
  },::canTranslate,{shell?.requestLayout()},{if(coach==null)action("▣")})
  bar=LinearLayout(this).apply{gravity=Gravity.CENTER;visibility=View.GONE}
  val shelf=FrameLayout(this).apply{
   closing=CloseEffect(this)
   addView(clipBar,FrameLayout.LayoutParams(-1,-2))
   addView(bar,FrameLayout.LayoutParams(-1,dp(46),Gravity.BOTTOM))
  }
  case=LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL;clipChildren=false
   addView(shelf,LinearLayout.LayoutParams(-1,-2));addView(root,LinearLayout.LayoutParams(-1,-2))
  }
  shell=FrameLayout(this).apply{
   addView(case,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
   addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->if(floating && !dragging)land();sizer?.sync()}
   clipChildren=false
  }
  case!!.setWillNotDraw(false)
  flight=WordFlight(case!!);hints?.flight=flight
  drawBoard()
  return shell!!
 }
 private var clipBar:ClipBar?=null
 override fun onWindowShown(){super.onWindowShown();inviteOff=false;showClips();syncCoach()}
 // ----- Hướng dẫn ngay trên bàn phím, chỉ chạy ở ô gõ thử của Cài đặt. -----
 private var coach:Coach?=null
 private val sampleClip by lazy{Clip("Chào mừng tới Zenboard","Chào mừng tới Zenboard",Clip.Kind.TEXT,1L)}
 private val samplePhone by lazy{Clip("0900000000","0900 000 000",Clip.Kind.PHONE,1L)}
 /** Thẻ mời tập sau khi cài bản mới. Gõ chữ thì thẻ nhường chỗ, lần mở bàn phím sau mới mời lại. */
 private var invite:View?=null
 private var inviteOff=false
 private fun dropInvite(){val v=invite?:return;invite=null;inviteOff=true;(v.parent as? ViewGroup)?.removeView(v);shell?.requestLayout()}
 private fun syncInvite(){
  val box=case?:return;val info=currentInputEditorInfo
  val now=CoachPlan.version(this)*10
  val seen=(p.getInt(CoachPlan.ASKED,0)-now).coerceIn(0,9)
  val want=info!=null && info.packageName!=packageName && languageAllowed && !secureField && !numeric && isInputViewShown && !floating && sizer==null && CoachPlan.due(this)
  if(!want){if(invite!=null){dropInvite();inviteOff=false};return}
  if(invite?.parent===box || inviteOff || raw.isNotEmpty() || seen>=CoachPlan.MOST)return
  invite?.let{(it.parent as? ViewGroup)?.removeView(it)}
  p.edit().putInt(CoachPlan.ASKED,now+seen+1).apply()
  val made=invite(this,dark,{dropInvite();startActivity(Intent(this,Settings::class.java).putExtra("coach",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))}){
   p.edit().putInt(CoachPlan.KEY,CoachPlan.version(this)).putInt(CoachPlan.STEP,0).apply();dropInvite()
  }
  invite=made
  box.addView(made,1,LinearLayout.LayoutParams(-1,-2))
 }
 /** Đã vuốt gọi thanh dán mẫu trong bước hướng dẫn. */
 private var sampleUp=false
 private fun stopCoach(){coach?.drop();coach=null;sampleUp=false}
 private fun syncCoach(){
  val box=case
  val info=currentInputEditorInfo
  val due=box!=null && info?.packageName==packageName && info.privateImeOptions==CoachPlan.TAG && CoachPlan.due(this) &&
   languageAllowed && !secureField && !numeric && isInputViewShown
  if(!due){if(coach!=null){stopCoach();showClips()};syncInvite();return}
  dropInvite()
  if(coach!=null && coach?.view?.parent===box)return
  stopCoach()
  if(symbols || emoji || panelOpen){symbols=false;emoji=false;panelOpen=false;drawBoard()}
  val steps=CoachPlan.steps(berrySwipe,enabled("spell") && place==0,numberRow==null || bare,enabled("calc"))
  val made=Coach(box!!,dark,steps,p.getInt(CoachPlan.STEP,0),motion && android.animation.ValueAnimator.areAnimatorsEnabled(),::coachSpot,::coachEnter,
   {p.edit().putInt(CoachPlan.STEP,it).apply();mainExecutor.execute{showClips()}}){
   coach=null;sampleUp=false
   p.edit().putInt(CoachPlan.KEY,CoachPlan.version(this)).putInt(CoachPlan.STEP,0).apply()
   coachText("");if(symbols || emoji){symbols=false;emoji=false;drawBoard()}
   showClips();shell?.requestLayout()
  }
  coach=made
  box.addView(made.view,1,LinearLayout.LayoutParams(-1,made.tall))
 }
 /** Chỗ đặt ngón tay mẫu, tính trong [case]. */
 private fun coachSpot(d:Drill):PointF?{
  val box=case?:return null
  if(d.act==Act.PASTE || d.act==Act.CLIPS && sampleUp){
   val r=clipBar?.spot(sampleClip)?:return null
   box.getLocationOnScreen(corner)
   return PointF(r.centerX()-corner[0],r.centerY()-corner[1])
  }
  if(d.act==Act.CALL){
   val r=clipBar?.spot(samplePhone)?:return null
   box.getLocationOnScreen(corner)
   return PointF(r.left+dp(17)-corner[0],r.centerY()-corner[1])
  }
  fun key(c:String)=letters.firstOrNull{it.tag?.toString()==c}
  val at:View=when(d.act){
   Act.ERASE->key("k");Act.RESTORE->key("s");Act.DRAG->eraseKey;Act.CURSOR->spaces.firstOrNull();Act.SYMBOLS->key("t")
   Act.HINT->letters.firstOrNull{it.prediction.isNotEmpty() && it.top>=0}
   Act.EMOJI->if(numberRow!=null)numberRow?.let{(it as? ViewGroup)?.getChildAt(it.childCount-2)} else dotKey
   Act.LETTERS->root
   Act.CLIPS->(numberRow as? ViewGroup)?.getChildAt(4)
   Act.MATH->if(total.isNotEmpty())bar.getChildAt(0) else (numberRow as? ViewGroup)?.getChildAt(4)
   else->null
  }?.takeIf{it.isAttachedToWindow && it.width>0}?:return null
  val r=android.graphics.Rect();at.getDrawingRect(r)
  runCatching{box.offsetDescendantRectToMyCoords(at,r)}.onFailure{return null}
  return if(d.act==Act.LETTERS)PointF(r.left+r.width()*.25f,r.centerY().toFloat()) else PointF(r.exactCenterX(),r.exactCenterY())
 }
 /** Đặt sẵn chữ trong ô gõ thử cho bước mới. */
 private fun coachText(text:String){
  val conn=ic?:return
  settleNow();clear();removed.clear();resetWords()
  conn.beginBatchEdit()
  conn.finishComposingText();conn.deleteSurroundingText(4000,4000);if(text.isNotEmpty())conn.commitText(text,1)
  conn.endBatchEdit()
  for(w in text.trim().split(' '))if(w.isNotEmpty())pushWord(w.lowercase())
  shift=text.isEmpty();updateCase()
 }
 private fun coachEnter(d:Drill){
  if(d.act!=Act.LETTERS && (emoji || symbols)){emoji=false;symbols=false;drawBoard()}
  if(d.act==Act.LETTERS && !emoji){root.turn(true);return}
  val now=ic?.getTextBeforeCursor(200,0)?.toString().orEmpty()
  when(d.act){
   Act.RESTORE->if(restorable()==null){coachText(d.text);eraseWords(1,true)}
   Act.LETTERS->Unit
   Act.MATH->{calm();coachText(d.text);shift=false;updateCase();count()}
   else->if(now!=d.text)coachText(d.text)
  }
  // Như vừa gõ xong dấu cách, để từ kế tiếp hiện sẵn trên phím.
  next=d.act==Act.HINT
  showClips();toolbar()
 }
 private fun taught(a:Act){coach?.did(a)}
 private var shell:FrameLayout?=null
 private var case:LinearLayout?=null
 /** Bàn phím nổi: khung nhỏ kéo đi được, ứng dụng dùng trọn màn hình. */
 private var floating=false
 private val curve=object:ViewOutlineProvider(){override fun getOutline(v:View,o:android.graphics.Outline){o.setRoundRect(0,0,v.width,v.height,dp(20).toFloat())}}
 private fun frame(){
  val box=case?:return;val out=shell?:return
  val screen=resources.displayMetrics
  // Lúc chỉnh cỡ cửa sổ cao sẵn hết màn hình, để kéo không phải đổi cỡ cửa sổ từng khung hình.
  out.minimumHeight=if(floating || sizer!=null)getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.height() else 0
  box.layoutParams=if(floating)FrameLayout.LayoutParams(minOf(dp(392),(screen.widthPixels*.92f).toInt()),-2,Gravity.TOP or Gravity.LEFT) else FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM)
  root.clipToOutline=floating;root.outlineProvider=if(floating)curve else ViewOutlineProvider.BACKGROUND
  root.elevation=if(floating)dp(10).toFloat() else 0f
  if(floating)land() else{box.translationX=0f;box.translationY=0f}
 }
 /** Đặt khung nổi vào chỗ đã nhớ, luôn nằm trọn trong màn hình. */
 private fun land(){
  val box=case?:return;val out=shell?:return
  if(box.width==0 || out.height==0)return
  val sky=(clipBar?.height?:0)
  val freeX=(out.width-box.width).coerceAtLeast(0).toFloat()
  val low=-sky+dp(36).toFloat();val high=maxOf(low,out.height-box.height-maxOf(navInset,dp(14)).toFloat())
  box.translationX=freeX*p.getFloat("floatX",.5f);box.translationY=low+(high-low)*p.getFloat("floatY",.86f)
 }
 private var dragging=false
 private fun drag(dx:Float,dy:Float,end:Boolean){
  dragging=!end
  val box=case?:return;val out=shell?:return
  val sky=(clipBar?.height?:0)
  val freeX=(out.width-box.width).coerceAtLeast(0).toFloat()
  val low=-sky+dp(36).toFloat();val high=maxOf(low,out.height-box.height-maxOf(navInset,dp(14)).toFloat())
  box.translationX=(box.translationX+dx).coerceIn(0f,freeX);box.translationY=(box.translationY+dy).coerceIn(low,high)
  if(end){
   p.edit().putFloat("floatX",if(freeX>0)box.translationX/freeX else .5f).putFloat("floatY",if(high>low)(box.translationY-low)/(high-low) else 1f).apply()
   out.requestLayout()
  }
 }
 private fun float(on:Boolean){dropInvite();end();p.edit().putBoolean("float",on).apply();drawBoard();showClips()}

 // ----- Chỉnh cỡ bằng tay, xem [Sizes] và [Resizer] -----
 private var sizer:Resizer?=null
 /** Cỡ đang dùng: chiều cao một hàng, khoảng nâng khỏi đáy (điểm ảnh) và các mép dọc. */
 private var rowSize=0
 private var lift=0
 private var sides=intArrayOf(0,Sizes.FULL)
 /** Hàng phím và phần cao thêm hay thấp bớt của nó so với [rowSize]. */
 private class Line(val view:LinearLayout,val extra:Int){
  /** Các ô của hàng khi chia đôi: ô, thuộc nửa phải không, rộng mấy phím. Null là khoảng trống mép trái, giữa, mép phải. */
  val cells=ArrayList<Triple<View,Boolean,Float>>()
  val voids=ArrayList<View>()
 }
 private val lines=ArrayList<Line>()
 /** Chỗ ứng dụng đang nhường, giữ nguyên trong lúc ngón tay còn kéo để ứng dụng không phải vẽ lại liên tục. */
 private var hold=-1
 private var scopePackage=""
 private var scopeId=""
 private fun appScope():String{
  if(noLearn || secureField)return ""
  val pkg=currentInputEditorInfo?.packageName?.takeIf{it.isNotBlank()}?:return ""
  if(scopePackage!=pkg){scopePackage=pkg;scopeId=InputPolicy.appId("",pkg)}
  return scopeId
 }
 private fun sizeKey(key:String):String{
  val scope=appScope()
  return if(scope.isNotEmpty() && enabled("layoutByApp",false))"app.$scope.$key" else key
 }
 private fun screenTag()=Sizes.screen(wide,floating,resources.configuration.screenHeightDp)
 /** Chia lại bề rộng một hàng theo [sides], hai nửa rộng khác nhau được. */
 private fun spread(row:Line){
  if(row.voids.size!=3 || sides.size!=4)return
  val units=floatArrayOf((sides[1]-sides[0])/5f,(sides[3]-sides[2])/5f)
  fun weigh(v:View,w:Float){(v.layoutParams as LinearLayout.LayoutParams).weight=w}
  var used=0f
  for((v,right,n) in row.cells){val w=n*units[if(right)1 else 0];used+=w;weigh(v,w)}
  val rim=(Sizes.FULL-sides[3]).toFloat()
  weigh(row.voids[0],sides[0].toFloat());weigh(row.voids[2],rim)
  weigh(row.voids[1],(Sizes.FULL-sides[0]-rim-used).coerceAtLeast(1f))
  row.view.requestLayout()
 }
 /** Phần cao nhất dành cho phím và khoảng nâng. */
 private fun room()=(resources.configuration.screenHeightDp*Sizes.ROOM*resources.displayMetrics.density).toInt()-floor()
 private fun keysTall()=lines.sumOf{rowSize+it.extra}+px(if(wide)7 else 4)+if(floating)dp(30) else 0
 private fun resizeKeys(){
  if(secureField)return
  if(sizer!=null){stopSizing(true);return}
  dropInvite()
  end();symbols=false;symbolPage=0;emoji=false;panel="";next=false
  flight?.clear();FixBurst.clear()
  sizer=Resizer(this,dark,handles).button("Mặc định","Về cỡ và vị trí mặc định của màn này",false){
   val s=listOf(screenTag())
   if(!enabled("layoutByApp",false) || appScope().isEmpty())Sizes.forget(p,Sizes.ROW,Sizes.LIFT,Sizes.EDGE,on=s)
   else p.edit().remove(sizeKey(if(wide)"layoutOpen" else "layoutClosed")).remove(sizeKey(Sizes.ROW+s.first())).remove(sizeKey(Sizes.LIFT+s.first()))
    .remove(sizeKey(Sizes.edgeKey(s.first(),true))).remove(sizeKey(Sizes.edgeKey(s.first(),false))).apply()
   drawBoard()
  }.button("Xong","Xong, trở lại gõ phím",true){stopSizing(true)}
  if(!floating && enabled("layoutByApp",false) && appScope().isNotEmpty()){
   val mode=if(wide)"layoutOpen" else "layoutClosed"
   val key=sizeKey(mode)
   sizer?.button("Kiểu","Đổi bố cục riêng ứng dụng này",false){
    val value=(p.getInt(key,idx(mode))+1)%4
    p.edit().putInt(key,value).apply()
    Toast.makeText(this,(if(wide)Fold.OPEN else Fold.CLOSED)[value],Toast.LENGTH_SHORT).show()
    drawBoard()
   }
  }
  drawBoard()
  shell?.addView(sizer,FrameLayout.LayoutParams(-1,-1))
 }
 private fun stopSizing(redraw:Boolean){
  val view=sizer?:return
  sizer=null;hold=-1;dragging=false
  shell?.removeView(view)
  if(redraw)drawBoard() else if(::root.isInitialized)frame()
 }
 private val handles=object:Resizer.Host{
  private var row0=0;private var lift0=0;private var sides0=IntArray(0)
  private var lastX=0f;private var lastY=0f
  private var part=Resizer.NONE
  override val halves get()=split
  override fun area(out:RectF):Boolean{
   val box=case?:return false
   if(root.height==0)return false
   val x=box.left+box.translationX+root.left;val y=box.top+box.translationY+root.top
   out.set(x,y,x+root.width,y+root.height-root.paddingBottom)
   return true
  }
  override fun edges():FloatArray{
   if(floating || numeric)return FloatArray(0)
   val x=(case?.left?:0)+root.left
   return FloatArray(sides.size){x+sides[it]*root.width.toFloat()/Sizes.FULL}
  }
  override fun grab(v:View){
   row0=rowSize;lift0=lift;sides0=sides.copyOf();lastX=0f;lastY=0f;part=Resizer.NONE
   if(!floating)hold=(shell?.height?:0)-roof()
   buzz(v,Haptics.Event.KEY)
  }
  override fun pull(part:Int,dx:Float,dy:Float){
   this.part=part
   when(part){
    Resizer.TOP->tall(dy)
    Resizer.BODY->if(floating){drag(dx-lastX,dy-lastY,false);lastX=dx;lastY=dy;sizer?.sync()} else{
     lift=(lift0-dy.toInt()).coerceIn(0,maxOf(0,room()-keysTall()));safeBottom()
    }
    Resizer.LEFT->shape(listOf(0,1),dx)
    Resizer.RIGHT->shape(listOf(2,3),dx)
    else->shape(listOf(part-Resizer.EDGE),dx)
   }
  }
  private fun tall(dy:Float){
   if(lines.isEmpty())return
   val tall=resources.configuration.screenHeightDp
   val rest=keysTall()-rowSize*lines.size
   val high=minOf(dp(Sizes.highest(tall)),(room()-rest-if(floating)0 else lift)/lines.size)
   val low=dp(Sizes.lowest(tall))
   val old=rowSize
   rowSize=(row0-dy/lines.size).toInt().coerceIn(low,maxOf(low,high))
   if(old==rowSize)return
   for(l in lines)l.view.layoutParams=l.view.layoutParams.apply{height=rowSize+l.extra}
  }
  private fun shape(which:List<Int>,dx:Float){
   if(root.width==0 || which.any{it !in sides0.indices})return
   sides=Sizes.move(sides0,which,(dx*Sizes.FULL/root.width).toInt())
   if(!wide && sides.size==2 && sides[1]-sides[0]<7500){
    if(which.first()==0)sides[0]=sides[1]-7500 else sides[1]=sides[0]+7500
   }
   if(split)lines.forEach(::spread)
   else root.setPadding(sides[0]*root.width/Sizes.FULL,0,(Sizes.FULL-sides[1])*root.width/Sizes.FULL,root.paddingBottom)
   sizer?.sync()
  }
  override fun release(){
   hold=-1
   val s=screenTag();val d=resources.displayMetrics.density
   when(part){
    Resizer.NONE->{shell?.requestLayout();return}
    Resizer.TOP->p.edit().putInt(sizeKey(Sizes.ROW+s),Math.round(rowSize*10/d)).apply()
    Resizer.BODY->if(floating)drag(0f,0f,true) else p.edit().putInt(sizeKey(Sizes.LIFT+s),Math.round(lift/d)).apply()
    else->p.edit().putString(sizeKey(Sizes.edgeKey(s,split)),Sizes.pack(sides)).apply()
   }
   drawBoard()
  }
 }
 private val backToWords=Runnable{showClips()}
 private var translation:OfflineTranslation?=null
 private var translated=""
 private var translationStart=-1
 private var sourceView:TranslationLine?=null
 private var prefix=""
 private var suffix=""
 private var knownField=false
 private var savedDraft:TranslationDraft?=null
 private var savedField:String?=null
 private var savedStart=0
 private var savedOutput=""
 private var savedPair:Pair<String,String>?=null
 private var flipped=false
 private var closingLanguage=false
 private var menu:PopupMenu?=null
 private var editorClick=false
 private var sent=false
 private var erasingUpper=false
 private var languageBadge:TextView?=null
 private val observeEditor=Runnable{syncEditor()}
 private fun canTranslate()=enabled("translate") && !secureField && !numeric && !emoji && coach==null &&
  (currentInputEditorInfo?.inputType?:0) and TYPE_MASK_CLASS==TYPE_CLASS_TEXT
 private fun stopTranslation(){
  timer.removeCallbacks(observeEditor);menu?.dismiss();menu=null
  translation?.close();translation=null;sourceView=null;translated="";translationStart=-1
  knownField=false;prefix="";suffix="";savedDraft=null;savedField=null;savedOutput="";savedPair=null
  languageBadge=null;editorClick=false;closingLanguage=false;sent=false;erasingUpper=false
 }
 private fun leaveTranslation(){
  val job=translation?:return
  val old=translated;val start=translationStart
  val snapshot=if(knownField)prefix+old+suffix else null
  stopTranslation()
  savedField=snapshot;savedStart=start;savedOutput=old;savedDraft=job.draft;savedPair=job.from to job.to
  resetAlm();toolbar();showClips()
 }
 private fun flipBadge(v:TextView,closing:Boolean,complete:()->Unit={}){
  if(!motion || !android.animation.ValueAnimator.areAnimatorsEnabled()){complete();return}
  val icon=getDrawable(R.drawable.g_translate)?.mutate()?.apply{
   setTint(skin.ink);setBounds(0,0,dp(20),dp(20))
  }
  val label=v.text
  fun face(showIcon:Boolean){
   v.text=if(showIcon)"" else label
   v.setCompoundDrawables(if(showIcon)icon else null,null,null,null)
   v.setPadding(if(showIcon)dp(22) else 0,0,0,0)
  }
  v.cameraDistance=8000f*resources.displayMetrics.density
  face(!closing)
  val sign=if(closing)-1f else 1f
  v.animate().rotationX(90f*sign).setDuration(115).withEndAction{
   face(closing);v.rotationX=-90f*sign
   v.animate().rotationX(0f).setDuration(135).withEndAction{complete()}.start()
  }.start()
 }
 private fun startTranslation(){
  if(!canTranslate())return
  settleNow();end()
  val conn=ic?:return
  val info=conn.getExtractedText(ExtractedTextRequest(),0)
  val full=info?.takeIf{it.startOffset==0 && it.partialStartOffset<0}?.text?.toString()
  val resume=full!=null && full==savedField && savedDraft!=null
  val start=if(resume)savedStart else if(info!=null && info.selectionStart==info.selectionEnd)info.startOffset+info.selectionStart else if(info==null)selection else -1
  if(start<0 || full!=null && start>full.length){Toast.makeText(this,"Đặt con trỏ vào vị trí cần dịch",0).show();return}
  val prior=if(resume)savedDraft else null
  val previousPair=savedPair
  val output=if(resume)savedOutput else ""
  stopTranslation()
  translated=output;translationStart=start
  knownField=full!=null
  if(full!=null){prefix=full.take(start);suffix=full.drop(start+output.length)}
  manualTools=false;more=false;languages=false;clipBar?.drop()
  val from=p.getString("translateFrom","vi")!!
  val to=p.getString("translateTo","en")!!
  val job=OfflineTranslation(from,to,::refreshTranslation,::deliverTranslation)
  if(prior!=null)job.restore(prior,previousPair!=(from to to))
  translation=job;flipped=true;toolbar();job.start()
 }
 private fun refreshTranslation(){
  val job=translation?:return
  suggest()
  sourceView?.update()
  if(job.upper)hints?.show(emptyList())
 }
 private fun changePair(from:String,to:String){
  val old=translation?:return
  if(from==to || old.from==from && old.to==to)return
  settleNow()
  val badge=languageBadge
  fun swap(){
   if(translation!==old)return
   old.close()
   p.edit().putString("translateFrom",from).putString("translateTo",to).apply()
   val job=OfflineTranslation(from,to,::refreshTranslation,::deliverTranslation)
   job.restore(old.draft,newPair=true)
   translation=job;toolbar();job.start()
   languageBadge?.let{v->if(motion){v.rotationY=-90f;v.animate().rotationY(0f).setDuration(135).start()}}
  }
  if(motion && badge!=null)badge.animate().rotationY(90f).setDuration(115).withEndAction{swap()}.start() else swap()
 }
 private fun installedLanguages(anchor:View,job:OfflineTranslation){
  LanguagePacks.installed().addOnCompleteListener{task->
   if(!anchor.isAttachedToWindow || translation!==job)return@addOnCompleteListener
   val local=if(task.isSuccessful)task.result.map{it.language}.toSet()+"en" else setOf("en")
   val picker=PopupMenu(this,anchor)
   for(code in LanguagePacks.codes.filter{it in local}){
    if(code!=job.from)picker.menu.add(job.from.uppercase()+" → "+LanguagePacks.name(code)+(if(code==job.to)"  ✓" else "")).setOnMenuItemClickListener{changePair(job.from,code);true}
   }
   val sources=picker.menu.addSubMenu("Ngôn ngữ nhập")
   for(code in LanguagePacks.codes.filter{it in local && it!=job.to}){
    sources.add(LanguagePacks.name(code)+(if(code==job.from)"  ✓" else "")).setOnMenuItemClickListener{changePair(code,job.to);true}
   }
   picker.menu.add("Quản lý gói ngôn ngữ").setOnMenuItemClickListener{
    startActivity(Intent(this,Settings::class.java).putExtra("page","translate").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP));true
   }
   menu=picker;picker.show()
  }
 }
 private fun translationBar(job:OfflineTranslation){
  if(sourceView?.parent===bar && sourceView?.owner===job){bar.visibility=View.VISIBLE;refreshTranslation();return}
  bar.removeAllViews();bar.visibility=View.VISIBLE
  fun item(label:String,w:Int):TextView{
   val v=TextView(this).apply{
    text=label;gravity=Gravity.CENTER;setSingleLine();textSize=15f;setTextColor(skin.ink)
   }
   bar.addView(v,LinearLayout.LayoutParams(dp(w),dp(44)))
   return v
  }
  languageBadge=item(job.from.uppercase()+"–"+job.to.uppercase(),66).apply{
   textSize=14f;setTypeface(null,Typeface.BOLD)
   setTextColor(if(skin.dark)0xff8cbcff.toInt() else 0xff185bc5.toInt())
   contentDescription="Đảo chiều dịch. Giữ để chọn ngôn ngữ"
   setOnLongClickListener{installedLanguages(this,job);true}
   setOnClickListener{changePair(job.to,job.from)}
  }
  if(flipped){flipped=false;flipBadge(languageBadge!!,false)}
  sourceView=TranslationLine(this,job,skin.dark,motion).also{
   it.setTextColor(skin.ink);bar.addView(it,LinearLayout.LayoutParams(0,dp(44),1f))
  }
  item("×",42).apply{
   textSize=23f;contentDescription="Đóng dịch"
   setOnClickListener{
    if(!closingLanguage && translation===job){
     settleNow();closingLanguage=true
     flipBadge(languageBadge!!,true){if(translation===job)leaveTranslation()}
     timer.postDelayed({if(translation===job && closingLanguage)leaveTranslation()},300)
    }
   }
  }
  refreshTranslation()
 }
 @Suppress("DEPRECATION")
 override fun onViewClicked(focusChanged:Boolean){
  super.onViewClicked(focusChanged)
  if(translation!=null && !focusChanged){settleNow();editorClick=true;syncEditor()}
 }
 private fun syncEditor(){
  val job=translation?:return
  if(secureField)return
  val info=ic?.getExtractedText(ExtractedTextRequest(),0)?:return
  if(info.startOffset!=0 || info.partialStartOffset>=0)return
  val field=info.text?.toString()?:return
  if(field.isEmpty() && (translated.isNotEmpty() || sent || prefix.isNotEmpty() || suffix.isNotEmpty())){
   dropPending();prefix="";suffix="";translated="";translationStart=0;sent=false;editorClick=false
   job.mirror("",true);if(erasingUpper)job.focusTop();erasingUpper=false;return
  }
  if(!knownField)return
  val expected=prefix+translated+suffix
  if(field!=expected){
   if(field.length<prefix.length+suffix.length || !field.startsWith(prefix) || !field.endsWith(suffix)){
    // The host changed text outside the managed area. Never replace unrelated text.
    leaveTranslation();return
   }
   dropPending()
   translated=field.substring(prefix.length,field.length-suffix.length)
   job.mirror(translated);erasingUpper=false
  }
  if(editorClick || info.selectionStart!=info.selectionEnd || info.selectionStart!=translationStart+translated.length){
   editorClick=false;job.focusTop()
  }
 }
 private fun directEdit(value:String){
  val conn=ic?:return
  erasingUpper=value=="⌫"
  if(value=="⌫"){
   if(!conn.getSelectedText(0).isNullOrEmpty())conn.commitText("",1)
   else if(!conn.deleteSurroundingTextInCodePoints(1,0))sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
  }else conn.commitText(value,1)
  timer.removeCallbacks(observeEditor);timer.postDelayed(observeEditor,35)
 }
 private fun deliverTranslation(result:String,id:Int){
  val job=translation?:return
  val v=sourceView?:return
  if(result==translated){job.landed(id);return}
  val conn=ic?:return
  val applyResult=applyResult@{
   if(translation!==job || job.revision!=id || secureField || conn!==ic)return@applyResult
   val old=translated
   val expected=translationStart+old.length
   val info=conn.getExtractedText(ExtractedTextRequest(),0)
   val matches=when{
    knownField && info!=null && info.startOffset==0->info.text?.toString()==prefix+old+suffix
    info==null->selection==expected
    else->info.selectionStart==info.selectionEnd && info.startOffset+info.selectionEnd==expected
   }
   if(!matches || !knownField && old.isNotEmpty() && conn.getTextBeforeCursor(old.length,0)?.toString()!=old){
    if(knownField)syncEditor() else leaveTranslation()
    return@applyResult
   }
   // Use the same composing path as typing. Only change the translated suffix.
   val common=old.commonPrefixWith(result).length
   val from=translationStart+common
   val added=result.drop(common)
   val atEnd=info?.let{it.selectionStart==it.selectionEnd && it.startOffset+it.selectionStart==expected}?: (selection==expected)
   conn.beginBatchEdit()
   try{
    val ok=when{
     added.isEmpty() && atEnd->conn.deleteSurroundingText(expected-from,0)
     (from!=expected || !atEnd) && !conn.setSelection(from,expected)->false
     added.isEmpty()->conn.commitText("",1)
     conn.setComposingText(clean(added),1)->{conn.finishComposingText();true}
     else->conn.commitText(added,1)
    }
    if(ok){translated=result;job.landed(id)} else leaveTranslation()
   }finally{conn.endBatchEdit()}
   Unit
  }
  if(result.isEmpty() || v.width==0 || v.height==0){applyResult();return}
  val incoming=addedTranslation(translated,result)
  if(incoming.isBlank()){applyResult();return}
  val xy=IntArray(2);v.getLocationOnScreen(xy)
  val width=minOf(v.width,dp(24)+kotlin.math.ceil(v.paint.measureText(incoming)).toInt())
  val right=xy[0]+minOf(v.width,maxOf(width,dp(24)+v.paint.measureText(job.source).toInt()))
  val box=RectF((right-width).toFloat(),xy[1].toFloat(),right.toFloat(),(xy[1]+v.height).toFloat())
  pour(box,incoming,{Bitmap.createBitmap(width,v.height,Bitmap.Config.ARGB_8888).also{b->
   val c=Canvas(b);val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
   paint.color=if(skin.dark)0xff354961.toInt() else 0xffd5e8ff.toInt()
   c.drawRoundRect(0f,0f,width.toFloat(),v.height.toFloat(),v.height/2f,v.height/2f,paint)
   paint.color=skin.ink;paint.textSize=v.textSize
   c.drawText(incoming,dp(12).toFloat(),(v.height-paint.ascent()-paint.descent())/2,paint)
  }},applyResult)
 }

 // Remember the user's gesture independently of clipboard expiry and editor changes.
 private val shelfPinned get()=enabled("shelfPinned",false) && !secureField && !noLearn && !numeric
 private fun showClips(){
  if(translation!=null){clipBar?.drop();return}
  val view=clipBar?:return
  if(sizer!=null || panelOpen || manualTools || (offering && !shelfPinned) || (inlineViews.isNotEmpty() && raw.isEmpty()) || secureField || !isInputViewShown){view.drop();return}
  if(coach?.step?.act==Act.CALL){view.show(listOf(samplePhone));return}
  if(coach?.step?.act==Act.PASTE || sampleUp && coach?.step?.act==Act.CLIPS){view.show(listOf(sampleClip));return}
  if(shelfPinned){view.show(clips.shown,forced=true);return}
  // Từ gợi ý nằm trên phím thì thanh chỉ hiện khi có emoji hợp với chữ đang gõ.
  if(place<=0 && perched.isNotEmpty() && !emoji && !symbols){view.show(perched.map{Clip(it,it,Clip.Kind.ICON,0L)},true);return}
  // Đang gõ dở thì nhường thanh cho từ gợi ý.
  if(place>0 && !direct && enabled("spell"))view.show(if(emoji || symbols)emptyList() else strip(),true)
  else view.hide()
 }
 /** Vuốt lên từ hàng số: thanh dán trượt lên, kể cả khi đoạn đó đã chép từ lâu hoặc thanh đã bị đóng. */
 private fun callClips(){
  val view=clipBar?:return
  if(coach!=null){
   if(coach?.step?.act==Act.CLIPS){sampleUp=true;showClips();taught(Act.CLIPS)}
   return
  }
  if(view.clipping)return
  timer.removeCallbacks(backToWords)
  if(!clips.summon())return
  p.edit().putBoolean("shelfPinned",true).apply()
  // Thanh dán dùng chung chỗ với thanh công cụ và các gợi ý khác, nên dọn chỗ trước.
  end();manualTools=false;more=false;languages=false;inlineEpoch++;inlineViews.clear();forgetting=""
  calm();if(tails.isNotEmpty()){hushed=true;refresh()}
  if(bareLine)bareLine=false
  toolbar();showClips()
 }
 /** Kéo xuống: thanh trượt xuống, đoạn đã chép vẫn còn để gọi lại. */
 private fun tuckClips(){
  sampleUp=false
  p.edit().putBoolean("shelfPinned",false).apply()
  clips.tuck();clipBar?.hide()
  if(place>0)timer.postDelayed(backToWords,450)
 }
 private val corner=IntArray(2)
 /** Mép trên của phần bàn phím nhìn thấy, trong tọa độ cửa sổ. */
 private fun roof():Int{
  val view=clipBar?:return 0
  view.getLocationInWindow(corner)
  return corner[1]+view.height-if(::bar.isInitialized && bar.visibility==View.VISIBLE)bar.layoutParams.height else view.space
 }
 /** Vùng trong suốt phía trên phím không chiếm chỗ của ứng dụng và không nhận chạm, trừ phần thanh dán đang hiện. */
 override fun onComputeInsets(out:Insets){
  super.onComputeInsets(out)
  val view=clipBar?:return
  val box=case?:return
  if(!box.isShown || box.height==0)return
  val top=roof()
  val room=if(floating)shell?.height?:top else if(hold>=0)(shell?.height?:top)-hold else top
  out.contentTopInsets=room;out.visibleTopInsets=room
  out.touchableInsets=Insets.TOUCHABLE_INSETS_REGION
  out.touchableRegion.set(corner[0],top,corner[0]+box.width,corner[1]+box.height)
  if(sizer!=null){
   root.getLocationInWindow(corner)
   out.touchableRegion.union(Rect(corner[0],corner[1]-dp(16),corner[0]+root.width,corner[1]+root.height-root.paddingBottom))
  }
 }
 override fun onStartInput(info:EditorInfo,restarting:Boolean){
  val same=restarting && currentInputEditorInfo?.packageName==info.packageName && currentInputEditorInfo?.fieldId==info.fieldId && !ClipController.protectedField(info)
  if(!same)stopTranslation() else if(translation!=null)timer.post(observeEditor)
  cancelLesson()
  resetAlm()
  // Ứng dụng nạp lại chính ô đang gõ thì làm nốt việc đang chờ, sang ô khác thì bỏ.
  if(restarting)settleNow() else dropPending()
  cancelErase();clearDust();removed.clear();quickSymbols=false
  closing?.clear()
  super.onStartInput(info,restarting)
  if(!restarting)stopSizing(false)
  cadence=TypingCadence()
  selection=if(info.initialSelStart==info.initialSelEnd)info.initialSelStart else -1
  systemPicker=runCatching{
   val key="show_keyboard_button"
   android.provider.Settings.Secure.getInt(contentResolver,key,0)==1 ||
    android.provider.Settings.Global.getInt(contentResolver,key,0)==1
  }.getOrDefault(false)
  if(healing && info.packageName!=host)stopHealing()
  waiting=null
  if(!restarting){clear();perched=emptyList();stay=false;faces=emptyList();typedFace="";total="";bareLine=false;forget();declined="";symbols=false;emoji=false;locked=false;lastSpace=0;next=false;resetWords();trail.clear();rejected.clear()}
  // Gửi xong thì nhiều ứng dụng làm trống ô rồi mở lại chính ô đó.
  // Trình duyệt cũng báo mở lại như vậy khi chuyển sang ô khác. Chữ không còn khớp nghĩa là đã rời địa chỉ vừa gõ.
  if(restarting && wrote.let{it!=null && info.getInitialTextBeforeCursor(Address.MOST,0)?.toString().orEmpty().endsWith(it)==false}){if(!erasing)keepAddress(false);touched=false;erasing=false;hushed=false;wrote=null}
  if(!restarting){touched=false;erasing=false;hushed=false;wrote=null}
  near=null;room=null;own=false;glued=false;dotted=false;tails=emptyList();forgetting=""
  languages=false;manualTools=false;panelOpen=false;secureField=ClipController.protectedField(info)
  noLearn=secureField || info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING!=0
  inlineEpoch++;inlineViews.clear()
  val type=info.inputType
  Personal.start(this)
  kind=when{
   noLearn || !enabled("personal") || !enabled("kinds")->""
   enabled("perApp")->InputPolicy.appId(AppKind.of(info),info.packageName.orEmpty())
   else->AppKind.of(info)
  }
  numeric=(type and TYPE_MASK_CLASS) in listOf(TYPE_CLASS_NUMBER,TYPE_CLASS_PHONE,TYPE_CLASS_DATETIME)
  latin=idx("input")==2
  // Một số ứng dụng (như Shopee) tự vẽ ô nhập và khai báo lớp TYPE_NULL kèm cờ văn bản. Vẫn nhận dạng là ô văn bản để gõ dấu và gợi ý.
  direct=!InputPolicy.editable(type) || (type and TYPE_MASK_VARIATION) in listOf(TYPE_TEXT_VARIATION_PASSWORD,TYPE_TEXT_VARIATION_WEB_PASSWORD,TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,TYPE_TEXT_VARIATION_EMAIL_ADDRESS,TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
  languageAllowed=!direct
  direct=direct || latin
  // Thanh địa chỉ và nhiều ô tìm kiếm trên web yêu cầu tắt gợi ý. Ở đó vẫn gợi ý để chọn, chỉ không tự sửa.
  address=languageAllowed && type and TYPE_MASK_VARIATION==TYPE_TEXT_VARIATION_URI
  quiet=address || type and TYPE_TEXT_FLAG_NO_SUGGESTIONS!=0
  tailsOn=enabled("tails");quickOn=enabled("quick")
  field=when{
   secureField || !tailsOn && !quickOn->null
   type and TYPE_MASK_CLASS==TYPE_CLASS_PHONE->if(quickOn)Address.Field.PHONE else null
   numeric || !InputPolicy.editable(type)->null
   (type and TYPE_MASK_VARIATION) in listOf(TYPE_TEXT_VARIATION_EMAIL_ADDRESS,TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)->Address.Field.EMAIL
   type and TYPE_MASK_VARIATION==TYPE_TEXT_VARIATION_URI->Address.Field.WEB
   else->Address.Field.TEXT
  }
  if(direct){clear();emoji=false;next=false;locked=false}
  options=Options(if(idx("mode")==1)1 else 0,enabled("enh",false),enabled("ini",false),enabled("fin",false),enabled("modern",false),enabled("en"),idx("input")==1)
  shortcuts=p.getString("pairs","ko=không\ndc=được\nđc=được\nntn=như thế nào").orEmpty().lines().filter{'=' in it}.associate{it.substringBefore('=').trim().lowercase() to it.substringAfter('=').trim()}
  shift=!direct && enabled("caps") && (type and TYPE_TEXT_FLAG_CAP_SENTENCES)!=0 && info.initialSelStart==0 && raw.isEmpty()
 }
 override fun onStartInputView(info:EditorInfo,restarting:Boolean){
  super.onStartInputView(info,restarting)
  if(noLearn)sounds.close() else sounds.prepare()
  clips.start(info);ask=null;tips=null
  if(noLearn || !enabled("traceOptIn",false))Trace.clear()
  if(restarting && raw.isNotEmpty()){
   val conn=ic
   val pos=info.initialSelStart
   if(conn!=null && pos>=shown.length && pos==info.initialSelEnd &&
      conn.getTextBeforeCursor(shown.length,0)?.toString()==shown){
    if(!conn.setComposingRegion(pos-shown.length,pos))clear() else conn.setComposingText(clean(shown),1)
   }else clear()
  }
  if(field!=null){near=if(raw.isNotEmpty())lead+shown else nearby();refresh()}
  if(::root.isInitialized)drawBoard()
  mainExecutor.execute{syncCoach()}
 }
 override fun onFinishInput(){
  stopTranslation()
  cancelLesson()
  resetAlm()
  settleNow()
  removed.clear();quickSymbols=false
  keepAddress(false)
  near=null;wrote=null;touched=false;tails=emptyList();field=null
  clips.stop();clear();super.onFinishInput()}
 override fun onUpdateSelection(os:Int,oe:Int,s:Int,e:Int,cs:Int,ce:Int){
  super.onUpdateSelection(os,oe,s,e,cs,ce)
  selection=if(s==e)s else -1
  if(s==e && s==dustAt)dust?.begin()
  if(s==e && s!=os)flying.toList().forEach{it.landed(s)}
  if(translation!=null){
   timer.removeCallbacks(observeEditor);timer.post(observeEditor)
   return
  }
  if(dragErase!=null)return
  if(s==0 && e==0 && touched && !erasing && !wrote.isNullOrBlank() && ic?.getTextAfterCursor(1,0).isNullOrEmpty())keepAddress(false)
  if(s!=os || e!=oe)follow()
  // Gửi tin xong ô nhập trống thì không còn câu nào để thêm dấu.
  if(s==0 && e==0){declined="";forget();if(bareLine){bareLine=false;toolbar();showClips()}}
  if(raw.isNotEmpty() && (ce>=0 && (s!=ce || e!=ce) || ce<0 && s!=os && ic?.getTextBeforeCursor(shown.length,0)?.toString()!=shown)){
   ic?.finishComposingText();clear();toolbar()
  }
  // Con trỏ mất (âm) là ô đang rời đi, giữ nguyên những gì vừa gõ.
  if(field!=null && raw.isEmpty() && s>=0){
   if(own)own=false else{
    room=null
    near=if(field!=Address.Field.TEXT || tails.isNotEmpty() || glued)nearby() else null
    val gone=erasing
    if(gone){wrote=near;erasing=false}
    refresh(gone)
   }
  }
 }
 private fun clear(){englishWord=false;raw="";literal=false;shown="";slip="";undo=null;touches=Touches.NONE}
 private fun resetWords(){previous="";before="";earlier=""}
 private fun pushWord(w:String){earlier=before;before=previous;previous=w}
 /** Tối đa ba từ đứng trước con trỏ, từ gần nhất ở cuối. */
 private fun context()=listOf(earlier,before,previous).takeLastWhile{it.isNotEmpty()}
 private val personal get()=enabled("personal") && !noLearn && !direct && !quiet
 private fun <T> guess(f:(Guess)->T)=model?.let{Personal.guess(it,personal,kind,lex::known,f)}
 /** Không để trình soạn thảo tự thêm gạch chân cho chữ đang gõ. */
 private fun clean(s:String)=android.text.SpannableString(s).apply{
  if(isNotEmpty())setSpan(android.text.style.BackgroundColorSpan(0),0,length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
 }
 private fun buzz(v:View,event:Haptics.Event){if(enabled("vibe"))haptics.play(v,idx("vibeLevel"),idx("vibeStyle"),event)}
 private fun readContext(skip:Int=0,seen:String?=null){
  resetWords();lead=""
  if(secureField)return
  lead=(seen?:nearby())?.dropLast(skip)?:return
  val text=lead.takeLast(64-skip).takeIf{it.endsWith(' ')}?:return
  tail(text).takeLast(3).forEach(::pushWord)
 }
 /** Các chữ liền nhau ở cuối [text], dừng ở dấu câu. */
 private fun tail(text:String)=text.trimEnd().split(' ').takeLastWhile{w->w.isNotEmpty() && w.all{it.isLetter()}}
 /** Con trỏ nằm ngay sau một chữ đã viết: lấy lại chữ đó để gõ tiếp hoặc thêm dấu. */
 private fun resume(){
  if(secureField || direct || address)return
  val conn=ic?:return
  if(!conn.getSelectedText(0).isNullOrEmpty())return
  val text=conn.getTextBeforeCursor(24,0)?.toString()?:return
  val word=text.takeLastWhile{it.isLetter()}
  if(word.length !in 1..10 || word.length==text.length && text.length>=24)return
  // Không đụng tới tên miền, tên người dùng, chữ dính số.
  if(text.dropLast(word.length).lastOrNull()?.let{it.isDigit() || it in "@./_-#:"}==true)return
  if(conn.getTextAfterCursor(1,0)?.firstOrNull()?.isLetterOrDigit()==true)return
  val typed=Viet.keys(word,options)
  trail.erased=true
  readContext(word.length)
  conn.beginBatchEdit()
  try{
   val cursor=conn.getExtractedText(ExtractedTextRequest(),0)?.let{it.startOffset+it.selectionStart}
   // Never delete text merely to regain composition in a limited editor.
   val pos=cursor?:selection
   val taken=pos>=word.length && conn.getTextBeforeCursor(word.length,0)?.toString()==word &&
    conn.setComposingRegion(pos-word.length,pos)
   if(taken){raw=typed?:word;literal=typed==null;shown=word}
  }finally{conn.endBatchEdit()}
 }
 /** Người dùng từng bấm xóa để lấy lại đúng từ này. */
 private fun uses(a:String,b:String)=personal && Personal.uses(a,b)
 private fun settled(w:String)=w.lowercase() in rejected || (personal && Personal.kept(w))
 private fun fixed(onConflict:(String)->Unit):String{
  if(quiet || literal || englishWord || settled(shown))return shown
  if(enabled("short"))(shortcuts[raw.lowercase()]?:shortcuts[shown.lowercase()])?.let{return Viet.format(raw,it)}
  if(idx("level")==1 || !enabled("spell") || InputPolicy.protectedName(raw,previous))return shown
  if(Viet.escaped(raw,shown,options))return shown
  if(personal && !lex.known(shown))Personal.fix(shown,true)?.let{return Viet.format(shown,it)}
  (fixes[shown.lowercase()]?:fixes[raw.lowercase()])?.let{return Viet.format(raw,it)}
  return repaired()?:shown
 }
 private fun ratio()=if(idx("level")==2)100.0 else 600.0
 private fun repaired():String?{
  val m=model?:return null
  if(direct || secureField || englishWord || literal || settled(shown))return null
  tips?.takeIf{fresh && it.checked && it.ask.raw==raw && it.ask.shown==shown}?.let{return it.repair}
  return brain.repaired(question(m))
 }
 private fun plainKeys()=Suggest.plain(raw,options,literal)
 private fun split(m:WordModel)=plainKeys()?.let{lex.split(it,shown,options.copy(vni=false),m,previous,before)}
 private fun proof(){
  if(direct)return
  val conn=ic?:return
  end()
  bar.visibility=View.VISIBLE
  val original=conn.getTextBeforeCursor(512,0)?.toString().orEmpty()
  val problems=Regex("""\p{L}+""").findAll(original).filter{it.value.length in 2..10 && !lex.known(it.value)}.take(40).toList()
  fun review(start:Int){
   for(i in start until problems.size){
    val m=problems[i]
    val alternatives=listOfNotNull(fixes[m.value.lowercase()]?.let{Viet.format(m.value,it)})+lex.suggest(m.value,model,original.take(m.range.first).trimEnd().takeLastWhile{it.isLetter()})
    if(alternatives.isEmpty())continue
    bar.removeAllViews()
    key(bar,m.value+" →",tool=true,choose={review(i+1)})
    for(replacement in alternatives.distinct().take(2)){
     key(bar,replacement,tool=true,choose={
      if(conn.getTextBeforeCursor(512,0)?.toString()==original && conn.getSelectedText(0).isNullOrEmpty()){
       val tail=original.substring(m.range.first)
       val corrected=replacement+tail.drop(m.value.length)
       if(replaceTail(conn,tail,corrected))undo=corrected to tail
      }
      toolbar()
     })
    }
    key(bar,"Bỏ qua",tool=true,choose={review(i+1)})
    key(bar,"×",.5f,true,choose={toolbar()})
    return
   }
   toolbar()
   Toast.makeText(this,"Không còn gợi ý sửa",Toast.LENGTH_SHORT).show()
  }
  val batch=Fixes.batch(original)
  if(batch.second>=2 && original.length<512 && !noLearn && !address && !quiet){
   bar.removeAllViews()
   key(bar,"Sửa "+batch.second+" lỗi",2f,true,choose={
    if(ic===conn && replaceTail(conn,original,batch.first)){
     undo=batch.first to original;marked=undo;resetWords();lastSpace=0
    }
    toolbar()
   })
   key(bar,"Từng từ",1.5f,true,choose={review(0)})
   key(bar,"×",.5f,true,choose={toolbar()})
  }else review(0)
 }
 private fun compose(){
  touches=touches.follow(raw,struck);struck=null
  val prefersEnglish=personal && kind.isNotEmpty() && adapt.getInt("en"+kind,0)>=5
  val englishContext=options.english && !options.vni && !literal &&
   lex.keepEnglish(raw,context(),prefersEnglish)
  englishWord=englishContext
  shown=if(literal || englishContext)raw else lex.show(raw,options,previous,enabled("valid"))
  if(shown==raw && !literal && !englishContext)Viet.render(raw,options,previous).let{if(it.lowercase() in fixes)shown=it}
  if(ic?.setComposingText(clean(shown),1)==false){
   // Một số ô nhập không nhận composing text: chốt phần đang có rồi nhập thẳng để không mất chữ.
   direct=true;languageAllowed=false
   if(shown.isNotEmpty())ic?.commitText(shown,1)
   clear();next=false;toolbar();return
  }
  toolbar()
 }
 private fun rememberFix(wrong:String,right:String){
  if(!personal || secureField || quiet || address || literal || englishWord || settled(wrong))return
  Personal.correct(wrong,right)
  if(enabled("adaptSize",false)){
   val letter=InputPolicy.correctedLetter(wrong,right)?:return
   val key="miss."+screenTag()+letter
   adapt.edit().putInt(key,(adapt.getInt(key,0)+1).coerceAtMost(12)).apply()
  }
 }
 private fun cancelLesson(){}
 private fun queueLesson(word:String){}
 private fun learn(word:String,allowXT:Boolean=true){
  if(!personal || direct)return
  // Ô tìm kiếm và thanh địa chỉ: chỉ học từ tiếng Việt, bỏ qua tên miền hay tên đăng nhập.
  if(quiet && !lex.known(word))return
  val before=context()
  // Từ đã học mà vừa bị xóa thì rút lại. Gõ chữ gần giống vào đúng chỗ đó nghĩa là chữ cũ gõ sai.
  val gone=trail.removed(before)
  gone.forEach{Personal.forget(it.before,it.word,kind)}
  gone.singleOrNull()?.let{if(it.before==before && !lex.known(it.word) && Trail.alike(it.word,word))rememberFix(it.word,word)}
  if(kind.isNotEmpty() && !quiet){
   val language=when{lex.foreign(word) && !lex.known(word)->1;lex.known(word) && !lex.foreign(word)->-1;else->0}
   if(language!=0)adapt.edit().putInt("en"+kind,(adapt.getInt("en"+kind,0)+language).coerceIn(-12,12)).apply()
  }
  if(allowXT)queueLesson(word)
  Personal.learn(before,word,kind,model,lex::known)
  trail.add(before,word)
 }
 /** Người dùng chọn từ gợi ý, có thể gồm nhiều chữ. */
 private fun pick(offered:String){
  if(raw.isEmpty()){
   if(ic?.getTextBeforeCursor(1,0)?.lastOrNull()?.isLetterOrDigit()==true)ic?.commitText(" ",1)
   if(ic?.commitText(offered+" ",1)!=true)return
   undo=null;chain(offered)
   next=true;toolbar()
  }else end(" ",offered)
  lastSpace=0
  if(!locked){shift=false;updateCase()}
 }
 /** Học và nhớ ngữ cảnh lần lượt từng chữ của cụm vừa chọn. */
 private fun chain(words:String)=words.split(' ').filter{it.isNotEmpty()}.forEach{learn(it);pushWord(it)}
 /** Thay [old] ngay trước con trỏ. Chỉ thay khi ứng dụng xác nhận đúng vùng chọn. */
 private fun replaceTail(conn:InputConnection,old:String,value:String):Boolean{
  if(old.isEmpty() || !conn.getSelectedText(0).isNullOrEmpty() || conn.getTextBeforeCursor(old.length,0)?.toString()!=old)return false
  val pos=conn.getExtractedText(ExtractedTextRequest(),0)?.let{it.startOffset+it.selectionStart}?:selection
  conn.beginBatchEdit()
  return try{
   if(pos<old.length || !conn.setSelection(pos-old.length,pos))return false
   if(conn.getSelectedText(0)?.toString()==old && conn.commitText(value,1))return true
   conn.setSelection(pos,pos)
   false
  }finally{conn.endBatchEdit()}
 }
 private data class Resolution(val word:String,val phrase:Pair<String,String>?,val macro:String?,val domain:Boolean,val site:Boolean,val alternative:String?)
 private fun resolve(sep:String,choice:String?):Resolution{
  val original=shown
  val typed=raw.isNotEmpty()
  // Trong thanh địa chỉ, chữ liền trước dấu chấm hay gạch chéo là tên miền nên giữ nguyên phím đã gõ.
  val domain=address && choice==null && sep.isNotEmpty() && sep[0] in "./:-_"
  // Chữ liền trước @ là tên hộp thư, chữ trong shopee.vn là tên miền: giữ nguyên phím đã gõ. Chữ dính số thì không tự sửa.
  val site=choice==null && typed && !address && field!=null && (sep=="@" || Address.site(lead+raw,Address.Field.TEXT))
  val held=site || choice==null && typed && field!=null && sep.length==1 && sep[0].isDigit()
  var alternative:String?=null
  var word=choice?:if(domain || site)raw else if(held)shown else if(raw.isEmpty() || sep.isEmpty())shown else fixed{alternative=it}
  val allowMacro=choice==null && typed && sep==" " && !held && !address && !quiet && !secureField &&
   !direct && !literal && !noLearn && enabled("short") && !settled(shown)
  val macro=if(raw.length>=4)BerryRules.expand(raw,shown,shortcuts,allowMacro,{java.time.LocalDateTime.now()}){
   packageManager.getPackageInfo(packageName,0).versionName?:word
  }else null
  if(macro!=null)word=macro
  val auto=choice==null && !held && !literal && !englishWord && !Viet.escaped(raw,shown,options) && !InputPolicy.protectedName(raw,previous) && typed && sep.isNotEmpty() && !quiet && !direct && !secureField && enabled("spell") && idx("level")!=1
  val known=model
  if(alternative!=null && macro==null)return Resolution(original,null,null,domain,site,alternative)
  if(auto && word==original && known!=null && !settled(shown)){
   if(!lex.known(word)){if(!lex.supplemental(word))split(known)?.let{word=it.first+" "+it.second}}
   else if(!word.equals("củng",true) && Fixes.phrase(previous,word)==null && !uses(previous,word))
    lex.context(word,known,previous,before,ratio())?.let{word=it}
  }
  // Từ sau có thể cho biết từ trước bị sai.
  val phrase=if(!auto || settled(previous) || settled(shown) || ' ' in word)null else Fixes.phrase(previous,word)
   ?:known?.takeIf{previous.isNotEmpty() && !settled(previous) && !uses(before,previous) && !uses(previous,word)}
    ?.let{lex.review(previous,word,it,before,ratio())}?.let{it to word}
  return Resolution(word,phrase,macro,domain,site,null)
 }
 private fun end(sep:String="",choice:String?=null,fromFlick:Boolean=false){
  val original=shown
  val typed=raw.isNotEmpty()
  val result=resolve(sep,choice)
  var word=result.word
  val phrase=result.phrase
  val macro=result.macro
  val domain=result.domain
  val site=result.site
  val lead=previous
  if(raw.isNotEmpty() && ic?.commitText(word,1)!=true){clear();toolbar();return}
  var wrong=original
  if(phrase!=null){
   val old="$lead $word"
   val conn=ic
   val replacement=phrase.first+" "+phrase.second
   if(conn!=null && replaceTail(conn,old,replacement)){
    wrong="$lead $original";word=replacement
   }
  }
  if(sep.isNotEmpty() && ic?.commitText(sep,1)!=true){clear();toolbar();return}
  if(typed && personal && !direct && !domain && !site && word.isNotEmpty() && wrong==original){
   // Chọn gợi ý khác hẳn chữ đang gõ (ko ra không), hoặc xóa vài chữ rồi gõ lại: nhớ để lần sau tự đổi.
   if(choice!=null && !Marks.plain(choice.lowercase()).startsWith(Marks.plain(original.lowercase())) && !lex.known(original))rememberFix(original,choice)
   else if(slip.length>=3 && !lex.known(slip) && lex.known(word) && !word.startsWith(slip,true) && !slip.startsWith(word,true) && Trail.alike(slip,word))rememberFix(slip,word)
  }
  if(phrase!=null && wrong!=original)previous=phrase.first
  val skipLesson=englishWord || literal || sep.any(Char::isDigit)
  if(typed)note(if(choice!=null)"[chọn gợi ý]" else sep.replace(" ","␣").ifEmpty{"[chốt]"},word)
  clear()
  if(wrong.isNotEmpty() && wrong!=word && !domain && !site){
   undo=(word+sep) to wrong
   if(choice==null){
    if(motion && !fromFlick)spaces.firstOrNull()?.let{FixBurst.play(root,it,wrong,word,dark)}
    spaces.firstOrNull()?.let{buzz(it,Haptics.Event.FIX)}
   }
  }
  val last=word.substringAfterLast(' ')
  if(typed && sep.isNotEmpty()){
   if(closed)forget()
   // Tính theo chữ đã gõ: tự sửa đổi "khong" ra "không" thì vẫn là gõ không dấu.
   val meant=choice?:original
   if(meant==Marks.plain(meant))flat++ else toned++
   closed=sep[0] in ".!?…\n"
  }
  if(typed && sep==" " && choice!=null)chain(word)
  else if(typed && macro==null && sep.isNotEmpty() && !domain && !site)learn(last,!skipLesson)
  if(sep.isNotEmpty() && !(typed && sep==" " && choice!=null)){if(sep==" " && typed && macro==null)pushWord(last) else resetWords()}
  next=!direct && sep==" " && typed
  toolbar()
 }
 /** Nhớ phím vừa bấm cho nút báo lỗi, chỉ trong bộ nhớ và không ghi ở ô kín. */
 private fun note(key:String,result:String=shown){if(enabled("traceOptIn",false) && !secureField && !direct && !noLearn && !quiet)Trace.add(key,result)}
 private var dragErase:EraseDrag?=null
 private var dust:EraseDust?=null
 private var dustAt=-1
 /** Các chữ đang tan. Gõ hay xóa tiếp thì chúng tan nốt, không cụt giữa chừng. */
 private val flying=ArrayDeque<EraseDust>()
 private fun clearDust(){flying.forEach{it.cancel()};flying.clear();dust?.cancel();dust=null}
 private var cursorBox:RectF?=null
 private var cursorBase=0f
 private var eraseLeft=-1f
 private var trackingErase=false
 override fun onUpdateCursorAnchorInfo(info:CursorAnchorInfo?){
  super.onUpdateCursorAnchorInfo(info)
  if(info==null || secureField)return
  if(aimed!=null){
   val x=info.insertionMarkerHorizontal
   val y=info.insertionMarkerTop
   val bottom=info.insertionMarkerBottom
   aimedField=if(android.os.Build.VERSION.SDK_INT>=33)info.editorBoundsInfo?.editorBounds?.let{RectF(it).apply{info.matrix.mapRect(this)}} else null
   aimed?.invoke(if(x.isFinite() && y.isFinite() && bottom.isFinite() && bottom>y)RectF(x,y,x+1,bottom).apply{info.matrix.mapRect(this)} else null)
   return
  }
  if(voiceTrack){
   val x=info.insertionMarkerHorizontal;val y=info.insertionMarkerTop;val bottom=info.insertionMarkerBottom
   voiceCaret=if(x.isFinite() && y.isFinite() && bottom.isFinite() && bottom>y)RectF(x,y,x+1,bottom).apply{info.matrix.mapRect(this)} else null
   val now=voiceCaret
   if(now!=null){
    voiceLeft=minOf(voiceLeft,now.left);voiceFlow?.align(now)
    if(voiceNib)voiceTrace(now)
    voiceProbe?.let{(was,added)->
     voiceProbe=null
     if(kotlin.math.abs(was.top-now.top)<2f && '\n' !in added)
      voiceSize=FlowCurve.fit(voiceSize,now.left-was.left,android.graphics.Paint().apply{textSize=now.height()}.measureText(added))
    }
   }
   if(android.os.Build.VERSION.SDK_INT>=33)aimedField=info.editorBoundsInfo?.editorBounds?.let{RectF(it).apply{info.matrix.mapRect(this)}}
   return
  }
  if(!trackingErase)return
  val x=info.insertionMarkerHorizontal
  val y=info.insertionMarkerTop
  val bottom=info.insertionMarkerBottom
  if(!x.isFinite() || !y.isFinite() || !bottom.isFinite() || bottom<=y)return
  val box=RectF(x,y,x+1,bottom).apply{info.matrix.mapRect(this)}
  if(info.selectionStart!=info.selectionEnd){
   // Đang chọn thì Android báo vị trí đầu vùng chọn: đó là mép trái thật của chữ sắp tan.
   val right=cursorBox
   eraseLeft=if(right!=null && dragErase?.covers(info.selectionStart,info.selectionEnd)==true && kotlin.math.abs(box.top-right.top)<2f && box.left<right.left)box.left else -1f
  }else{
   if(dragErase!=null && cursorBox!=null)return
   cursorBox=box
   val line=info.insertionMarkerBaseline
   cursorBase=if(line.isFinite())floatArrayOf(x,line).also{info.matrix.mapPoints(it)}[1] else box.bottom-box.height()*.22f
  }
  if(rub==Rub.BACK && info.selectionStart==info.selectionEnd){
   removed.lastOrNull()?.let{startReveal(it)}
   return
  }
  prepareDust()
  if(rubDue && eraseLeft>=0f)settleNow()
 }
 // ----- Vuốt ngang trên phím chữ: trái xóa một từ theo ngón tay, phải lấy lại. -----
 private enum class Rub{NONE,DEAD,PICKED,CUT,BACK}
 private var rub=Rub.NONE
 private var rubAsked=false
 private var rubDue=false
 private var rubLayer:EraseDust?=null
 private var rubText=""
 private var veil:KeyFade?=null
 private fun rubReset(){if(rub==Rub.BACK)trackingErase=false;revealWay=1f;rub=Rub.NONE;rubAsked=false;rubDue=false;rubLayer=null;rubText="";veil?.rest()}
 /** Trả về true khi cú chạm đã thành vuốt, không còn là gõ phím. */
 private var revealWay=1f
 private fun startReveal(saved:Removed){
  trackingErase=false
  val host=window?.window?.decorView as? ViewGroup
  val now=cursorBox
  val box=saved.box
  // Chữ đã cuộn đi chỗ khác thì bỏ hiệu ứng, vẫn lấy lại từ.
  // Con trỏ lúc này đứng đúng mép trái của từ đã xóa, nên không cần ứng dụng kịp báo mép đó lúc xóa.
  // Còn chữ ở bên phải trên cùng dòng thì chữ vẽ sẽ đè lên nó, nên cũng chỉ lấy lại từ.
  if(motion && host!=null && now!=null && box!=null && now.left<box.left && RevealCurve.clear(saved.text,saved.right) && android.animation.ValueAnimator.areAnimatorsEnabled() &&
     (saved.edge<0f || kotlin.math.abs(now.left-saved.edge)<dp(4)) && kotlin.math.abs(now.top-box.top)<dp(4)){
   val layer=EraseDust(host,RectF(box),saved.base,dark,true)
   if(layer.open() && layer.reverse(saved.text,now.left)){layer.landing=if(selection>=0)selection+saved.text.length else -1;rubLayer=layer;flying.addLast(layer)}
  }
  rubLayer?.scrub(revealWay)
 }
 private fun rubMove(v:View,dx:Float,rise:Float):Boolean{
  val side=kotlin.math.abs(dx)
  if(rub==Rub.NONE){
   if(!rubAsked && side>dp(12) && side>1.65f*kotlin.math.abs(rise)){
    // Hỏi trước vị trí con trỏ, tới lúc thành vuốt thì đã có câu trả lời.
    settleNow();cancelErase();rubAsked=true;trackingErase=true;eraseLeft=-1f
    if(motion)ic?.requestCursorUpdates(InputConnection.CURSOR_UPDATE_IMMEDIATE)
   }
   if(side<dp(RUB_START) || side<1.65f*kotlin.math.abs(rise))return false
   if(dx<0){
    rub=if(previewErase(1)>0)Rub.PICKED else Rub.DEAD
    if(rub==Rub.DEAD)cancelErase()
   }else{
    val saved=restorable()
    rub=if(saved!=null)Rub.BACK else Rub.DEAD
    if(saved!=null){
     // Đang giữ tay thì từ không hết hạn.
     timer.removeCallbacks(expireRemoved);rubText=saved.text
     if(cursorBox!=null)startReveal(saved)
    }
    trackingErase=saved!=null && cursorBox==null && motion
   }
   if(rub!=Rub.DEAD)buzz(v,Haptics.Event.STEP)
  }
  val way=if(rub==Rub.BACK)dx else if(rub==Rub.DEAD)side else -dx
  if(rub==Rub.PICKED && way>=dp(RUB_START+8) && (eraseLeft>=0f || !motion || way>=dp(RUB_DONE)))rubCut()
  val f=(way-dp(RUB_START))/dp(130).toFloat()
  if(rub==Rub.BACK)revealWay=1f-f
  rubLayer?.scrub(if(rub==Rub.BACK)revealWay else f)
  if(motion && rub!=Rub.DEAD)veil?.follow(GenieCurve.soft((f+.15f)*1.5f))
  return true
 }
 private fun rubCut(){
  val text=dragErase?.selected?:return
  if(!finishErase()){rub=Rub.DEAD;return}
  rub=Rub.CUT;rubText=text;rubLayer=dust?.takeIf{it.live}
 }
 private fun rubEnd(dx:Float,done:Boolean){
  val state=rub;val layer=rubLayer;val text=rubText
  val far=if(state==Rub.BACK)dx else -dx
  val keep=done && far>=dp(RUB_DONE)
  when(state){
   Rub.PICKED->if(!keep)cancelErase() else{
    // Vuốt rất nhanh: chờ ứng dụng báo mép trái của chữ, tối đa vài khung hình.
    defer(60){rubDue=false;if(finishErase())taught(Act.ERASE);dust?.release()}
    rubReset();rubDue=true
    if(eraseLeft>=0f || !motion)settleNow()
    return
   }
   Rub.CUT->if(done && far<dp(RUB_START) || !done){
    val put={
     if(removed.lastOrNull()?.text==text)removed.removeLast()
     if(ic?.commitText(text,1)==true){clear();resetWords();toolbar()}
    }
    if(layer!=null && layer.live){defer((700*animScale()).toLong(),put);layer.collect{if(pending===put)settleNow()}} else put()
   }else layer?.release()
   Rub.BACK->if(keep){
    if(layer!=null && layer.live){val put={layer.full();restoreWord()};defer((700*animScale()).toLong(),put);layer.collect{if(pending===put)settleNow()}} else restoreWord()
   }else{layer?.release();if(coach==null)timer.postDelayed(expireRemoved,20000)}
   else->if(rubAsked)cancelErase()
  }
  if(keep && state==Rub.BACK)taught(Act.RESTORE) else if(state==Rub.CUT && removed.lastOrNull()?.text==text && !(done && far<dp(RUB_START) || !done))taught(Act.ERASE)
  rubReset()
 }
 private fun cancelErase(){
  trackingErase=false
  val drag=dragErase;dragErase=null
  if(drag!=null && drag.conn===ic)drag.cancel()
  cursorBox=null
  dust?.let{if(!it.live)it.cancel()}
  dustAt=-1;dust=null
 }
 private fun previewErase(n:Int):Int{
  val conn=ic?:return 0
  if(dragErase==null && n>0){
   dragErase=EraseDrag.begin(conn,selection)?:return 0
   waiting=null;clear();next=false
  }
  val drag=dragErase?:return 0
  if(drag.conn!==conn || !drag.move(n))return 0
  eraseLeft=-1f
  prepareDust()
  if(motion && drag.size>0)conn.requestCursorUpdates(InputConnection.CURSOR_UPDATE_IMMEDIATE)
  return InputPolicy.eraseWordsIn(drag.selected)
 }
 /** Mở sẵn lớp bụi khi đã biết con trỏ và phần chọn, rồi dựng hạt theo phần chọn đó. */
 private fun prepareDust(){
  val drag=dragErase?:return
  if(!motion || drag.invalid || drag.size==0 || !android.animation.ValueAnimator.areAnimatorsEnabled())return
  if(dust==null){
   val host=window?.window?.decorView as? ViewGroup?:return
   val at=IntArray(2);host.getLocationOnScreen(at)
   val cursor=cursorBox?.takeIf{it.top>=0 && it.left>0 && it.height() in 1f..dp(120).toFloat() && it.bottom<at[1]+host.height}?:return
   val layer=EraseDust(host,RectF(cursor),cursorBase,dark,rub!=Rub.NONE || rubAsked)
   if(!layer.open())return
   dust=layer
  }
  dust?.arm(drag.selected,eraseLeft)
 }
 private fun finishErase():Boolean{
  trackingErase=false
  val conn=ic?:return false
  val drag=dragErase?:return false
  if(drag.conn!==conn || drag.size==0){dragErase=null;dust?.cancel();dust=null;return false}
  val deleted=drag.selected
  // Lớp bụi đã mở sẵn, chờ ứng dụng báo đã xóa chữ thật là hiện ra ngay trong khung đó.
  if(!drag.invalid && deleted.isNotBlank()){prepareDust();dustAt=drag.landing
   dust?.let{it.play(deleted);flying.addLast(it);if(flying.size>3)flying.removeFirst().cancel()}
  }else{dust?.cancel();dust=null}
  if(!drag.commit()){dragErase=null;dust?.cancel();dust=null;drag.cancel();return false}
  dragErase=null
  trail.erased=true;erasing=true;touched=true;own=false;resetWords();lastSpace=0
  cancelLesson()
  if(!noLearn && !address){
   val known=drag.around()
   val left=known?.first?:conn.getTextBeforeCursor(48,0)?.toString()
   val right=known?.second?:conn.getTextAfterCursor(24,0)?.toString()
   if(left!=null && right!=null){
    remember(Removed(deleted,left,right,cursorBox?.let{RectF(it)},cursorBase,eraseLeft))
   }
  }
  cursorBox=null
  timer.postDelayed({if(isInputViewShown)toolbar()},50)
  return true
 }
 private fun eraseWords(count:Int,remember:Boolean=false){
  cancelLesson()
  val conn=ic?:return
  if(!conn.getSelectedText(0).isNullOrEmpty())return
  val prefix=conn.getTextBeforeCursor(1024,0)?.toString()?:return
  erasing=true;touched=true;own=false
  val n=InputPolicy.eraseLength(prefix,count)
  if(n==0 || n==1024)return
  conn.beginBatchEdit()
  try{
   if(!conn.finishComposingText())return
   clear();next=false
   if(conn.getTextBeforeCursor(n,0)?.toString()==prefix.takeLast(n) && conn.deleteSurroundingText(n,0)){
    if(remember && !noLearn && !secureField && !address){
     val left=prefix.dropLast(n).takeLast(48)
     val right=conn.getTextAfterCursor(24,0)?.toString()
     if(right!=null){
      remember(Removed(prefix.takeLast(n),left,right))
     }
    }
    trail.erased=true;resetWords();lastSpace=0
   }
  }finally{conn.endBatchEdit();toolbar()}
 }
 private fun back(){
  translation?.let{if(it.upper)directEdit("⌫") else it.input("⌫",options);return}
  cancelLesson();stay=false;loose=false
  forgetting="";touched=true;erasing=true;own=false
  if(next){next=false;toolbar()}
  val u=undo
  if(raw.isNotEmpty()){
   // Xóa đúng một chữ cái đang thấy, không phải một phím đã bấm.
   if(shown.length>slip.length)slip=shown
   lex.erase(raw,shown,options,previous,enabled("valid")).let{(keys,fixed)->raw=keys;literal=fixed}
   if(raw.isEmpty()){ic?.commitText("",1);clear();toolbar()}else{compose();if(field!=null && raw.isNotEmpty()){near=lead+shown;wrote=near;erasing=false;refresh(true)}}
   note("⌫")
  }else if(u!=null && ic?.getTextBeforeCursor(u.first.length,0)?.toString()==u.first){
   undo=null
   if(u===added){
    // Bỏ đúng phần vừa chèn. Không phải từ nào bị chê nên không ghi nhớ gì.
    added=null
    if(ic?.let{replaceTail(it,u.first,u.second)}!=true)sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
    resetWords();lastSpace=0;return
   }
   if(ic?.let{replaceTail(it,u.first,u.second)}!=true)return
   // Trả lại cả câu không dấu: không phải người dùng chê một từ nào, nên không ghi nhớ gì.
   if(u===marked){marked=null;declined=u.second;resetWords();lastSpace=0;return}
   val kept=u.second.substringAfterLast(' ').lowercase()
   rejected.add(kept)
   if(personal){
    Personal.keep(kept)
    // Học lại đúng chữ người dùng muốn thay cho chữ máy đã sửa.
    trail.pop()?.let{Personal.forget(it.before,it.word,kind)}
   }
  }else{undo=null;trail.erased=true;sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)}
  lastSpace=0
 }
 private fun continuePartial(c:Char):Boolean{
  if(!literal || raw.isEmpty())return false
  val keys=lex.resumePartial(shown,c,options,previous,enabled("valid"))?:return false
  literal=false;raw=keys;undo=null;next=false;compose();note(c.toString())
  return true
 }
 private fun type(text:String){
  translation?.let{
   if(it.upper)directEdit(text) else it.input(text,options)
   if(!locked && shift){shift=false;updateCase()}
   return
  }
  dropInvite()
  calm()
  stay=false
  tighten(text)
  val c=text.singleOrNull()
  val now=android.os.SystemClock.uptimeMillis()
  forgetting=""
  val word=raw.isNotEmpty()
  if(field!=null && (c==null || !Address.glue(c,field!!)))keepAddress(true)
  // Bắt đầu một từ: đọc ô nhập một lần, dùng chung cho ngữ cảnh và địa chỉ.
  val seen=if(!direct && raw.isEmpty() && c?.isLetter()==true)nearby() else null
  val plain=!direct && raw.isEmpty() && c!=null && field.let{f->f!=null && Address.glue(c,f) && (if(c.isLetter())seen!=null && Address.inside(seen,f) else glued)}
  if(plain && seen!=null)near=seen
  if(direct || plain){undo=null;if(plain)next=false;ic?.commitText(text,1)}
  else if(c!=null && c.isDigit() && options.vni && !address && tone(c)){}
  else if(c!=null && c.isLetter()){
   if(raw.length>=48)end()
   if(raw.isEmpty()){readContext(seen=seen);resume()}
   if(!continuePartial(c)){next=false;undo=null;raw+=text;compose();note(text)}
  }else if(text==" " && now-lastSpace in 1..400 && enabled("period") && ic?.getTextBeforeCursor(2,0)?.let{it.length==2 && it[0].isLetterOrDigit() && it[1]==' '}==true){
   ic?.deleteSurroundingText(1,0);end(". ");shift=enabled("caps")
  }else{
   val punct=text in listOf(".",",","!","?",":",";")
   if(punct && enabled("smart") && raw.isEmpty() && ic?.getTextBeforeCursor(2,0)?.let{it.length==2 && it[0].isLetterOrDigit() && it[1]==' '}==true){
    // Dấu : và ; có thể mở đầu mặt cười như :)), nên chưa vội bỏ dấu cách phía trước.
    if(text in ":;" && !enabled("space",false))loose=true else ic?.deleteSurroundingText(1,0)
   }
   end(text+if(punct && enabled("space",false))" " else "")
   if((text in listOf(".","!","?") || text==" " && dotted) && !address && enabled("caps"))shift=true
  }
  // Dấu chấm sau một địa chỉ chỉ là hết câu khi có dấu cách theo sau.
  dotted=plain && text=="."
  lastSpace=if(text==" ")now else 0
  if(c?.isLetter()==true && !locked)shift=false
  updateCase()
  if(!plain){
   smile(text)
   if(text=="=" || c?.isDigit()==true || text==")" || text=="%")count()
   if(text in ENDS)look()
  }
  sense(text,plain,word)
 }
 /** Vừa gõ dấu hai chấm hay chấm phẩy sau một dấu cách. Phím kế tiếp là dấu cách thì đúng là dấu câu, lúc đó mới kéo sát vào chữ. */
 private var loose=false
 private fun tighten(text:String){
  if(!loose)return
  loose=false
  if(text!=" " || raw.isNotEmpty())return
  val conn=ic?:return
  val end=conn.getTextBeforeCursor(3,0)?.toString()?:return
  if(end.length==3 && end[0].isLetterOrDigit() && end[1]==' ' && end[2] in ":;"){
   conn.beginBatchEdit();conn.deleteSurroundingText(2,0);conn.commitText(end.substring(2),1);conn.endBatchEdit()
  }
 }
 /** Số trong kiểu VNI: thêm dấu nếu có tác dụng lên chữ đang gõ, không thì là chữ số thường. */
 private fun tone(c:Char):Boolean{
  if(raw.isEmpty())resume()
  if(raw.isEmpty() || raw.length>=48)return false
  if(literal)return continuePartial(c)
  val typed=raw+c
  if(lex.show(typed,options,previous,enabled("valid"))==typed)return false
  next=false;undo=null;raw=typed;compose();note(c.toString())
  return true
 }
 private var shownShift:Boolean?=null
 private var shownLock=false
 private fun updateCase(){
  if(shownShift==shift && shownLock==locked)return
  shownShift=shift;shownLock=locked
  shiftKey?.isActivated=shift;shiftKey?.isSelected=locked;shiftKey?.invalidate()
  shiftKey?.setTextColor(if(skin.metal)Skin.ARROW else if(shift)0xff2581fc.toInt() else if(dark)-1 else 0xff26282c.toInt())
  // Kiểu thanh kim loại in hoa cố định như phím thật, phím Shift cho biết đang viết hoa hay không.
  val upper=shift || skin.metal
  for(key in letters){
   val label=if(upper)key.tag.toString().uppercase() else key.tag.toString()
   if(!label.contentEquals(key.text))key.text=label
  }
 }
 private fun action(k:String){
  if(translation!=null && k=="↵"){
   settleNow()
   if(translation?.dirty==true){Toast.makeText(this,"Đang dịch, đợi kết quả trước khi gửi",0).show();return}
   sent=true
   if(!sendDefaultEditorAction(true)){translation?.focusTop();directEdit("\n");sent=false}
   timer.postDelayed(observeEditor,150)
   return
  }
  removed.clear()
  val returnToLetters=quickSymbols && symbols && k.length==1 && k !in "⌫↵⇧☺"
  if(k in listOf("ABC","!#1","grid"))quickSymbols=false
  when(k){
   "⇧"->{val t=android.os.SystemClock.uptimeMillis();locked=!locked && t-lastShift<350;shift=locked || !shift;lastShift=t;updateCase()}
   "⋯"->{more=!more;toolbar()}
   "tone"->{manualTools=false;more=false;toolbar();showClips();mark(true)}
   "⌫"->back()
   "↵"->{calm();keepAddress(true);end();if(!sendDefaultEditorAction(true)){
    sendKeyChar('\n')
    if(!direct && enabled("caps") && (currentInputEditorInfo?.inputType?:0) and TYPE_TEXT_FLAG_CAP_SENTENCES!=0){shift=true;updateCase()}
   }}
   "!#1"->if(emoji)root.turn(false) else flip()
   "123","ABC"->if(emoji)root.turn(false) else flip()
   "grid"->{horizontalDigits=!horizontalDigits;symbolPage=0;drawBoard()}
   "1/2","2/2"->{symbolPage=1-symbolPage;drawBoard()}
   "☺"->root.turn(!emoji)
   "⚙"->{end();startActivity(Intent(this,Settings::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
   "⌨"->openPicker()
   "mic"->speak()
   "edit"->open("edit")
   "snip"->open("snip")
   "float"->float(!floating)
   "size"->resizeKeys()
   "flag"->{end();startActivity(Intent(this,Settings::class.java).putExtra("page","report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))}
   "▣"->{if(!secureField){end();panelOpen=true;drawBoard()}}
   "◀","▶"->{end();sendDownUpKeyEvents(if(k=="◀")21 else 22)}
   "Space"->type(" ")
   else->type(if(k.length==1 && shift)k.uppercase() else k)
  }
  if(returnToLetters){symbols=false;quickSymbols=false;drawBoard()}
 }
 private fun open(name:String){
  if(secureField && name!="edit")return
  end();manualTools=false;panel=name;drawBoard();showClips()
 }
 // ----- Dòng sáng khi nói: chữ mới chờ giọt sáng bay tới rồi mới vào ô. -----
 private var voice:VoicePanel?=null
 private var voiceTrack=false
 private var voiceCaret:RectF?=null
 private var voiceShown=""
 private var voiceDue:String?=null
 private var voiceFlow:VoiceFlow?=null
 /** Cỡ chữ so với chiều cao con trỏ, đo từ chính ô đang gõ. */
 private var voiceSize=.72f
 /** Mép trái của chữ trong ô, là chỗ trái nhất con trỏ từng đứng trong lượt nói này. */
 private var voiceLeft=Float.MAX_VALUE
 /** Con trỏ trước khi thêm chữ và phần vừa thêm, để đo cỡ chữ thật. */
 private var voiceProbe:Pair<RectF,String>?=null
 /** Kiểu Nét sáng: đã viết tới đâu trong [voiceDue] và mỗi nhịp viết mấy chữ cái. */
 private var voiceAt=0
 private var voiceStep=1
 private var voiceNib=false
 /** Phần đã hiện mà chưa chốt, ngay sau khi câu trước nó được chốt. */
 private var voiceKept=""
 private val voicePen=Runnable{voiceStroke()}
 private val voiceLate=Runnable{voiceSettle()}
 private fun voiceBegin(){
  voiceShown="";voiceCaret=null;voiceProbe=null;voiceLeft=Float.MAX_VALUE;voiceNib=false;voiceKept=""
  if(voiceTrack || !motion || secureField || idx("voiceStyle")==FlowCurve.OFF || !android.animation.ValueAnimator.areAnimatorsEnabled())return
  val conn=ic?:return
  aimedField=null
  val ask=InputConnection.CURSOR_UPDATE_IMMEDIATE or InputConnection.CURSOR_UPDATE_MONITOR
  voiceTrack=android.os.Build.VERSION.SDK_INT>=33 && conn.requestCursorUpdates(ask or InputConnection.CURSOR_UPDATE_FILTER_INSERTION_MARKER or InputConnection.CURSOR_UPDATE_FILTER_EDITOR_BOUNDS) || conn.requestCursorUpdates(ask)
 }
 private fun voiceEnd(){
  voiceSettle();voice=null;voiceCaret=null;voiceShown="";voiceFlow?.cancel();voiceFlow=null
  if(voiceTrack){voiceTrack=false;ic?.requestCursorUpdates(0)}
 }
 private fun voiceApply(text:String){
  val was=voiceCaret
  voiceProbe=if(was!=null && text.length>voiceShown.length && text.startsWith(voiceShown))was to text.substring(voiceShown.length) else null
  voiceCaret=null;voiceShown=text;ic?.setComposingText(clean(text),1)}
 /** Đưa ngay chữ đang chờ giọt sáng vào ô. */
 private fun voiceSettle(){timer.removeCallbacks(voiceLate);timer.removeCallbacks(voicePen);voiceDue?.let{voiceDue=null;voiceApply(it)}}
 /** Viết dần chữ thật vào ô, ngòi sáng chạy theo con trỏ nên không bao giờ lệch hay chồng chữ. */
 private fun voiceWrite(text:String){
  timer.removeCallbacks(voicePen)
  // Sau khi chốt một câu, phần nói tiếp đã hiện từ trước thì vào ngay một lượt, chỉ từ mới mới viết dần.
  val was=voiceShown.ifEmpty{voiceKept};voiceKept=""
  if(!text.startsWith(was))voiceFlow?.rub()
  voiceAt=FlowCurve.from(was,text)
  if(voiceAt>=text.length){voiceDue=null;voiceNib=false;voiceApply(text);return}
  voiceStep=maxOf(1,(text.length-voiceAt+FlowCurve.BEATS-1)/FlowCurve.BEATS)
  voiceDue=text;voiceNib=true;voiceCaret?.let(::voiceTrace);voiceStroke()
 }
 private fun voiceStroke(){
  val text=voiceDue?:return
  voiceAt=minOf(text.length,voiceAt+voiceStep)
  if(voiceAt==text.length)voiceDue=null else timer.postDelayed(voicePen,(FlowCurve.BEAT*animScale()).toLong())
  voiceApply(text.substring(0,voiceAt))
 }
 private fun voiceTrace(caret:RectF){
  val host=window?.window?.decorView as? ViewGroup?:return
  if(seen(caret,host))(voiceFlow?:VoiceFlow(host,dark).also{voiceFlow=it}).write(caret)
 }
 private fun voicePart(text:String){
  if(voiceTrack && idx("voiceStyle")==FlowCurve.STROKE){voiceWrite(text);return}
  // Chữ mới tới sớm hơn giọt sáng của chữ trước thì chữ trước vào ô luôn, không bao giờ chậm quá một nhịp.
  val waiting=voiceDue;val caret=voiceCaret
  voiceSettle()
  val from=voice?.source();val host=window?.window?.decorView as? ViewGroup
  val fresh=FlowCurve.fresh(voiceShown,text)
  if(waiting!=null || !voiceTrack || caret==null || from==null || host==null || fresh.isEmpty() || !seen(caret,host)){voiceApply(text);return}
  val layer=voiceFlow?:VoiceFlow(host,dark).also{voiceFlow=it}
  if(!layer.launch(from,voiceSpots(fresh,caret,from.y)){if(voiceDue===text)voiceSettle()}){voiceApply(text);return}
  voiceDue=text;timer.postDelayed(voiceLate,(FlowCurve.LAND*1000*animScale()).toLong()+140)
 }
 private fun voiceSpots(words:List<String>,caret:RectF,floor:Float):List<RectF>{
  val field=aimedField?.takeIf{it.width()>dp(40) && it.left<=caret.left+dp(4) && it.right>=caret.left-dp(4)}
  val side=dp(16).toFloat();val tall=caret.height()
  // Lề phải coi như bằng lề trái. Chưa biết lề thật thì dùng mép ô.
  val edge=field?.left?:minOf(side,caret.left);val left=minOf(voiceLeft,caret.left).takeIf{it<edge+dp(40)}?.coerceAtLeast(edge)?:edge
  val right=field?.let{it.right-(left-edge)}?:(resources.displayMetrics.widthPixels-side)
  val type=currentInputEditorInfo?.inputType?:0
  val wrap=type and TYPE_MASK_CLASS!=TYPE_CLASS_TEXT || type and (TYPE_TEXT_FLAG_MULTI_LINE or TYPE_TEXT_FLAG_IME_MULTI_LINE)!=0
  val pen=android.graphics.Paint().apply{textSize=tall*voiceSize}
  val low=minOf(field?.bottom?:floor,floor)-tall
  return FlowCurve.spots(words.map{pen.measureText(it)},caret.left,caret.top,tall,pen.measureText(" "),left,right,wrap,voiceShown.isNotEmpty())
   .map{(x,y,w)->val t=minOf(y,maxOf(caret.top,low));RectF(x,t,x+w,t+tall)}
 }
 private fun voiceDone(said:String){
  voiceSettle()
  voiceKept=if(said.isBlank())"" else FlowCurve.after(voiceShown,said)
  voiceCaret=null;voiceShown=""
  // Phần nói tiếp được đặt lại ngay trong cùng lượt này, gom lại để ô nhập không vẽ lúc còn thiếu chữ.
  if(voiceKept.isNotEmpty())ic?.let{c->if(c.beginBatchEdit())timer.post{c.endBatchEdit()}}
  spoken(said)
 }
 /** Câu vừa nói xong. Rỗng nghĩa là không nghe được gì, chữ tạm nếu có thì giữ lại. */
 private fun spoken(said:String){
  val conn=ic?:return
  if(said.isBlank()){conn.finishComposingText();return}
  val text=Spoken.clean(said,shift)
  val before=conn.getTextBeforeCursor(1,0)?.toString().orEmpty()
  conn.commitText(text+if(text.endsWith("\n"))"" else " ",1)
  shift=enabled("caps") && text.trimEnd(' ').lastOrNull() in listOf('.','?','!','\n') && before.isNotEmpty()
  resetWords()
 }
 private fun press(code:Int,meta:Int=0){
  val now=android.os.SystemClock.uptimeMillis()
  for(a in 0..1)ic?.sendKeyEvent(KeyEvent(now,now,a,code,0,meta,KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
 }
 private fun shiftHeld(on:Boolean){
  val now=android.os.SystemClock.uptimeMillis()
  ic?.sendKeyEvent(KeyEvent(now,now,if(on)KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP,KeyEvent.KEYCODE_SHIFT_LEFT,0,if(on)KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0,KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
 }
 private fun move(k:String,meta:Int){
  translation?.let{if(!it.upper){it.move(k,meta!=0);return}}
  press(when(k){
  "left"->KeyEvent.KEYCODE_DPAD_LEFT;"right"->KeyEvent.KEYCODE_DPAD_RIGHT;"up"->KeyEvent.KEYCODE_DPAD_UP
  "down"->KeyEvent.KEYCODE_DPAD_DOWN;"home"->KeyEvent.KEYCODE_MOVE_HOME;else->KeyEvent.KEYCODE_MOVE_END},meta)
 }
 private fun editing(k:String,marking:Boolean){
  // Ô nhập chỉ bôi đen khi thấy phím Shift được giữ thật, cờ đi kèm phím mũi tên là chưa đủ.
  if(marking && k in listOf("left","right","up","down","home","end")){shiftHeld(true);move(k,KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON);shiftHeld(false);root.let{buzz(it,Haptics.Event.KEY)};return}
  val ctrl=KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
  root.let{buzz(it,Haptics.Event.KEY)}
  when(k){
   "left","right","up","down","home","end"->move(k,0)
   "undo"->press(KeyEvent.KEYCODE_Z,ctrl);"redo"->press(KeyEvent.KEYCODE_Z,ctrl or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
   "cut"->ic?.performContextMenuAction(android.R.id.cut);"copy"->ic?.performContextMenuAction(android.R.id.copy)
   "paste"->ic?.performContextMenuAction(android.R.id.paste);"all"->ic?.performContextMenuAction(android.R.id.selectAll)
   "del"->press(KeyEvent.KEYCODE_DEL);"enter"->press(KeyEvent.KEYCODE_ENTER)
   "proof"->{panelOpen=false;drawBoard();proof()}
   "close"->{panelOpen=false;drawBoard();showClips()}
  }
 }
 /** Đổi giữa bảng chữ và bảng số, ký hiệu. */
 private fun flip(){end();quickSymbols=false;symbols=!symbols;horizontalDigits=false;symbolPage=0;drawBoard()}
 /** Nhấn giữ phím 1# là nói. Ô mật khẩu hoặc máy không nghe được thì chạm vẫn mở ký hiệu như phím thường. */
 private val hears get()=!secureField && (Giong.has(this) || VoicePanel.available(this))
 private fun speak(){
  if(secureField)return
  end()
  when{
   !Giong.has(this) && !VoicePanel.available(this)->Toast.makeText(this,"Máy không có bộ nhận giọng nói",Toast.LENGTH_SHORT).show()
   !VoicePanel.allowed(this)->startActivity(Intent(this,AskMic::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
   else->open("voice")
  }
 }
 private fun row(h:Int):LinearLayout{
  val l=LinearLayout(this).apply{gravity=Gravity.CENTER}
  root.addView(l,LinearLayout.LayoutParams(-1,dp(h)));return l
 }
 /** Việc của phím Enter mà ứng dụng yêu cầu. Ô nhiều dòng cấm thực hiện thì Enter chỉ xuống dòng. */
 private fun enterAction()=(currentInputEditorInfo?.imeOptions?:0).let{if(it and EditorInfo.IME_FLAG_NO_ENTER_ACTION!=0)0 else it and EditorInfo.IME_MASK_ACTION}
 private fun key(l:LinearLayout,k:String,w:Float=1f,tool:Boolean=false,choose:(()->Unit)?=null,hold:(()->Unit)?=null){
  val alpha=k.length==1 && k[0] in 'a'..'z'
  val special=k in listOf("⇧","⌫","↵","!#1","ABC","1/2","2/2","grid")
  val dismiss=tool && k=="×" && choose!=null
  val modeKey=k=="ABC" || k=="!#1"
  val metal=skin.metal && !tool
  val icon=when{
   dismiss->"close"
   choose!=null->""
   tool && (k in listOf("✓","▣","⚙","⋯") || k.length>2)->k
   k=="↵" && enterAction() in listOf(3,4)->""
   k in listOf("⇧","⌫","↵")->k
   else->""
  }
  val v=KeyFace(this,icon,dark).apply{
   label=if(dismiss)"Đóng" else when(k){"grid"->if(horizontalDigits)"Cụm số bên phải" else "Hàng số ngang";"⋯"->"Công cụ khác";"mic"->"Nói để gõ";"edit"->"Chỉnh văn bản";"snip"->"Mẫu câu";"float"->"Bàn phím nổi";"size"->"Chỉnh cỡ bàn phím";"tone"->"Thêm dấu";"flag"->"Báo lỗi gõ";"✓"->"Kiểm tra chính tả";"▣"->"Bộ nhớ tạm";"Space"->"Dấu cách";"⌨"->"Chọn bàn phím";"⚙"->"Cài đặt";"⌫"->"Xóa";"⇧"->"Shift";"↵"->"Enter";"!#1"->"Bàn phím ký hiệu";"ABC"->"Bàn phím chữ";"1/2"->"Trang ký hiệu một";"2/2"->"Trang ký hiệu hai";else->k}
   if(metal)crown=this@Board.crown
   glassSpring=if(skin.kind==Skin.GLASS && !skin.eco)skin.spring else -1f
   tag=k;gravity=Gravity.CENTER;isSingleLine=true
   if(k=="grid"){isSingleLine=false;maxLines=2}
   text=when(k){"!#1"->"1#";"grid"->"1 2\n3 4";"Space"->"";"↵"->when(enterAction()){3->"⌕";4->"➤";else->k};else->k}
   includeFontPadding=false;press=this@Board.press;plain=skin.kind==Skin.SAMSUNG && skin.photo==null
   setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,when{
    metal && (alpha || k==".")->25.5f
    metal && k in listOf("ABC","!#1")->20.5f
    metal && k.length==1 && k !in "⇧⌫↵,"->22f
    k=="grid"->10f
    choose!=null->16f
    k in listOf("ABC","!#1","1/2","2/2")->16.5f;tool->21f;k.first().isDigit()->18.5f
    k==","->29f;k=="."->18f;else->21f})
   typeface=Typeface.create("sans-serif",Typeface.NORMAL)
   setTextColor(skin.ink);skin.glow(this)
   if(choose!=null)ellipsize=android.text.TextUtils.TruncateAt.END
   if(!tool){
    // Ô mật khẩu: viền xanh mờ để biết đang ở chế độ kín, không học và không gợi ý.
    background=skin.Key(this,special,secureField,px(if(split)12 else 8).toFloat()*skin.gapX,px(17).toFloat()*skin.gapY,px(16).toFloat())
    // Không có hàng số thì giữ phím q tới p để gõ số.
    if(alpha && bare){legend=InputPolicy.digit(k[0]);aside=true;if(legend.isNotEmpty())label="$k, giữ để gõ số $legend"}
    if(metal){
     setPadding(0,(crown*.62f).toInt(),0,0)
     berry(k)
    }else setPadding(0,if(legend.isEmpty())0 else dp(9),0,0)
   }
  }
  if(k=="⇧")shiftKey=v
  if(alpha && choose==null)letters.add(v)
  if(k=="Space" && choose==null)spaces.add(v)
  if(k=="⌫" && choose==null)eraseKey=v
  if(k=="." && choose==null)dotKey=v
  var moved=false
  var startX=0f
  val flick=Flick(resources.displayMetrics.density)
  var steps=0
  var startTime=0L
  /** Câu hỏi đang có lúc chạm. Gợi ý của nó tới sau khi chạm vẫn dùng được, của câu khác thì không. */
  var asked:Ask?=null
  fun offered()=if(asked!=null && ask===asked && fresh)v.prediction else ""
  var target=k
  var vertical=0f;var tracking=false
  var pad:TextView?=null
  var edge=""
  val glide=object:Runnable{
   override fun run(){
    if(tracking && edge.isNotEmpty() && v.isPressed && v.isAttachedToWindow && isInputViewShown){
     move(edge,0);v.postDelayed(this,115)
    }
   }
  }
  fun stopPad(){v.removeCallbacks(glide);edge="";pad?.let{root.overlay.remove(it)};pad=null;tracking=false}
  fun startPad(){
   if(translation==null)end();tracking=true;buzz(v,Haptics.Event.ARM)
   pad=TextView(this).apply{
    text="↕    Trackpad    ↔";gravity=Gravity.CENTER;textSize=18f
    setTextColor(skin.ink);setBackgroundColor(if(skin.dark)0xe5101318.toInt() else 0xeff7f8fa.toInt())
    measure(View.MeasureSpec.makeMeasureSpec(root.width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(root.height,View.MeasureSpec.EXACTLY))
    layout(0,0,root.width,root.height);root.overlay.add(this)
   }
  }
  var swiping=false
  var repeating=false
  var holds=false
  val openTools=Runnable{
   if(v.isPressed && v.isAttachedToWindow && !moved){
    moved=true;waiting=null
    when{
     modeKey->speak()
     k=="Space" && enabled("trackpad") ->startPad()
     k=="Space"->{end();languages=true;manualTools=true;toolbar();showClips()}
     else->toggleTools()
    }
   }
  }
  if(modeKey && !secureField){
   val mic=k=="!#1" && hears
   v.label=if(mic)"Số và ký hiệu, giữ để nói" else if(k=="ABC")"Bàn phím chữ, giữ để nói" else "Số và ký hiệu"
   v.voice=mic
   v.gleam=v.voice && motion
   v.setOnLongClickListener{speak();true}
  }
  if(k=="Space" && !secureField && !numeric)v.label=if(enabled("trackpad"))"Giữ để bật trackpad, vuốt ngang để đi theo từ" else "Dấu cách, giữ để chọn kiểu gõ"
  if(k=="," && !tool && enabled("tools")){
   v.label="Dấu phẩy, giữ để mở tiện ích"
   v.setOnLongClickListener{toggleTools();true}
  }
  // Giữ phím chữ để gõ số in ở góc phím.
  val holdAlt=Runnable{
   if(v.isPressed && v.isAttachedToWindow && !moved){moved=true;waiting=null;buzz(v,Haptics.Event.KEY);if(hold!=null)hold() else type(v.legend)}
  }
  var anchor=0f
  val repeat=object:Runnable{override fun run(){if(v.isPressed && v.isAttachedToWindow){repeating=true;moved=true;back();v.postDelayed(this,65)}}}
  val letter=alpha && choose==null
  var sourceDrag:OfflineTranslation?=null
  var sourceDirection=0
  fun sourceSwipe(dx:Float,rise:Float,release:Boolean,cancel:Boolean):Boolean{
   val job=translation
   val drag=sourceDrag
   if(drag!=null && (drag!==job || drag.upper || cancel)){
    drag.erase.cancel();sourceDrag=null;sourceDirection=0
    sourceView?.update();return true
   }
   if(job==null || job.upper || secureField || cancel || tool || repeating || emoji)return false
   val eraseKey=k=="⌫"
   if(!eraseKey && !(berrySwipe && !numeric && (letter || k.length==1 && k !in "⇧↵☺")))return false
   val threshold=dp(if(eraseKey)36 else RUB_START)
   if(drag==null){
    if(moved || kotlin.math.abs(dx)<threshold || kotlin.math.abs(dx)<=1.65f*kotlin.math.abs(rise) || eraseKey && dx>0)return false
    sourceDrag=job;sourceDirection=if(dx<0)-1 else 1
    moved=true;waiting=null;v.removeCallbacks(repeat);v.removeCallbacks(holdAlt);v.removeCallbacks(openTools)
    hints?.release(v,false,0f);fx?.release(v,true)
   }
   val distance=sourceDirection*dx
   val count=if(distance<threshold)0 else if(eraseKey)eraseCount(distance) else 1
   if(release){
    val restore=sourceDirection>0
    sourceDrag=null;sourceDirection=0;job.erase.cancel()
    if(count==0 || !job.deleteGesture(count,restore))sourceView?.update()
    fx?.tell(v,"")
   }else if(count!=steps){
    steps=count
    val n=job.erase.show(job.draft,if(sourceDirection<0)count else 0)
    sourceView?.update();buzz(v,Haptics.Event.STEP)
    fx?.tell(v,when{count==0->"Thả để hủy";sourceDirection>0->"Khôi phục";n>0->"Xóa $n từ";else->""})
   }
   return true
  }
  var rubbing=false
  fun rubbable()=translation?.upper!=false && letter && !moved && berrySwipe && !tool && languageAllowed && !secureField && !numeric && !emoji && !symbols && !flick.held
  val digit=k.length==1 && k[0].isDigit() && choose==null && !tool
  /** Vuốt dọc trên hàng số: lên thì gọi thanh dán, xuống thì ẩn thanh đang hiện. */
  fun shelved():Boolean{
   if(!(digit || (bare && letter && v.legend.isNotEmpty())) || moved || numeric || emoji || secureField || panelOpen || sizer!=null)return false
   val side=1.45f*kotlin.math.abs(flick.dx)
   val up=translation==null && (digit || offered().isEmpty()) && flick.rise>dp(20) && flick.rise>side
   val down=!up && -flick.rise>dp(20) && -flick.rise>side && (clipBar?.clipping==true || translation!=null && shelfPinned)
   if(!up && !down)return false
   moved=true;waiting=null;v.removeCallbacks(holdAlt);v.removeCallbacks(openTools);fx?.release(v,true)
   buzz(v,Haptics.Event.STEP)
   if(up)callClips() else{
    if(translation!=null){settleNow();leaveTranslation()}
    tuckClips()
   }
   return true
  }
  var tap:FloatArray?=null
  val commit={if(!moved){moved=true;v.removeCallbacks(openTools);v.removeCallbacks(holdAlt);v.performClick()}}
  v.setOnClickListener{if(choose!=null){
    if(dismiss && l===bar && !secureField && !noLearn && inlineViews.isEmpty())closing?.play(l,motion,skin.strip)
    choose()
   } else{struck=tap;tap=null;action(target);struck=null}}
  v.setOnTouchListener{_,event->
   when(event.actionMasked){
    MotionEvent.ACTION_DOWN->{
     waiting?.invoke();waiting=null
     // Phím mới tới giữa lúc đang vuốt hoặc đang dán: chốt việc cũ trước.
     if(rub!=Rub.NONE)rubEnd(if(rub==Rub.BACK)1e4f else -1e4f,true)
     settleNow();genie?.hurry();coach?.touch()
     // Sắp có chữ mới ở chỗ vừa xóa: hạt còn dính phải bong ra ngay và nhạt đi để không che chữ.
     if(k!="⌫" && flying.isNotEmpty()){flying.forEach{it.hurry()}}
     // Tọa độ trên màn hình: tọa độ trong phím bị xê dịch khi phím đang nhún.
     vertical=event.rawY;tracking=false;anchor=event.rawX;startX=event.rawX;startTime=event.eventTime;asked=if(choose==null && !tool)ask else null;steps=0
     flick.start(event.rawX,event.rawY,event.eventTime)
     target=if(letter)aimed(v,event.x,event.y) else k
     tap=if(letter && !direct && !secureField && !options.vni)fits(v,event.x,event.y,event.eventTime) else null
     if(k=="⌫" && languageAllowed && !secureField && translation?.upper!=false){
      cancelErase();eraseLeft=-1f;trackingErase=true
      if(motion)ic?.requestCursorUpdates(InputConnection.CURSOR_UPDATE_IMMEDIATE)
     }
     swiping=false;repeating=false;moved=false;v.isPressed=true;v.touchFeedback(true,motion)
     if(motion && skin.kind==Skin.GLASS && !tool && !secureField && press!=PressLayer.OFF && press!=PressLayer.GLOW)fx?.play(PressLayer.GLOW,v,event.x,event.y,"")
     if(motion && !tool)fx?.play(if(secureField && press==PressLayer.BUBBLE)PressLayer.GLOW else press,v,event.x,event.y,if(k.length==1 && k !in "⌫⇧↵")v.text.toString() else "",true)
     if(choose==null && !tool && (k=="Space" || k.length==1 && k !in "⇧↵"))waiting=commit
     holds=(translation==null || k=="Space" && enabled("trackpad")) && !tool && (k=="," && enabled("tools") || !secureField && (modeKey || k=="Space" && !emoji && !numeric && (enabled("trackpad") || languageAllowed)))
     if(holds)v.postDelayed(openTools,420)
     if(v.legend.isNotEmpty() || hold!=null)v.postDelayed(holdAlt,if(hold!=null)500 else 400)
     // Phím micro không kêu, để tiếng phím không lọt vào câu nói.
     if(!noLearn && !tool && !v.voice)sounds.play(target)
     buzz(v,Haptics.Event.KEY)
     if(k=="⌫")v.postDelayed(repeat,390)
    }
    MotionEvent.ACTION_MOVE->{
     if(motion && !tool && !secureField && skin.kind==Skin.GLASS && press!=PressLayer.OFF &&
       event.eventTime-shineAt>55 && kotlin.math.abs(event.rawX-shineX)>dp(9)){
      shineAt=event.eventTime;shineX=event.rawX;fx?.play(PressLayer.GLOW,v,event.x,event.y,"")
     }
     val before=flick.held
     val crossed=flick.move(event.rawX,event.rawY,event.eventTime)
     val side=kotlin.math.abs(flick.dx)
     if(kotlin.math.abs(flick.rise)>dp(10) || side>dp(10)){v.removeCallbacks(holdAlt);v.removeCallbacks(openTools);holds=false}
     if(translation?.upper==false && k=="⌫" && !repeating && !moved && flick.dx< -dp(10)){
      v.removeCallbacks(repeat);v.postDelayed(repeat,390)
     }
     if(sourceSwipe(flick.dx,flick.rise,false,false))return@setOnTouchListener true
     if(shelved())return@setOnTouchListener true
     if(rubbing && rub==Rub.NONE)return@setOnTouchListener true
     if(rubbing || rubbable()){
      if(rubMove(v,flick.dx,flick.rise)){
       if(!rubbing){rubbing=true;moved=true;waiting=null;v.removeCallbacks(holdAlt);v.removeCallbacks(openTools);hints?.release(v,false,0f);fx?.release(v,true)}
       return@setOnTouchListener true
      }
     }
     if(offered().isNotEmpty() && !moved && !secureField && (!direct || translation!=null)){
      if(crossed!=0)buzz(v,if(crossed>0)Haptics.Event.ARM else Haptics.Event.DISARM)
      // Mới nhích lên đã dựng hình của từ, chạm gõ bình thường thì không tốn gì.
      if(flick.rise>dp(2))hints?.touch(v)
      if(flick.held && !before)fx?.release(v,true)
      hints?.drag(v,flick)
     }
     if(k=="Space" || k=="⌫"){
     val dx=event.rawX-anchor
     if(k=="Space" && !languages && !emoji && !numeric && !secureField){
      val dy=event.rawY-vertical
      if(tracking){
       val sx=dp(10);val sy=dp(17)
       val nx=(dx/sx).toInt().coerceIn(-10,10);val ny=(dy/sy).toInt().coerceIn(-6,6)
       repeat(kotlin.math.abs(ny)){move(if(ny>0)"down" else "up",0)}
       repeat(kotlin.math.abs(nx)){move(if(nx>0)"right" else "left",0)}
       anchor+=nx*sx;vertical+=ny*sy
       // Sát mép dưới không còn chỗ kéo tiếp. Giữ ở mép để đi tiếp từng dòng.
       val direction=when{
        event.y>=v.height+dp(3)->"down"
        event.y+v.top+(v.parent as View).top<dp(10)->"up"
        event.rawX<dp(12)->"left"
        event.rawX>resources.displayMetrics.widthPixels-dp(12)->"right"
        else->""
       }
       if(direction!=edge){
        v.removeCallbacks(glide);edge=direction
        if(edge.isNotEmpty())v.postDelayed(glide,380)
       }
      }else if(kotlin.math.abs(dx)>=dp(23) && kotlin.math.abs(dx)>kotlin.math.abs(dy)){
       if(!moved){waiting=null;if(translation==null)end()}
       moved=true
       val count=(dx/dp(23)).toInt().coerceIn(-6,6)
       repeat(kotlin.math.abs(count)){move(if(dx>0)"right" else "left",KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)}
       anchor+=count*dp(23);vertical=event.rawY
       taught(Act.CURSOR)
      }
     }
     // Ngón tay đã nhích sang trái thì chưa tính là giữ phím, để kéo chậm không xóa nhầm từng chữ.
     if(translation?.upper!=false && k=="⌫" && !repeating && !moved && dx< -dp(10)){v.removeCallbacks(repeat);v.postDelayed(repeat,390)}
     if(translation?.upper!=false && k=="⌫" && dx<= -dp(36) && languageAllowed && !secureField && !repeating){
      v.removeCallbacks(repeat)
      swiping=true;moved=true
     }
     if(swiping){
      val now=eraseCount(startX-event.rawX)
      if(now!=steps){
       val confirmed=previewErase(now)
       steps=now;buzz(v,Haptics.Event.STEP)
       fx?.tell(v,if(confirmed>0)"Xóa $confirmed từ" else "Thả để hủy")
      }
     }
    }
    }
    MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_UP->{
     // Máy bận thì lệnh giữ phím tới trễ hơn lúc nhấc tay: vẫn tính là giữ, không gõ ra ký tự.
     if(holds && event.actionMasked==MotionEvent.ACTION_UP && event.eventTime-startTime>=420)openTools.run()
     if(tracking)stopPad()
     if(k=="Space" && !moved && !secureField && !numeric && !emoji && event.actionMasked==MotionEvent.ACTION_UP &&
        kotlin.math.abs(event.rawX-anchor)>=dp(23) && kotlin.math.abs(event.rawX-anchor)>kotlin.math.abs(event.rawY-vertical)){
      waiting=null;moved=true;if(translation==null)end();move(if(event.rawX>anchor)"right" else "left",KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)
     }
     v.removeCallbacks(repeat);v.isPressed=false;v.touchFeedback(false,motion)
     fx?.release(v);if(k=="⌫")fx?.tell(v,"")
     val done=event.actionMasked==MotionEvent.ACTION_UP
     v.removeCallbacks(openTools);v.removeCallbacks(holdAlt)
     if(!moved)waiting=null
     flick.move(event.rawX,event.rawY,event.eventTime)
     if(sourceSwipe(flick.dx,flick.rise,true,!done))return@setOnTouchListener true
     if(done && shelved())return@setOnTouchListener true
     // Búng rất nhanh thì điểm đầu tiên vượt ngưỡng có thể chính là lúc nhấc tay.
     if(!rubbing && done && rubbable() && rubMove(v,flick.dx,flick.rise)){rubbing=true;moved=true;waiting=null}
     if(rubbing){
      rubbing=false
      if(rub!=Rub.NONE){if(done)rubMove(v,flick.dx,flick.rise);rubEnd(flick.dx,done)}
      hints?.release(v,false,0f)
      return@setOnTouchListener true
     }
     if(rubAsked){rubReset();if(dragErase==null)cancelErase()}
     val offered=offered()
     if(done && !moved && translation==null && berrySwipe && bare && k=="." && !tool && !secureField && !symbols && !emoji && !numeric &&
        BerryRules.swipe(flick.dx/resources.displayMetrics.density,-flick.rise/resources.displayMetrics.density)==BerryRules.Swipe.DELETE){
      root.turn(true);return@setOnTouchListener true
     }
     if(done && !moved && translation?.upper!=false && berrySwipe && !tool && languageAllowed && !secureField && !numeric && !emoji &&
      (letter || k.length==1 && k !in "⌫↵⇧☺") && event.eventTime-startTime<650){
      val d=resources.displayMetrics.density
      // Phím số và dấu chỉ nhận vuốt xuống, để vuốt ngang trên hàng số vẫn mở emoji như cũ.
      val swipe=BerryRules.swipe(flick.dx/d,-flick.rise/d).let{if(letter || symbols || it==BerryRules.Swipe.SYMBOLS)it else BerryRules.Swipe.TAP}
      if(swipe!=BerryRules.Swipe.TAP){
       hints?.release(v,false,0f)
       when(swipe){
        BerryRules.Swipe.DELETE->eraseWords(1,true)
        BerryRules.Swipe.RESTORE->restoreWord()
        BerryRules.Swipe.SYMBOLS->changeSymbols()
        else->Unit
       }
       return@setOnTouchListener true
      }
     }
     val chosen=done && !moved && offered.isNotEmpty() && flick.picks() && (!direct || translation!=null) && !secureField
     hints?.release(v,chosen,if(chosen)flick.speed else 0f)
     if(translation?.upper!=false && done && k=="⌫" && languageAllowed && !secureField && !repeating && startX-event.rawX>=dp(36)){swiping=true;moved=true}
     if(k=="⌫"){
      if(done && swiping && startX-event.rawX>=dp(36)){if(finishErase())taught(Act.DRAG)}
      else cancelErase()
     }
     if(done && !moved){
      if(chosen){if(translation!=null){translation?.accept(offered);if(!locked){shift=false;updateCase()}} else if(k=="Space"){end(" ",choice=resolve(" ",null).alternative?.takeIf{it==offered},fromFlick=true);lastSpace=0;if(!locked){shift=false;updateCase()}} else pick(offered);taught(Act.HINT)} else{v.performClick();if(coach!=null && !tool && choose==null && !(coach?.step?.act==Act.MATH && total.isNotEmpty()))coach?.again()}
     }}
   };true
  }
  l.addView(v,LinearLayout.LayoutParams(0,-1,w))
 }
 private fun eraseCount(way:Float)=(way/dp(36)).toInt().coerceIn(0,8)
 private val point=FloatArray(2)
 /** Đổi tọa độ trong phím (kể cả lúc phím đang thu nhỏ) sang tọa độ bàn phím. */
 private fun spot(v:View,x:Float,y:Float):FloatArray{
  point[0]=x;point[1]=y
  v.matrix.mapPoints(point)
  val row=v.parent as? View
  point[0]+=v.left+(row?.left?:0);point[1]+=v.top+(row?.top?:0)
  return point
 }
 /** Chạm sát mép giữa hai phím thì chọn phím hợp với phần đã gõ. Chạm giữa phím luôn giữ nguyên. */
 private val adapt by lazy{getSharedPreferences("adapt",0)}
 /** Độ lệch chạm của màn hình đang dùng, giữ trong bộ nhớ và chỉ ghi khi ẩn bàn phím. */
 private class Bias(var samples:Int,var x:Float,var y:Float)
 private val zones=mutableMapOf<String,Bias>()
 private fun saveTouch(){
  if(zones.isEmpty())return
  val edit=adapt.edit()
  for((zone,b) in zones)edit.putInt(zone,b.samples).putFloat(zone+"X",b.x).putFloat(zone+"Y",b.y)
  zones.clear()
  edit.apply()
 }
 private fun bias(x:Float,own:String):Bias?{
  if(!personal || quiet || secureField || address || !enabled("aim"))return null
  val now=InputPolicy.touchZone(wide,split,x>=root.width/2f,own)
  return zones.getOrPut(now){Bias(adapt.getInt(now,0),adapt.getFloat(now+"X",0f),adapt.getFloat(now+"Y",0f))}
 }
 /** Điểm chạm đã trừ độ lệch quen tay. */
 private fun steady(v:View,b:Bias?,s:FloatArray)=if(b==null)KPoint(s[0],s[1]) else
  KPoint(s[0]-InputPolicy.offset(b.x,b.samples)*v.width,s[1]-InputPolicy.offset(b.y,b.samples)*v.height)
 /** Chỗ chạm này hợp với từng chữ cái tới đâu. */
 private var cadence=TypingCadence()
 private fun fits(v:KeyFace,x:Float,y:Float,time:Long):FloatArray?{
  if(v.width==0 || v.height==0)return null
  val s=spot(v,x,y)
  val at=steady(v,bias(s[0],v.tag.toString()),s)
  val spread=minOf(Touches.SPREAD*resources.displayMetrics.density,v.width*Touches.SHARE)*(if(enabled("aim"))cadence.factor(time) else 1f)
  val out=FloatArray(26){-1e4f}
  for(l in letters){
   val i=l.tag.toString()[0]-'a';val row=l.parent as? View
   if(i !in 0..25 || l.width==0 || row==null)continue
   out[i]=maxOf(out[i],Touches.fit(at.x-row.left-l.left-l.width/2f,at.y-row.top-l.top-l.height/2f,spread))
  }
  return out
 }
 private fun aimed(v:KeyFace,x:Float,y:Float):String{
  val own=v.tag.toString()
  if(direct || !enabled("aim"))return own
  if(v.width==0 || v.height==0)return own
  // VNI gõ dấu bằng số nên đoán trên các chữ không dấu đã gõ.
  val prior=(if(options.vni)speller?.plain?.forRaw(raw.filter{!it.isDigit()}) else speller?.prior(raw))?:return own
  val near=letters.filter{it.width>0}
  val dx=px(if(split)12 else 8)*skin.gapX;val dy=px(17)*skin.gapY
  val boxes=near.map{val row=it.parent as View
   KRect(row.left+it.left+dx,row.top+it.top+dy,row.left+it.right-dx,row.top+it.bottom-dy)}
  val s=spot(v,x,y)
  val keys=CharArray(near.size){near[it].tag.toString()[0]}
  val b=bias(s[0],own)
  val adjusted=steady(v,b,s)
  val chosen=keys[TouchTarget.choose(adjusted,boxes,keys,near.indexOf(v),prior)].toString()
  if(b!=null && chosen==own && v.width>0 && v.height>0){
   val u=x/v.width-.5f;val t=y/v.height-.5f
   if(kotlin.math.abs(u)<.43f && kotlin.math.abs(t)<.43f){
    b.x=InputPolicy.update(b.x,b.samples,u);b.y=InputPolicy.update(b.y,b.samples,t)
    b.samples=minOf(1000,b.samples+1)
   }
  }
  return chosen
 }
 /** Câu hỏi mới nhất, và gợi ý đang hiện trên phím. Khác nhau nghĩa là luồng nền còn đang tính. */
 private var ask:Ask?=null
 private fun resetAlm(){ask=null;tips=null}

 private var tips:Tips?=null
 private val fresh get()=ask!=null && tips?.ask===ask
 private val brain by lazy{Suggest(lex,english,Personal)}
 private val thinker=java.util.concurrent.Executors.newSingleThreadExecutor{r->Thread({android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LESS_FAVORABLE);r.run()},"Suggest").apply{isDaemon=true}}
 private val back=android.os.Handler.createAsync(android.os.Looper.getMainLooper())
 /** Việc luồng nền chưa nhận. Gõ nhanh hơn máy tính kịp thì chỉ câu mới nhất được tính. */
 private val queued=java.util.concurrent.atomic.AtomicReference<Ask?>()
 private fun question(m:WordModel?,predict:Boolean=true)=Ask(raw,shown,previous,before,context(),options,literal,englishWord,predict,next,personal,kind,
  enabled("enTips"),enabled("phrase") && !address,place>0,idx("level")==2,shown.lowercase() in rejected,m,if(literal)Touches.NONE else touches,speller)
 private fun suggest(){
  val job=translation
  if(job==null)perch()
  val predict=(!direct || job!=null) && !secureField && !emoji && !symbols && enabled("spell")
  val base=question(model,predict)
  val now=job?.prediction(base)?:base
  if(now==ask){if(fresh)tips?.let(::lay);return}
  ask=now
  if(now.empty){queued.set(null);lay(Tips(now));return}
  if(place>0 || inlineViews.isNotEmpty())showClips()
  if(queued.getAndSet(now)==null)thinker.execute{
   // Việc mới tới trong lúc đang tính thì tính tiếp, chỉ giữ câu mới nhất.
   while(true){
    val a=queued.getAndSet(null) ?: break
    val got=runCatching{brain.run(a)}.onFailure{android.util.Log.w("Zenboard","Không thể tính gợi ý",it)}.getOrNull()?:continue
    // Người dùng đã gõ tiếp thì bỏ, kết quả mới đang tới.
    back.post{if(ask===a)lay(got)}
   }
  }
 }
 /** Đặt gợi ý lên phím và lên thanh. */
 private fun lay(t:Tips){
  tips=t
  val spare=letters.filter{it.tag.toString().first() in t.tips}
  for(v in letters){
   val k=v.tag.toString().first()
   val word=t.tips[k].orEmpty();val phrase=t.longer[k].orEmpty()
   // Trên phím chỉ nối thành cụm khi còn chỗ.
   v.prediction=if((place==1 && translation==null) || place<0)"" else if(phrase!=word && hints?.fits(v,phrase,spare)==true)phrase else word
  }
  var alternative:String?=null
  val preview=if(t.ask.empty || raw.isEmpty() || direct || secureField || !fresh)"" else {
   val result=resolve(" ",null)
   alternative=result.alternative
   val after=result.alternative?:result.phrase?.second?:result.word
   after.takeIf{it!=shown && it.length<=24}.orEmpty()
  }
  for(v in spaces)v.prediction=if((place==1 && translation==null) || place<0)"" else preview
  words=(listOfNotNull(alternative?.let{it to false})+t.words).distinctBy{it.first.lowercase()}.map{(w,main)->Clip(w,w,Clip.Kind.WORD,if(main)1L else 0L)}
  // Gọi sau mỗi phím nên chỉ vẽ lại thanh khi nó phụ thuộc vào chữ đang gõ.
  if(place>0 || inlineViews.isNotEmpty())showClips()
  hints?.show(buildList{
   for(v in spaces)if(v.prediction.isNotEmpty())add(v to v.prediction)
   for(k in t.tips.keys){
    val v=spare.firstOrNull{it.tag.toString().first()==k}?:continue
    if(v.prediction.isNotEmpty())add(v to v.prediction)
   }
  })
 }
 /** Mặt cười vừa gõ, ví dụ :)), và các emoji đang bày trên thanh công cụ. Đã thay bằng emoji thì [typedFace] rỗng. */
 private var typedFace=""
 private var lastFace=""
 private var faces=emptyList<String>()
 private fun smile(key:String){
  // Mặt cười có chữ như :v chỉ một hai chữ cái, từ dài hơn thì khỏi đọc ô nhập.
  if(!Faces.ends(key) || raw.length>2 || !languageAllowed || secureField || address || numeric || emoji || !enabled("faces"))return
  val (face,icons)=Faces.find(ic?.getTextBeforeCursor(12,0)?.toString()?:return)?:return
  val able=icons.filter{EmojiData.glyphCheck?.invoke(it)!=false}
  if(able.isEmpty())return
  typedFace=face;lastFace="";faces=able;toolbar();showClips()
 }
 private fun calm(){if(faces.isNotEmpty() || total.isNotEmpty()){faces=emptyList();typedFace="";total="";toolbar();showClips()}}
 /** Thanh trên phím đang bày thứ để chọn: emoji cho mặt cười, kết quả phép tính, hoặc nút thêm dấu khi không có dải từ. */
 private val offering get()=!emoji && (faces.isNotEmpty() || total.isNotEmpty() || forgetting.isNotEmpty() || tails.isNotEmpty() && !inStrip || bareLine && place<=0)
 private val writing get()=languageAllowed && !secureField && !address && !numeric && !emoji
 /** Kết quả của biểu thức vừa gõ dấu bằng, rỗng là không có. */
 private var total=""
 private fun count(){
  if(!writing || !enabled("calc"))return
  total=reckon()?:return
  toolbar();showClips()
 }
 /** Kết quả của phép tính ngay trước con trỏ, đúng như sẽ chèn vào. Chưa gõ dấu bằng thì kèm cả dấu bằng. */
 private fun reckon():String?{
  val text=ic?.getTextBeforeCursor(80,0)?.toString()?:return null
  val cut=text.length>=80
  // Viết cách ra trước dấu bằng thì kết quả cũng cách ra.
  if(text.endsWith('='))return Calc.find(text,cut)?.let{(if(text.getOrNull(text.length-2)==' ')" " else "")+it}
  return Calc.early(text,cut)?.let{(work,got)->(if(' ' in work)" = " else "=")+got}
 }
 private fun putTotal(){
  end()
  val conn=ic?:return
  if(total.isNotEmpty() && reckon()==total)conn.commitText(total,1)
  resetWords();lastSpace=0;calm();taught(Act.MATH)
 }
 /** Emoji hợp với từ vừa gõ, chỉ lấy từ ngữ cảnh đã nhớ nên không phải đọc ô nhập. */
 private fun icons():List<String>{
  if(!writing || direct || !enabled("wordIcons"))return emptyList()
  val said=context()+listOf(shown).filter{it.isNotEmpty()}
  return if(said.isEmpty())emptyList() else WordIcons.find(said,shown.isEmpty()).filter{EmojiData.glyphCheck?.invoke(it)!=false}
 }
 /** Emoji đang bày trên thanh khi từ gợi ý nằm trên phím. Giữ nguyên trong lúc gõ từ kế tiếp để thanh không nhấp nháy. */
 private var perched=emptyList<String>()
 /** Vừa chạm một emoji: các emoji đứng yên để chạm thêm, tới khi gõ tiếp. */
 private var stay=false
 private fun perch(){
  if(place>0 || stay)return
  val now=if(coach!=null)emptyList() else icons()
  if(now==perched || now.isEmpty() && raw.isNotEmpty() && writing)return
  perched=now;showClips()
 }
 /** Chèn ngay tại con trỏ. Dấu cách đã gõ được giữ nguyên, chưa có thì thêm để emoji không dính vào chữ. */
 private fun addIcon(icon:String){
  end()
  val conn=ic?:return
  val gap=conn.getTextBeforeCursor(12,0)?.toString().orEmpty().let{it.isNotEmpty() && !it.last().isWhitespace() && perched.none(it::endsWith)}
  if(place>0 && !stay)perched=icons()
  stay=true
  conn.commitText((if(gap)" " else "")+icon,1)
  undo=null;next=false;resetWords();lastSpace=0;toolbar()
 }
 /** Dải từ gợi ý. Hai từ đầu giữ chỗ quen thuộc, emoji đứng sau đó để không phải kéo mới thấy. */
 private fun strip():List<Clip>{
  val icons=(if(stay)perched else if(fresh)icons() else emptyList()).map{Clip(it,it,Clip.Kind.ICON,0L)}
  val tone=if(bareLine)listOf(Clip("Thêm dấu","Thêm dấu",Clip.Kind.TONE,1L)) else emptyList()
  val places=if(inStrip)tails.filter{it.kind!='k'}.map{Clip(it.add,it.label,Clip.Kind.ADDRESS,0L)} else emptyList()
  // Gõ đúng chữ tắt thì nội dung của nó đứng đầu.
  val short=if(inStrip)tails.filter{it.kind=='k'}.map{Clip(it.add,it.label,Clip.Kind.ADDRESS,1L)} else emptyList()
  return if(icons.isEmpty() && tone.isEmpty())short+words+places else tone+short+words.take(2)+icons+words.drop(2)+places
 }
 /** Câu đang gõ là câu không dấu và thêm dấu được. */
 private var bareLine=false
 /** Số từ gõ không dấu và gõ có dấu trong câu này, để khỏi đọc ô nhập khi chưa cần. [closed] là câu vừa khép lại. */
 private var flat=0
 private var toned=0
 private var closed=false
 private fun forget(){flat=0;toned=0;closed=false}
 /** Câu người dùng đã trả lại hoặc đóng nút, không mời lại. */
 private var declined=""
 private var marked:Pair<String,String>?=null
 private val marker=java.util.concurrent.Executors.newSingleThreadExecutor{r->Thread({android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LESS_FAVORABLE);r.run()},"Restore").apply{isDaemon=true}}
 private var restore:Restore?=null
 private var glance=0
 private fun sentence(conn:InputConnection)=conn.getTextBeforeCursor(Phrase.MOST,0)?.toString()?.let{Phrase.last(it,it.length>=Phrase.MOST)}.orEmpty()
 /** Tính ở luồng riêng rồi báo về luồng giao diện. Lần gọi sau làm lần trước hết hiệu lực. */
 private fun restored(line:String,mixed:Boolean=false,then:(String?)->Unit){
  val m=model?:return then(null)
  val turn=++glance
  marker.execute{
   val began=android.os.SystemClock.elapsedRealtimeNanos()
   val got=runCatching{val engine=restore?:Restore(m).also{restore=it};if(mixed)engine.mixed(line) else engine.line(line)}.onFailure{android.util.Log.w("Zenboard","Không thể thêm dấu: "+it.javaClass.simpleName)}.getOrNull()
   // Chỉ bản thử: đo thời gian, không ghi nội dung câu.
   if(applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0)
    android.util.Log.d("Zenboard","Thêm dấu ${line.trim().split(' ').size} từ: ${(android.os.SystemClock.elapsedRealtimeNanos()-began)/1000} us")
   back.post{if(turn==glance)then(got)}
  }
 }
 private fun offer(on:Boolean){if(on!=bareLine){bareLine=on;toolbar();showClips()}}
 /** Vừa xong một từ: xem câu có nên mời thêm dấu không. */
 private fun look(){
  val m=model
  if(m==null || !writing || direct || quiet || !enabled("lineTone") || flat<3 || toned*5>flat+toned){glance++;offer(false);return}
  val line=ic?.let(::sentence).orEmpty()
  if(declined.isNotEmpty() && line.startsWith(declined.trimEnd()) || !Phrase.viet(line){it.length==1 || m.same(Marks.plain(it)).isNotEmpty()}){glance++;offer(false);return}
  restored(line){offer(it!=null)}
 }
 /** Thay câu đang gõ bằng câu có dấu. Bấm xóa ngay sau đó thì trả lại nguyên văn. */
 private fun mark(tell:Boolean){
  end()
  val conn=ic?:return
  val line=if(direct || secureField || !conn.getSelectedText(0).isNullOrEmpty())"" else sentence(conn)
  fun nothing(){if(tell)Toast.makeText(this,"Không có chữ nào cần thêm dấu",Toast.LENGTH_SHORT).show()}
  if(line.isBlank()){offer(false);nothing();return}
  restored(line,true){got->
   bareLine=false
   val now=ic
   // Gõ tiếp hoặc đổi ô trong lúc đang tính thì thôi, replaceTail còn so lại từng chữ.
   if(got==null)nothing() else if(now!=null && raw.isEmpty() && replaceTail(now,line,got)){
    undo=got to line;marked=undo;forget();next=false;resetWords();lastSpace=0
   }
   toolbar();showClips()
  }
 }
 /** Lần chọn đầu thay mặt cười đã gõ, các lần sau thêm tiếp. */
 private fun face(icon:String){
  end()
  val conn=ic?:return
  if(typedFace.isEmpty() || !replaceTail(conn,typedFace,icon))conn.commitText(icon,1)
  typedFace="";lastFace=icon;resetWords();lastSpace=0
 }
 /** Con trỏ vừa đổi chỗ khi emoji đang bày: xóa bớt còn mặt cười khác thì bày lại, rời khỏi đó thì cất. */
 private fun follow(){
  // Vừa xóa bớt số hay dời con trỏ: tính lại, không còn là phép tính thì cất kết quả cũ.
  if(total.isNotEmpty()){val now=reckon();if(now!=total){if(now==null)calm() else{total=now;toolbar();showClips()}}}
  if(faces.isEmpty())return
  val text=ic?.getTextBeforeCursor(12,0)?.toString().orEmpty()
  if(text.endsWith(typedFace.ifEmpty{lastFace}) && (typedFace.isEmpty() || Faces.find(text)?.first==typedFace))return
  calm();text.takeLast(1).let(::smile)
 }
 // ----- Đuôi email và trang web, xem [Address] -----
 /** Loại ô nhập đối với địa chỉ, null là không gợi ý và không học. */
 private var field:Address.Field?=null
 private var tails=emptyList<Address.Tip>()
 /** Chữ trước từ đang gõ, và toàn bộ chữ trước con trỏ nếu đang biết chắc. Null thì phải đọc lại ô nhập. */
 private var lead=""
 private var near:String?=null
 /** Sau con trỏ có chỗ để nối thêm không. Null là chưa xem. */
 private var room:Boolean?=null
 /** Lần đổi con trỏ sắp tới là do phím vừa gõ, khỏi đọc lại. */
 private var own=false
 private var glued=false
 private var dotted=false
 private var touched=false
 /** Vừa bấm xóa, lần báo con trỏ kế tiếp mới biết ô còn gì. */
 private var erasing=false
 /** Chữ trước con trỏ ngay sau lần gõ, chạm gợi ý hay xóa gần nhất. Dùng để ghi nhớ địa chỉ. */
 private var wrote:String?=null
 private var hushed=false
 private var forgetting=""
 private var doomed:Address.Tip?=null
 private var tailsOn=true
 private var quickOn=true
 private var added:Pair<String,String>?=null
 private val keeps get()=field!=null && enabled("personal") && !noLearn && !secureField
 /** Email đã học chỉ khớp mấy chữ đầu giữa câu: khi dải từ đang bật thì đứng sau các từ, không che chúng. */
 private val inStrip get()=place>0 && !direct && field==Address.Field.TEXT && enabled("spell") && tails.isNotEmpty() && tails.all{it.kind!='a' || it.full && '@' in it.add}
 private fun nearby()=ic?.getTextBeforeCursor(Address.MOST,0)?.toString()
 /** Cập nhật sau mỗi phím. Chữ đang ghép và ô nhập thẳng thì tự nối, không hỏi lại ô nhập. */
 private fun sense(key:String,plain:Boolean,word:Boolean){
  val f=field?:return
  own=true;touched=true;erasing=false
  near=when{
   raw.isNotEmpty()->lead+shown
   // Vừa xong một từ thì từ đó có thể đã được sửa. Chỉ khi có dòng hay dùng mới cần đọc lại, như "Số 5 Ngõ…".
   f==Address.Field.TEXT && key.isBlank()->if(word){if(quickOn && Snips.items.any{it.kind.isNotEmpty()})nearby()?:" " else " "} else (near.orEmpty()+key).takeLast(Address.MOST)
   f==Address.Field.TEXT && !direct && !plain && near!=null && key.singleOrNull()?.isDigit()==true->(near+key).takeLast(Address.MOST)
   direct || plain->near?.plus(key)?.takeLast(Address.MOST)?:nearby()
   f!=Address.Field.TEXT || glued || tails.isNotEmpty() || key.lastOrNull()?.let{it in "@.:/"}==true->nearby()
   else->null
  }
  if(key.isBlank())hushed=false
  wrote=near
  refresh(true)
 }
 private fun refresh(fresh:Boolean=false){
  val f=field?:return
  val text=near
  var found=if(text==null || hushed)emptyList() else
   (if(quickOn)Handy.find(text,f,Snips.items,if(keeps)Personal.phones else emptyList(),raw) else emptyList())+
   (if(tailsOn)Address.find(text,f,if(keeps)Personal.addresses() else emptyList(),if(keeps)Personal.often else emptyList()) else emptyList())
  if(room==null && text!=null && (found.isNotEmpty() || Address.whole(text,f,true)!=null))
   room=ic?.getTextAfterCursor(1,0)?.firstOrNull().let{it==null || text.isNotBlank() && !it.isLetterOrDigit()}
  if(room==false)found=emptyList()
  glued=text!=null && Address.inside(text,f)
  // Con trỏ nằm giữa một địa chỉ thì phần trước nó không phải địa chỉ trọn vẹn.
  if(fresh && room==false)wrote=null
  if(found!=tails){tails=found;toolbar();showClips()}
 }
 /** Nhớ địa chỉ vừa gõ trọn. Không ghi gì ra nhật ký. */
 private fun keepAddress(sure:Boolean){
  val text=wrote;val f=field
  if(!touched || f==null || text==null || !keeps)return
  if(f==Address.Field.PHONE){Handy.whole(text)?.let{touched=false;Personal.phone(it)};return}
  if(!tailsOn)return
  val a=Address.whole(text,f,sure)?:return
  touched=false
  Personal.address(a)
 }
 /** Nối phần còn thiếu vào chữ đang gõ, không qua tự sửa và không thêm dấu cách. */
 private fun putTail(t:Address.Tip){
  val conn=ic?:return
  val text=near?:return
  val part=shown
  if(raw.isEmpty() && conn.getTextBeforeCursor(text.length,0)?.toString()!=text){near=nearby();refresh();return}
  if(t.cut>0){
   // Tên miền gõ nhầm: thay đúng phần đó, bấm xóa ngay thì trả lại.
   val old=text.takeLast(t.cut)
   if(raw.isNotEmpty()){conn.finishComposingText();clear()}
   if(!replaceTail(conn,old,t.add)){near=nearby();refresh();return}
   added=t.add to old
   settle(text.dropLast(t.cut)+t.add)
   return
  }
  // Bàn phím tự viết hoa sau dấu chấm và đầu câu, địa chỉ thì viết thường.
  val low=if(raw.isNotEmpty() && field==Address.Field.TEXT && !locked && (t.full || lead.endsWith('.')))part.lowercase() else part
  if(!conn.commitText(low+t.add,1))return
  clear()
  added=if(low==part)t.add to "" else (low+t.add) to part
  settle(text.dropLast(low.length)+low+t.add)
 }
 private fun settle(text:String){
  undo=added
  next=false;resetWords();lastSpace=0
  if(!locked){shift=false;updateCase()}
  own=true;touched=true;erasing=false
  near=text.takeLast(Address.MOST);wrote=near
  refresh()
  if(bar.visibility==View.VISIBLE || place>0){toolbar();showClips()}
 }
 private fun toolbar(){
  if(!::bar.isInitialized || panelOpen)return
  translation?.let{translationBar(it);return}
  suggest()
  if(bar.childCount>0)bar.removeAllViews()
  val inline=!manualTools && raw.isEmpty() && inlineViews.isNotEmpty() && enabled("inline")
  // Ô còn trống mà trình quản lý mật khẩu có gợi ý thì nhường chỗ cho nó.
  val smiling=!manualTools && !shelfPinned && offering && !(inline && near.isNullOrBlank() && faces.isEmpty() && total.isEmpty() && forgetting.isEmpty())
  if(manualTools || inline || smiling)closing?.clear()
  bar.visibility=if(manualTools || inline || smiling)View.VISIBLE else View.GONE
  if(!manualTools && !inline && !smiling)return
  if(smiling && faces.isEmpty()){
   if(total.isNotEmpty()){
    key(bar,"= "+total.trim(' ','='),3f,true,choose={putTotal()})
    key(bar,"×",.7f,true,choose={calm()})
   }else if(forgetting.isNotEmpty()){
    val a=forgetting;val d=doomed
    key(bar,(when(d?.kind){'l'->"Quên dòng này: ";'n'->"Quên số này: ";else->"Quên địa chỉ này: "})+a,5f,true,choose={
     forgetting=""
     when(d?.kind){'l'->Snips.drop(this,d.add){refresh()};'n'->Personal.dropPhone(d.add);else->Personal.dropAddress(a)}
     refresh();toolbar();showClips()
    })
    key(bar,"×",.7f,true,choose={forgetting="";toolbar();showClips()})
   }else if(tails.isNotEmpty() && !inStrip){
    val strip=LinearLayout(this)
    for(t in tails){
     key(strip,t.label,tool=true,choose={putTail(t)},hold=if(t.full || t.kind in "ln"){{doomed=t;forgetting=t.label;toolbar();showClips()}} else null)
     (strip.getChildAt(strip.childCount-1) as TextView).apply{setPadding(dp(12),0,dp(12),0);minWidth=dp(48);layoutParams=LinearLayout.LayoutParams(-2,-1)}
    }
    bar.addView(HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(strip,ViewGroup.LayoutParams(-2,-1))},LinearLayout.LayoutParams(0,-1,6f))
    key(bar,"×",.7f,true,choose={hushed=true;refresh()})
   }else{
    key(bar,"Thêm dấu",3f,true,choose={mark(false)})
    key(bar,"×",.7f,true,choose={declined=ic?.let(::sentence).orEmpty();offer(false)})
   }
   return
  }
  if(smiling){
   for(f in faces){key(bar,f,tool=true,choose={face(f)});(bar.getChildAt(bar.childCount-1) as TextView).setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,24f)}
   if(enabled("tools"))key(bar,"⋯",.7f,true,choose={calm();toggleTools()})
   key(bar,"×",.7f,true,choose={calm()})
   return
  }
  if(languages && manualTools){
   listOf("Telex","VNI","English").forEachIndexed{i,name->
    key(bar,name,tool=true,choose={
     p.edit().putInt("input",i).apply()
     latin=i==2;direct=latin;options=options.copy(vni=i==1)
     resetWords();next=false;drawBoard()
    })
   }
   key(bar,"×",.6f,true,choose={toggleTools()})
   return
  }
  if(inline){
   val strip=LinearLayout(this)
   inlineViews.forEach{view->(view.parent as? ViewGroup)?.removeView(view);strip.addView(view)}
   bar.addView(HorizontalScrollView(this).apply{addView(strip)},LinearLayout.LayoutParams(0,-1,5f))
   key(bar,"×",tool=true,choose={inlineEpoch++;inlineViews.clear();toolbar();showClips()})
   return
  }
   val pinned=InputPolicy.pinned(p.getString("pinnedTools",null))
   val picker=InputPolicy.picker(idx("pickerMode"),systemPicker)
   val tools=when{
    secureField->if(picker)listOf("◀","⌨","▶") else listOf("◀","▶")
    else->InputPolicy.tools(pinned,!direct,picker,more)
   }
   if(canTranslate() && !more){
    val translate=ImageButton(this).apply{
     setImageResource(R.drawable.g_translate);setColorFilter(skin.ink);setBackgroundColor(0)
     contentDescription="Dịch trên bàn phím";setOnClickListener{startTranslation()}
    }
    bar.addView(translate,LinearLayout.LayoutParams(0,-1,1f))
   }
   for(k in tools)key(bar,k,if(k=="⋯").545f else 1f,true)
   key(bar,"×",.6f,true,choose={toggleTools()})
 }
 /** Trang tiện ích trồi nhẹ lên thay vì hiện bụp ra. */
 private fun enter(page:View){
  if(!motion)return
  page.alpha=0f;page.translationY=dp(14).toFloat()
  page.animate().alpha(1f).translationY(0f).setDuration(170).setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
 }
 private fun styleBar(){
  if(skin.kind==Skin.GLASS)bar.background=android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
   intArrayOf(if(skin.dark)0x44364558 else 0x99ffffff.toInt(),skin.strip)).apply{
    cornerRadius=dp(18).toFloat();setStroke(dp(1),if(skin.dark)0x35ffffff else 0x70ffffff)
   } else bar.setBackgroundColor(skin.strip)
 }
 private var tintHost:String?=null
 private var tintColor:Int?=null
 private fun currentSkin():Skin{
  val name=currentInputEditorInfo?.packageName
  val result=Skin.of(this,if(name==tintHost)tintColor else null)
  if(result.accent==null || name.isNullOrBlank()){
   tintHost=null;tintColor=null
  }else if(name!=tintHost){
   tintHost=name;tintColor=null
   marker.execute{
    val color=AppTint.read(applicationContext,name)
    timer.post{
     if(tintHost!=name || currentInputEditorInfo?.packageName!=name || skin.accent==null || color==null)return@post
     tintColor=color
     skin.accent=color
     root.ground=skin.ground
     if(skin.paper!=null)skin.paper?.recolor() else root.setBackgroundColor(root.ground)
     styleBar()
     clipBar?.style(dark,skin.shelf,motion,root.paddingLeft,root.paddingRight)
     fun repaint(v:android.view.View){
      if(v is KeyFace)v.invalidate()
      if(v is android.view.ViewGroup)for(i in 0 until v.childCount)repaint(v.getChildAt(i))
     }
     repaint(root)
    }
   }
  }
  return result
 }
 private var rowLayer=true
 private fun drawBoard(){
  val began=android.os.SystemClock.elapsedRealtimeNanos()
  buildBoard()
  // Chỉ bản thử: đo thời gian dựng bàn phím.
  if(applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0)
   android.util.Log.d("Zenboard","Dựng phím: ${(android.os.SystemClock.elapsedRealtimeNanos()-began)/1000} us")
 }
 private fun buildBoard(){
  languages=false;waiting=null
  if(!panelOpen || panel!="voice")voiceEnd()
  motion=enabled("motion");press=idx("press");place=idx("hintPlace").let{if(it==3)-1 else it}
  bar.visibility=View.GONE;bar.removeAllViews()
  root.drop();root.motion=motion;veil?.drop()
  hints?.clear(motion)
  numberRow=null
  shownShift=null;root.removeAllViews();lines.clear();letters.clear();spaces.clear();manualTools=false;more=false;shiftKey=null
  val cfg=resources.configuration
  floating=!numeric && enabled("float",false)
  wide=cfg.screenWidthDp>=600 && !floating
  val modeKey=if(wide)"layoutOpen" else "layoutClosed"
  val side=if(floating)1 else p.getInt(sizeKey(modeKey),idx(modeKey)).coerceIn(0,3)
  split=!numeric && wide && side==Fold.SPLIT
  val snug=!wide && side==Fold.SNUG
  skin=currentSkin()
  berrySwipe=enabled("berrySwipe")
  if(!symbols || !berrySwipe)quickSymbols=false
  bar.layoutParams=bar.layoutParams.apply{height=dp(46)}
  if(skin.eco){motion=false;root.motion=false;hints?.clear(false)}
  dark=skin.dark;hints?.berry=skin.kind==Skin.BERRY;hints?.split=split;hints?.dark=dark;hints?.shadow=skin.kind==Skin.BERRY || skin.photo!=null || skin.kind==Skin.GLASS;fx?.dark=dark;fx?.clear()
  bars(dark)
  root.ground=skin.ground;root.paper=skin.paper
  if(skin.paper!=null)root.background=skin.paper else root.setBackgroundColor(root.ground)
  val lean=InputPolicy.lean(wide,floating,side,idx("oneHand"))
  val screen=screenTag()
  val pulled=if(!floating && !numeric)Sizes.edges(p.getString(sizeKey(Sizes.edgeKey(screen,split)),p.getString(Sizes.edgeKey(screen,split),null)),split) else null
  sides=pulled?:Sizes.start(split,lean,listOf(1f,.55f,1.45f)[idx("gap")])
  val inset=dp(cfg.screenWidthDp*kotlin.math.abs(lean)/100)
  if(pulled!=null && !split){val w=root.width.takeIf{it>0}?:dp(cfg.screenWidthDp);root.setPadding(sides[0]*w/Sizes.FULL,0,(Sizes.FULL-sides[1])*w/Sizes.FULL,0)}
  else root.setPadding(if(lean>0)inset else 0,0,if(lean<0)inset else 0,0)
  val base=if(skin.metal)(if(wide)156 else 159) else if(wide)153 else 149
  val usual=minOf(px(base)-(if(snug && !skin.metal)dp(3) else 0)+dp(listOf(0,-7,7)[idx(if(wide)"wide" else "small")]),dp(maxOf(34,cfg.screenHeightDp/10)))
  val saved=p.getInt(sizeKey(Sizes.ROW+screen),p.getInt(Sizes.ROW+screen,0))
  val height=if(saved<=0)usual else (saved*resources.displayMetrics.density/10).let{Math.round(it)}.coerceIn(dp(Sizes.lowest(cfg.screenHeightDp)),dp(Sizes.highest(cfg.screenHeightDp)))
  rowSize=height
  // Phím phẳng vẽ lại rất rẻ, chỉ mặt kính và ảnh nền mới đáng giữ sẵn hình.
  rowLayer=enabled("rowLayer") && (skin.kind==Skin.GLASS || skin.photo!=null)
  crown=if(skin.metal)height*Skin.CROWN/53f else 0f;hints?.crown=crown
  // Đổi chiều cao trong Cài đặt sau khi đã nâng cao thì hạ bớt, để còn thấy ô đang gõ.
  lift=dp(p.getInt(sizeKey(Sizes.LIFT+screen),p.getInt(Sizes.LIFT+screen,listOf(0,8,16,24)[idx("bottom")]))).coerceIn(0,maxOf(dp(24),room()-height*(if(numeric)4 else 5)))
  dock();safeBottom();frame()
  if(floating)root.addView(Grip(this,dark,::drag){float(false)},LinearLayout.LayoutParams(-1,dp(30)))
  clipBar?.style(dark,skin.shelf,motion,root.paddingLeft,root.paddingRight)
  mainExecutor.execute{showClips()}
  if(panelOpen && !secureField){
   val tall=dp(minOf(290,cfg.screenHeightDp/2))
   val back={panelOpen=false;drawBoard();showClips()}
   val sheet=when(panel){
    "edit"->EditPanel(this,dark,::editing)
    "snip"->SnipPanel(this,dark,back,appScope()){s->ic?.commitText(s,1);resetWords();back()}
    "voice"->VoicePanel(this,dark,motion,::voicePart,::voiceDone,{Heard.open(ic?.getTextBeforeCursor(3,0)?.toString().orEmpty())},{voiceSettle();ic?.commitText(" ",1)},{voiceSettle();ic?.deleteSurroundingTextInCodePoints(1,0)},back).also{voiceBegin();voice=it}
    else->null
   }
   if(sheet!=null){root.addView(sheet,LinearLayout.LayoutParams(-1,tall));enter(sheet);return}
   val panel=ClipPanel(this,{panelOpen=false;drawBoard()},::pasteEntry,{
    if(ic?.performContextMenuAction(android.R.id.paste)==true){panelOpen=false;drawBoard()}
   },dark)
   root.addView(panel,LinearLayout.LayoutParams(-1,dp(minOf(320,cfg.screenHeightDp/2))));enter(panel)
   return
  }
  bar.setPadding(root.paddingLeft,0,root.paddingRight,0)
  styleBar()
  root.addView(Space(this),LinearLayout.LayoutParams(-1,px(if(wide)7 else 4)))
  bare=!numeric && InputPolicy.noDigits(if(skin.kind==Skin.BERRY)!enabled("berryDigits",false) else enabled("hideDigits",false),options.vni)
  // Trên phím chữ phải vuốt dài hơn, để chạm trượt tay không mở nhầm emoji.
  root.reach=if(bare && !symbols && !emoji)30 else 18
  // Trang ký hiệu vẫn có hàng số. Các hàng thấp bớt để bàn phím không cao lên so với trang chữ.
  val tall=if(bare && symbols)maxOf(height*4/5,minOf(height,dp(36))) else height
  val leftPad=enabled("leftPad",false)
  val order=InputPolicy.order(p.getString("keyOrder",null))
  val big=p.getString("bigKeys","").orEmpty()
  val adaptKeys=personal && enabled("adaptSize",false)
  fun line(pattern:String,h:Int=tall,sidePad:Boolean=false){
   val l=LinearLayout(this)

   root.addView(l,LinearLayout.LayoutParams(-1,h))
   val outside=if(split)101f else if(skin.metal)0f else 15f
   val unit=if(split)127.4f else 105f
   val made=Line(l,h-height);lines.add(made)
   // Hiệu ứng và gợi ý chạy trên lớp phủ: hàng phím đứng yên chỉ cần dán lại ảnh đã vẽ, không vẽ lại từng phím.
   if(rowLayer)l.setLayerType(View.LAYER_TYPE_HARDWARE,null)
   if(crown>0f)l.background=Skin.Fret(crown*Skin.FRET)
   var right=false
   fun gap(weight:Float){l.addView(Space(this),LinearLayout.LayoutParams(0,1,weight))}
   fun last()=l.getChildAt(l.childCount-1)
   gap(outside);made.voids.add(last())
   val tokens=pattern.split(" ").map{
    if(it.isNotEmpty() && it[0] in 'a'..'z' && (it.length==1 || it.startsWith(":=",1)))order[InputPolicy.QWERTY.indexOf(it[0])]+it.drop(1) else it
   }
   fun boost(k:String):Float{
    if(k.length!=1 || k[0] !in 'a'..'z')return 0f
    return if(k[0] in big).28f else if(adaptKeys)(adapt.getInt("miss."+screen+k,0)-2).coerceIn(0,8)*.02f else 0f
   }
   val rates=tokens.map(::boost)
   val pivot=tokens.indexOf("|")
   fun scale(from:Int,to:Int):Float{
    var count=0;var extra=0f
    for(i in from until to)if(tokens[i].length==1 && tokens[i][0] in 'a'..'z'){count++;extra+=rates[i]}
    return if(count==0)1f else count/(count+extra)
   }
   val leftScale=scale(0,if(split && pivot>=0)pivot else tokens.size)
   val rightScale=if(split && pivot>=0)scale(pivot+1,tokens.size) else leftScale
   for((index,token) in tokens.withIndex()){
    when(token){
     "|"->if(split){gap((if(!sidePad && pattern.contains("Space"))382f else 490f)*listOf(1f,.55f,1.45f)[idx("gap")]);last().tag="splitGap";made.voids.add(last());right=true}
     "/"->{gap(unit/2);made.cells.add(Triple(last(),right,.5f))}
     "~"->gap(unit*.15f)
     else->{
      val weight=token.substringAfter(":=","1").toFloat()
      // Căn đều hai nửa dù mẫu gốc có 5,5 đơn vị bên trái và 4,5 bên phải.
      val n=when{
       sidePad && split->weight*5f/(if(right!=leftPad)4.5f else 5.5f)
       token.length==1 && token[0] in 'a'..'z'->(1f+rates[index])*(if(right)rightScale else leftScale)
       else->weight
      }
      key(l,token.substringBefore(":=").removeSuffix("key"),n*unit)
      made.cells.add(Triple(last(),right,n))
     }
    }
   }
   gap(outside);made.voids.add(last())
   if(split && pulled!=null)spread(made)
  }
  if(numeric){line("1 2 3 ⌫");line("4 5 6 -");line("7 8 9 .");line("+ 0 , ↵");toolbar();return}
  if(emoji){
   root.addView(EmojiPanel(this,dark){v,s->buzz(v,Haptics.Event.KEY);type(s)},LinearLayout.LayoutParams(-1,if(bare)height*3 else height*4-px(20)))
   line(if(split)"ABC , Space:=3.5 | Space:=2 . ⌫ ↵:=1.5" else "ABC:=1.5 , Space:=3.7 . ⌫:=1.3 ↵:=1.5")
   toolbar();return
  }
  val sideNumbers=symbols && enabled("sideDigits",false)
  if(sideNumbers && !horizontalDigits){
   val total=if(bare)height*4 else height*5-px(20)
   val patterns=if(leftPad)InputPolicy.leftRows(symbolPage==1,split) else InputPolicy.symbolRows(symbolPage==1,split)
   for((i,pattern) in patterns.withIndex()){
    line(pattern,total/4+if(i<total%4)1 else 0,sidePad=true)
   }
   toolbar();return
  }
  val first=root.childCount
  if(!bare)line("1 2 3 4 5 | 6 7 8 9 0",height-px(20)) else if(symbols)line("1 2 3 4 5 | 6 7 8 9 0")
  when{
   symbols && symbolPage==0->{line("+ × ÷ = /key | _ < > [ ]");line("! @ # $ % | ^ & * ( )");line("1/2:=1.5 - ' \" : | ; , ? ⌫:=1.5")}
   symbols->{line("` ~key \\ |key { | } € £ ¥ ₫");line("° • ○ ● □ | ■ ♡ ☆ § ©");line("2/2:=1.5 – — … « | » ¡ ¿ ⌫:=1.5")}
   else->{
    line("q w e r t | y u i o p")
    line("/ a s d f g | h j k l /")
    line(when{
     split && enabled("doubleB",false)->"⇧:=1.5 z x c v b | b n m ⌫:=1.5"
     split->"⇧:=1.5 z x c v | b n m ⌫:=1.5"
     skin.metal->"⇧:=1.5 z x c v b n m ⌫:=1.5"
     else->"⇧:=1.35 ~ z x c v b n m ~ ⌫:=1.35"
    })
   }
  }
  numberRow=if(berrySwipe && bare)null else root.getChildAt(first)
  val mode=if(symbols)"ABC" else "!#1"
  if(sideNumbers)line(if(split)"ABC , grid Space:=2.5 | Space:=3 . ↵:=1.5" else "ABC:=1.5 , grid Space:=4 . ↵:=1.5")
  else line(if(split)"$mode , Space:=3.5 | Space:=3 . ↵:=1.5" else "$mode:=1.5 , Space:=5 . ↵:=1.5")
  updateCase()
  toolbar()
 }
 private companion object{
  /** Vuốt bao nhiêu dp thì nhấc từ lên, và nhấc tay sau bao nhiêu dp thì tính là xóa hoặc lấy lại. */
  const val RUB_START=36
  const val RUB_DONE=56
  /** Phím kết thúc một từ, lúc đáng xem lại cả câu. */
  val ENDS=listOf(" ",".",",","!","?")
 }
}
