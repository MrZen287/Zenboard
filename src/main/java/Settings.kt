package vn.labansung
import android.animation.ValueAnimator
import android.app.Activity
import android.content.*
import android.content.res.ColorStateList
import android.graphics.drawable.*
import android.os.Build
import android.os.Bundle
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

fun Context.dp(n:Int)=(resources.displayMetrics.density*n).toInt()
fun Context.prefs()=getSharedPreferences("prefs",0)
fun round(color:Int,r:Int)=GradientDrawable().apply{setColor(color);cornerRadius=r.toFloat()}
fun Context.openPicker()=getSystemService(InputMethodManager::class.java).showInputMethodPicker()

/**
 * Trang cài đặt. [home] là danh sách nhóm và luôn nằm dưới, [pane] chứa trang đang mở.
 * Màn hẹp: trang trượt đè lên danh sách. Màn rộng (mở máy gập, xoay ngang): hai cột cạnh nhau.
 */
class Settings:Activity(){
 private val p by lazy{prefs()}
 private val haptics by lazy{Haptics(this)}
 private lateinit var look:Look
 private lateinit var stage:FrameLayout
 private lateinit var home:Page
 private lateinit var pane:FrameLayout
 /** Trang người dùng đã mở, rỗng là đang ở danh sách. */
 private var page=""
 /** Trang đang nằm trong [pane], màn rộng luôn có một trang dù [page] rỗng. */
 private var built=""
 private var wide=false
 private var insets=intArrayOf(0,0,0,0)
 private var night=0
 private var status:LinearLayout?=null
 private var state=-1
 private var backHook:Any?=null
 private var query=""
 private var searched=false

 private class Group(val id:String,val name:String,val icon:Int,val part:String,val now:()->String)
 private val groups by lazy{listOf(
  Group("type","Gõ tiếng Việt",R.drawable.g_type,"Gõ chữ"){
   listOf("Telex","VNI","English")[int("input",2)]+if(int("input",2)==2)", không bỏ dấu" else if(p.getBoolean("modern",false))", dấu kiểu mới: hoà" else ", dấu kiểu cũ: hòa"},
  Group("fix","Sửa lỗi và gợi ý",R.drawable.g_fix,"Gõ chữ"){
   if(!p.getBoolean("spell",true))"Đang tắt" else listOf("Tự sửa khi chắc chắn","Chỉ gợi ý, không tự sửa","Tự sửa mạnh tay")[int("level",2)]},
  Group("short","Gõ tắt",R.drawable.g_short,"Gõ chữ"){
   if(!p.getBoolean("short",true))"Đang tắt" else pairs().count{'=' in it}.let{if(it==0)"Chưa có từ nào" else "$it từ, ví dụ ${pairs().first{s->'=' in s}.replace("="," ra ")}"}},
  Group("snips","Mẫu câu",R.drawable.g_snip,"Gõ chữ"){"Số điện thoại, địa chỉ, số tài khoản, câu hay trả lời"},
  Group("translate","Dịch trên bàn phím",R.drawable.g_translate,"Gõ chữ"){if(p.getBoolean("translate",true))"Dịch ngoại tuyến · Gói ngôn ngữ" else "Đã tắt"},
  Group("voice","Nói để gõ",R.drawable.g_voice,"Gõ chữ"){"Nhấn giữ phím 1# rồi nói, chữ hiện "+FlowCurve.names[int("voiceStyle",FlowCurve.names.size-1)].lowercase()},
  Group("theme","Giao diện",R.drawable.g_theme,"Bàn phím"){SKINS[int("skin",2)]+if(p.getBoolean("photo",false))", ảnh nền" else ""},
  Group("keys","Phím và hiệu ứng",R.drawable.g_keys,"Bàn phím"){if(p.getBoolean("motion",true))PressLayer.names[int("press",PressLayer.names.size-1)] else "Không hiệu ứng"},
  Group("feel","Âm thanh và rung",R.drawable.g_sound,"Bàn phím"){
   (if(p.getBoolean("keySounds",false))KeySounds.kits[int("keySound",KeySounds.kits.size-1)].name else "Không tiếng")+if(p.getBoolean("vibe",true))", có rung" else ""},
  Group("look","Bố cục và cỡ",R.drawable.g_look,"Bàn phím"){
   Fold.migrate(p);OPEN[int("layoutOpen",3)]+" khi mở, "+CLOSED[int("layoutClosed",3)].lowercase()+" khi gập"},
  Group("tools","Cử chỉ và thanh công cụ",R.drawable.g_tools,"Bàn phím"){
   (if(p.getBoolean("berrySwipe",true))"Vuốt trên phím đang bật" else "Vuốt trên phím đang tắt")+if(p.getBoolean("tools",true))", ghim ${pinned().size} nút" else ""},
  Group("clip","Bộ nhớ tạm và mã",R.drawable.g_clip,"Dữ liệu của bạn"){if(p.getBoolean("history",false))"Đang lưu lịch sử sao chép" else "Chưa lưu lịch sử sao chép"},
  Group("backup","Sao lưu",R.drawable.g_save,"Dữ liệu của bạn"){"Từ đã học, gõ tắt, mẫu câu và cài đặt"},
  Group("report","Báo lỗi gõ",R.drawable.g_flag,"Trợ giúp"){"Gửi lại các phím vừa gõ khi ra sai chữ"},
  Group("about","Giới thiệu",R.drawable.g_about,"Trợ giúp"){"Phiên bản ${version()}, cập nhật và mẹo dùng"})}
 private fun int(key:String,most:Int)=p.getInt(key,0).coerceIn(0,most)
 private fun pinned()=InputPolicy.pinned(p.getString("pinnedTools",null))
 private fun version()=runCatching{packageManager.getPackageInfo(packageName,0).versionName}.getOrNull().orEmpty()

 override fun onCreate(saved:Bundle?){
  super.onCreate(saved)
  Guide.prime(p)
  @Suppress("DEPRECATION") window.setDecorFitsSystemWindows(false)
  stage=FrameLayout(this)
  stage.setOnApplyWindowInsetsListener{_,w->
   val i=w.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
   insets=intArrayOf(i.left,i.top,i.right,i.bottom)
   fit();w
  }
  // Gập mở máy chỉ xếp lại hai cột, giữ nguyên ô đang gõ và bàn phím.
  stage.addOnLayoutChangeListener{_,l,_,r,_,ol,_,or,_->if(r-l!=or-ol)stage.post{if(!isDestroyed)place()}}
  setContentView(stage)
  query=saved?.getString("query").orEmpty();searched=saved?.getBoolean("searched")?:false
  build(saved?.getString("page")?.takeIf(::exists)?:asked(intent))
  unfinished=saved?.getInt("guide",-1)?:-1
 }
 private fun exists(id:String)=id==FIND || groups.any{it.id==id}
 private fun asked(i:Intent?)=i?.getStringExtra("page")?.takeIf(::exists).orEmpty()
 override fun onNewIntent(i:Intent){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("coach",false))stage.post{relearn()};asked(i).let{if(it.isNotEmpty()){searched=false;build(it)}}}
 override fun onSaveInstanceState(out:Bundle){super.onSaveInstanceState(out);out.putString("page",page);out.putString("query",query);out.putBoolean("searched",searched);guide?.let{out.putInt("guide",it.step)}}
 override fun onConfigurationChanged(c:android.content.res.Configuration){
  super.onConfigurationChanged(c)
  if(c.uiMode and 48!=night)build(page)
 }
 override fun onWindowFocusChanged(has:Boolean){
  super.onWindowFocusChanged(has)
  if(!has)return
  welcome()
  // Vừa chọn xong trong bảng chọn bàn phím thì máy có thể ghi nhận chậm một nhịp.
  stage.removeCallbacks(recheck);stage.postDelayed(recheck,500)
 }
 private val recheck=Runnable{if(hasWindowFocus() && !isDestroyed)welcome()}
 private var guide:Guide?=null
 /** Bước đang xem dở khi màn hình bị dựng lại, ví dụ lúc đổi sáng tối. */
 private var unfinished=-1
 /** Máy mới cài: Zenboard vừa thành bàn phím đang dùng thì chỉ cách dùng, đúng một lần. */
 private fun welcome(){drawStatus(false);if(unfinished>=0)guide(unfinished) else if(state==2 && page.isEmpty() && CoachPlan.due(this) && !coached){coached=true;p.edit().putInt(Guide.KEY,Guide.SEEN).apply();practice()}}
 private var coached=false
 /** Mở ô gõ thử với bàn phím thật, hướng dẫn chạy ngay trên đó. Bấm × hoặc học hết thì không tự hiện lại. */
 private fun practice(){
  if(page.isNotEmpty())go("")
  home.scroll.smoothScrollTo(0,0)
  stage.postDelayed({
   val field=tryout
   if(!isDestroyed && page.isEmpty() && field!=null){
    field.privateImeOptions=CoachPlan.TAG;field.requestFocus()
    getSystemService(InputMethodManager::class.java).restartInput(field)
    window.insetsController?.show(WindowInsets.Type.ime())
   }
  },if(ValueAnimator.areAnimatorsEnabled())Look.LEAVE+160L else 60L)
 }
 private fun relearn(){
  if(state!=2){guide(0);return}
  p.edit().putInt(CoachPlan.KEY,0).putInt(CoachPlan.STEP,0).apply();coached=true;practice()
 }
 private fun guide(step:Int){
  unfinished=-1
  if(guide!=null || isFinishing || isDestroyed)return
  hideKeys()
  val kept=p.getBoolean("history",false)
  guide=Guide(look,step){tried->
   guide=null
   // Có thể vừa bật lịch sử sao chép ngay trong hướng dẫn.
   if(p.getBoolean("history",false)!=kept && built=="clip"){fill(built);fit()}
   sync()
   if(tried){
    go("");home.scroll.smoothScrollTo(0,0)
    stage.postDelayed({if(!isDestroyed && page.isEmpty()){tryout?.requestFocus();window.insetsController?.show(WindowInsets.Type.ime())}},Look.LEAVE+120)
   }
  }
 }
 private val samples by lazy{KeySounds(this)}
 override fun onDestroy(){samples.close();guide?.drop();guide=null;super.onDestroy()}
 override fun onResume(){super.onResume();if(built=="translate")reload() else sync()}

 // ----- Hai cột và chuyển trang -----
 /** Dựng lại tất cả, dùng khi mới mở, đổi sáng tối hoặc khôi phục cài đặt. */
 private fun build(id:String){
  val y=if(::home.isInitialized)home.scroll.scrollY else 0
  look=Look(this);night=resources.configuration.uiMode and 48
  stage.removeAllViews();stage.setBackgroundColor(look.ground)
  page=id;built="";rows.clear()
  home=Page(look,"Zenboard",null).also(::fillHome)
  pane=FrameLayout(this).apply{setBackgroundColor(look.ground)}
  stage.addView(home);stage.addView(pane)
  place();home.scroll.post{home.scroll.scrollTo(0,y)}
 }
 private fun width()=stage.width.takeIf{it>0}?:resources.displayMetrics.widthPixels
 private fun column()=(width()*2/5).coerceIn(dp(280),dp(380))
 private fun shown()=page.ifEmpty{if(wide)"type" else ""}
 /** Đặt mọi thứ vào đúng chỗ cuối cùng, không chuyển động. */
 private fun place(){
  wide=width()>=dp(640)
  home.animate().cancel();pane.animate().cancel()
  home.layoutParams=FrameLayout.LayoutParams(if(wide)column() else -1,-1)
  pane.layoutParams=FrameLayout.LayoutParams(-1,-1).apply{marginStart=if(wide)column() else 0}
  if(built!=shown())fill(shown())
  settle();fit();hookBack()
 }
 private fun settle(){
  val open=shown().isNotEmpty()
  home.translationX=0f;home.alpha=1f;pane.translationX=0f;pane.alpha=1f;pane.elevation=0f
  home.visibility=if(open && !wide)View.INVISIBLE else View.VISIBLE
  pane.visibility=if(open)View.VISIBLE else View.GONE
  if(!open){pane.removeAllViews();built=""}
  mark()
 }
 private fun fit(){
  val (l,t,r,b)=insets
  home.fit(if(wide)column() else width(),l,t,if(wide)0 else r,b)
  (pane.getChildAt(0) as? Page)?.solo(wide && !searched && built!=FIND)
  (pane.getChildAt(0) as? Page)?.fit(if(wide)width()-column() else width(),if(wide)0 else l,t,r,b)
 }
 private fun fill(id:String){
  gates.clear();shows.clear();refresh={};pane.removeAllViews();built=id
  waiting.clear();stage.removeCallbacks(drip)
  if(id.isNotEmpty())pane.addView(screen(id))
  // Chờ trang trượt vào xong rồi mới vẽ các hình mẫu.
  if(waiting.isNotEmpty())stage.postDelayed(drip,if(wide || !ValueAnimator.areAnimatorsEnabled())0L else Look.ENTER+30)
 }
 /** Các hình mẫu còn chờ, mỗi khung hình vẽ một cái để trang mở ngay và cuộn không khựng. */
 private val waiting=ArrayDeque<()->Unit>()
 private val drip=object:Runnable{override fun run(){if(isDestroyed)return;waiting.removeFirstOrNull()?.invoke();if(waiting.isNotEmpty())stage.postOnAnimation(this)}}
 /** Phần nằm dưới màn hình đầu của trang nặng, dựng sau khi trang đã hiện. */
 private fun rest(f:()->Unit){if(probe!=null)f() else waiting.add{f();gate()}}
 private fun flush(){stage.removeCallbacks(drip);while(true)(waiting.removeFirstOrNull()?:break)()}
 private fun hideKeys(){currentFocus?.let{getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0);it.clearFocus()}}
 private fun go(id:String,spot:String=""){
  if(id==page && spot.isEmpty())return
  hideKeys()
  val before=shown();page=id
  val after=shown()
  home.animate().cancel();pane.animate().cancel()
  val still=!ValueAnimator.areAnimatorsEnabled()
  val w=width().toFloat()
  if(after.isEmpty()){
   // Về danh sách: trang cũ trượt ra rồi mới bỏ, danh sách đã nằm sẵn bên dưới.
   sync();home.visibility=View.VISIBLE;hookBack()
   if(still){settle();return}
   if(home.translationX==0f){home.translationX=-w*.2f;home.alpha=.6f}
   pane.elevation=dp(12).toFloat()
   home.animate().translationX(0f).alpha(1f).setDuration(Look.LEAVE).setInterpolator(Look.EASE).withLayer().start()
   pane.animate().translationX(w).setDuration(Look.LEAVE).setInterpolator(Look.EASE).withLayer().withEndAction{settle();fit()}.start()
   return
  }
  if(built!=after)fill(after)
  fit();hookBack();sync()
  if(still){settle();point(spot);return}
  if(before.isEmpty()){
   if(pane.visibility!=View.VISIBLE)pane.translationX=w
   pane.visibility=View.VISIBLE;pane.alpha=1f;pane.elevation=dp(12).toFloat()
   home.animate().translationX(-w*.2f).alpha(.6f).setDuration(Look.ENTER).setInterpolator(Look.EASE).withLayer().start()
   pane.animate().translationX(0f).setDuration(Look.ENTER).setInterpolator(Look.EASE).withLayer().withEndAction{settle();point(spot)}.start()
  }else{
   settle()
   (pane.getChildAt(0) as Page).let{v->
    v.alpha=0f;v.translationY=dp(10).toFloat()
    v.animate().alpha(1f).translationY(0f).setDuration(Look.STATE).setInterpolator(Look.EASE).start()
   }
   point(spot)
  }
 }
 private fun back(){if(page!=FIND && searched)go(FIND) else{searched=false;query="";go("")}}
 /** Cuộn tới dòng [name] và nháy nền để dễ thấy. */
 private fun point(name:String){
  if(name.isEmpty())return
  val sheet=pane.getChildAt(0) as? Page?:return
  flush()
  sheet.post{
   val v=sheet.body.findViewWithTag<View>(name)?:return@post
   // Mục chỉ hiện với một giao diện khác thì vẫn mở ra cho thấy.
   var up:View?=v;while(up!=null && up!==sheet.body){if(up.visibility==View.GONE){up.visibility=View.VISIBLE;val hid=up;shows.removeAll{it.first===hid};sheet.post{point(name)};return@post};up=up.parent as? View}
   val r=android.graphics.Rect(0,0,v.width,v.height)
   sheet.body.offsetDescendantRectToMyCoords(v,r)
   sheet.scroll.scrollTo(0,maxOf(0,r.top-dp(90)))
   val flash=GradientDrawable().apply{setColor(look.accent);cornerRadius=dp(16).toFloat();alpha=0;setBounds(0,0,v.width,v.height)}
   v.overlay.add(flash)
   ValueAnimator.ofInt(0,46,0,46,0).apply{
    duration=1300;addUpdateListener{flash.alpha=it.animatedValue as Int;v.invalidate()}
    addListener(object:android.animation.AnimatorListenerAdapter(){override fun onAnimationEnd(a:android.animation.Animator){v.overlay.remove(flash)}})
   }.start()
   v.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
  }
 }
 private fun hookBack(){
  if(Build.VERSION.SDK_INT<33)return
  val hook=backHook as OnBackInvokedCallback?
  // Hai cột thì danh sách luôn hiện, quay lại là thoát, trừ khi đang ở kết quả tìm kiếm.
  val need=page.isNotEmpty() && (!wide || searched || page==FIND)
  if(need && hook==null){
   val h=if(Build.VERSION.SDK_INT>=34)Peel() else OnBackInvokedCallback{back()}
   onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,h);backHook=h
  }else if(!need && hook!=null){onBackInvokedDispatcher.unregisterOnBackInvokedCallback(hook);backHook=null}
 }
 /** Vuốt quay lại: trang dời theo ngón tay để thấy danh sách phía sau. */
 @android.annotation.TargetApi(34) private inner class Peel:OnBackAnimationCallback{
  private fun live()=!wide && !(searched && page!=FIND) && ValueAnimator.areAnimatorsEnabled()
  override fun onBackStarted(e:BackEvent){if(live()){home.animate().cancel();pane.animate().cancel();home.visibility=View.VISIBLE;pane.elevation=dp(12).toFloat()}}
  override fun onBackProgressed(e:BackEvent){if(live()){
   val t=e.progress
   pane.translationX=width()*.24f*t;home.translationX=-width()*.2f*(1-t);home.alpha=.6f+.4f*t
  }}
  override fun onBackCancelled(){if(live())settle()}
  override fun onBackInvoked()=back()
 }
 @Deprecated("Android 12 trở xuống") override fun onBackPressed(){@Suppress("DEPRECATION") if(page.isEmpty() || (wide && !searched && page!=FIND))super.onBackPressed() else back()}

 // ----- Tìm cài đặt -----
 private class Hit(val page:String,val part:String,val name:String,val note:String)
 /** Khác null khi đang dò các trang để lập danh mục, lúc đó không dựng khung nhìn nào. */
 private var probe:ArrayList<Hit>?=null
 private var where=""
 private val index by lazy{
  val list=ArrayList<Hit>()
  probe=list
  try{for(g in groups){where=g.id;list.add(Hit(g.id,"",g.name,""));content(g.id,Page(look,"",null))}}finally{probe=null}
  list.map{it to key("${it.name} ${it.note} ${it.part} ${groupName(it.page)}")}
 }
 private fun key(s:String)=Marks.plain(s.lowercase())
 private fun groupName(id:String)=groups.first{it.id==id}.name
 private fun find(s:String):List<Hit>{
  val words=key(s).split(' ').filter{it.isNotEmpty()}
  if(words.isEmpty())return emptyList()
  return index.filter{(_,k)->words.all{it in k}}.map{it.first}.sortedBy{h->val n=key(h.name);if(n.startsWith(words[0]))0 else if(words.all{it in n})1 else 2}.take(40)
 }
 private fun finding(at:Page){
  val field=Field(look,"","Ví dụ: rung, ảnh nền, dấu kiểu mới",query)
  field.edit.contentDescription="Tìm trong cài đặt"
  field.edit.imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
  at.pin(field)
  val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};at.body.addView(list)
  fun draw(){
   list.removeAllViews()
   val hits=if(query.isBlank())COMMON.mapNotNull{n->index.firstOrNull{it.first.name==n}?.first} else find(query)
   if(hits.isEmpty()){
    empty(list,R.drawable.g_search,"Không thấy mục nào","Thử một từ ngắn hơn. Gõ không dấu cũng tìm được.");return
   }
   val c=Card(list,if(query.isBlank())"Hay tìm" else "${hits.size} kết quả")
   for(h in hits)c.button(h.name,if(h.part.isEmpty())"Mở trang" else listOf(groupName(h.page),h.part).filter{it.isNotEmpty()}.joinToString(", mục ")){searched=true;go(h.page,if(h.part.isEmpty())"" else h.name)}
  }
  field.edit.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
   override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
   override fun afterTextChanged(s:android.text.Editable?){query=s.toString();draw()}
  })
  draw()
  if(query.isEmpty())field.postDelayed({if(page==FIND && !isDestroyed){field.edit.requestFocus();window.insetsController?.show(WindowInsets.Type.ime())}},Look.ENTER)
 }

 // ----- Khối dựng giao diện -----
 private fun screen(id:String):Page{
  val at=Page(look,if(id==FIND)"Tìm cài đặt" else groupName(id)){back()}
  groups.firstOrNull{it.id==id}?.let{at.badge(cap(it.icon,24))}
  content(id,at);gate()
  return at
 }
 private fun content(id:String,at:Page){
  val b=at.body
  when(id){FIND->finding(at);"type"->typing(b);"fix"->fixing(b);"short"->shortcuts(b);"voice"->talking(b);"translate"->translationPage(b);"theme"->themes(at);"keys"->keyPage(at);"look"->layoutPage(b);"tools"->toolbar(b);"feel"->feeling(b)
   "clip"->clipboard(b);"snips"->snippets(b);"backup"->backup(b);"report"->reporting(b);else->about(b)}
 }
 /** Các dòng chỉ có tác dụng khi một mục khác đang bật: mờ đi và không nhận chạm khi mục đó tắt. */
 private val gates=ArrayList<Pair<View,()->Boolean>>()
 private val shows=ArrayList<Pair<View,()->Boolean>>()
 private fun gate(){
  val turn=shows.filter{(v,ok)->(v.visibility==View.VISIBLE)!=ok()}
  if(turn.isNotEmpty()){
   (turn[0].first.parent as? ViewGroup)?.let{if(it.isLaidOut && ValueAnimator.areAnimatorsEnabled())android.transition.TransitionManager.beginDelayedTransition(it,android.transition.AutoTransition().setDuration(Look.STATE).setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER))}
   for((v,ok) in turn)v.visibility=if(ok())View.VISIBLE else View.GONE
  }
  fun able(v:View,on:Boolean){v.isEnabled=on;if(v is ViewGroup)for(i in 0 until v.childCount)able(v.getChildAt(i),on)}
  for((v,ok) in gates){val on=ok();if(v.isEnabled!=on)able(v,on);v.alpha=if(on)1f else .42f}
 }
 private fun on(key:String,start:Boolean=true)={p.getBoolean(key,start)}
 private fun title(parent:LinearLayout,s:String)=parent.addView(look.label(s,14f,look.soft,true).apply{isAccessibilityHeading=true},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(16);marginStart=dp(4);bottomMargin=dp(8)})
 private fun hint(parent:LinearLayout,s:String){if(probe==null)parent.addView(look.note(s),LinearLayout.LayoutParams(-1,-2).apply{marginStart=dp(4);marginEnd=dp(4);topMargin=dp(2);bottomMargin=dp(6)})}
 private fun chevron()=look.icon(R.drawable.g_next).apply{alpha=.8f;scaleX=.8f;scaleY=.8f}
 private fun empty(parent:LinearLayout,icon:Int,name:String,note:String){
  parent.addView(LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(24),dp(36),dp(24),dp(28))
   addView(cap(icon,40))
   addView(look.label(name,17f,look.ink,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(14)})
   addView(look.label(note,15f,look.soft).apply{gravity=Gravity.CENTER;setLineSpacing(0f,1.12f)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)})
  })
 }
 /** Biểu tượng nét mảnh một màu, không nền: đen trên nền sáng, trắng trên nền tối. */
 private fun cap(res:Int,size:Int)=look.icon(res,look.ink).apply{
  scaleType=ImageView.ScaleType.FIT_CENTER
  layoutParams=LinearLayout.LayoutParams(dp(size),dp(size))
 }
 /** Đoạn diễn mẫu lặp lại ngay trong trang, dùng chính bàn phím thu nhỏ của hướng dẫn. */
 private fun demo(b:LinearLayout,title:String){
  if(probe!=null)return
  val l=Guide.LESSONS.first{it.title==title}
  val say=look.label(l.lines[0],14.5f,look.ink,true).apply{gravity=Gravity.CENTER;minLines=2;setPadding(dp(12),dp(10),dp(12),dp(2))}
  val show=GuideStage(look){i->say.text=l.lines[i]}
  b.addView(LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL;background=round(look.card,dp(24));setPadding(dp(10),dp(10),dp(10),dp(10));clipToOutline=true
   addView(show,LinearLayout.LayoutParams(-1,-2));addView(say,LinearLayout.LayoutParams(-1,-2))
   if(l.lines.size>1)addView(LinearLayout(context).apply{
    gravity=Gravity.CENTER
    l.lines.forEachIndexed{i,s->addView(look.label("${i+1}",13.5f,look.accent,true).apply{
     gravity=Gravity.CENTER;background=look.ripple(round(look.tint,dp(16)));contentDescription="Xem lại: $s";accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{show.jump(i)}
    },LinearLayout.LayoutParams(dp(48),dp(32)).apply{marginStart=dp(4);marginEnd=dp(4)})}
   },LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)})
  },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(6)})
  show.play(l)
 }
 /** Một thẻ gồm nhiều dòng, ngăn nhau bằng đường mảnh. */
 private inner class Card(parent:LinearLayout,private val part:String="",only:(()->Boolean)?=null){
  val box=LinearLayout(this@Settings).apply{orientation=LinearLayout.VERTICAL;background=round(look.card,dp(24));clipToOutline=true}
  init{
   if(probe==null){
    // Thẻ có điều kiện nằm chung khung với tên của nó để ẩn hiện cùng lúc.
    val at=if(only==null)parent else LinearLayout(this@Settings).apply{orientation=LinearLayout.VERTICAL;visibility=if(only())View.VISIBLE else View.GONE;parent.addView(this,LinearLayout.LayoutParams(-1,-2));shows.add(this to only)}
    if(part.isNotEmpty())title(at,part)
    at.addView(box,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
   }
  }
  /** Khi đang lập danh mục tìm kiếm thì chỉ ghi lại tên. */
  private fun seek(name:String,note:String):Boolean{probe?.add(Hit(where,part.ifEmpty{groupName(where)},name,note))?:return false;return true}
  fun add(v:View,inset:Int=16){
   if(box.childCount>0)box.addView(View(this@Settings).apply{setBackgroundColor(look.line)},LinearLayout.LayoutParams(-1,maxOf(1,dp(1)/2)).apply{marginStart=dp(inset);marginEnd=dp(16)})
   box.addView(v,LinearLayout.LayoutParams(-1,-2))
  }
  private fun put(v:View,name:String,needs:(()->Boolean)?){v.tag=name;add(v);if(needs!=null)gates.add(v to needs)}
  private fun texts(name:String,note:String,color:Int=look.ink)=LinearLayout(this@Settings).apply{
   orientation=LinearLayout.VERTICAL
   addView(look.label(name,16.5f,color))
   if(note.isNotEmpty())addView(look.note(note),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(2)})
  }
  fun row()=LinearLayout(this@Settings).apply{gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(60);setPadding(dp(16),dp(11),dp(14),dp(11));background=look.ripple(ColorDrawable(look.card))}
  private fun column()=LinearLayout(this@Settings).apply{orientation=LinearLayout.VERTICAL;clipToPadding=false;setPadding(dp(16),dp(14),dp(16),dp(16))}
  fun toggle(key:String,name:String,note:String="",on:Boolean=false,needs:(()->Boolean)?=null,changed:((Boolean)->Unit)?=null){
   if(seek(name,note))return
   val sw=Knob(look,p.getBoolean(key,on))
   val r=row()
   r.addView(texts(name,note),LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(14)})
   r.addView(sw,LinearLayout.LayoutParams(dp(50),dp(30)))
   r.accessibilityDelegate=Look.role("android.widget.Switch"){sw.on}
   r.setOnClickListener{
    val b=!sw.on
    sw.set(b)
    val edit=p.edit().putBoolean(key,b)
    if(key=="history")edit.putLong("historySince",System.currentTimeMillis())
    edit.apply();gate();changed?.invoke(b)
   }
   put(r,name,needs)
  }
  fun button(name:String,note:String="",danger:Boolean=false,more:Boolean=false,f:()->Unit){
   if(seek(name,note))return
   val r=row()
   r.addView(texts(name,note,if(danger)look.bad else if(more)look.accent else look.ink),LinearLayout.LayoutParams(0,-2,1f))
   if(more)r.addView(look.icon(R.drawable.g_plus,look.ink)) else if(!danger)r.addView(chevron())
   r.accessibilityDelegate=Look.role("android.widget.Button")
   r.setOnClickListener{f()};put(r,name,null)
  }
  /** [order] là thứ tự bày ra, tính theo số đã lưu, để giá trị cũ của người dùng không đổi nghĩa. */
  fun choice(key:String,name:String,vararg list:String,note:String="",order:List<Int> =list.indices.toList(),needs:(()->Boolean)?=null,changed:((View)->Unit)?=null){
   if(seek(name,note+" "+list.joinToString(" ")))return
   val col=column()
   col.addView(texts(name,note))
   col.addView(Segment(look,name,order.map{list[it]},order.indexOf(int(key,list.size-1))){at,v->
    if(p.getInt(key,0)!=order[at]){p.edit().putInt(key,order[at]).apply();gate()}
    changed?.invoke(v)
   },LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
   put(col,name,needs)
  }
  /** Lưới ô chọn, mỗi ô một hình nhỏ và một tên. Chạm lại ô đang chọn vẫn gọi [changed] để nghe hay xem lại. */
  fun picks(key:String,name:String,cells:List<Pair<Int,String>>,note:String="",order:List<Int> =cells.indices.toList(),across:Int=4,needs:(()->Boolean)?=null,changed:()->Unit){
   if(seek(name,note+" "+cells.joinToString(" "){it.second}))return
   val col=column();col.addView(texts(name,note))
   val across=if(resources.configuration.fontScale>1.3f)2 else across
   val all=ArrayList<LinearLayout>()
   fun paint(){val now=int(key,cells.size-1);all.forEach{c->val on=c.tag==now
    (c.background as RippleDrawable).getDrawable(0).let{(it as GradientDrawable).apply{setColor(if(on)look.tint else look.well);setStroke(dp(2),if(on)look.accent else 0)}}
    (c.getChildAt(1) as TextView).setTextColor(if(on)look.accent else look.ink);c.isSelected=on}}
   for(part in order.chunked(across)){
    val l=LinearLayout(this@Settings)
    for(i in part)l.addView(LinearLayout(this@Settings).apply{
     orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;tag=i;minimumHeight=dp(76);setPadding(dp(4),dp(8),dp(4),dp(8));background=look.ripple(round(look.well,dp(16)))
     addView(cap(cells[i].first,26))
     addView(look.label(cells[i].second,13f,look.ink,true).apply{gravity=Gravity.CENTER;maxLines=2},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)})
     contentDescription="$name: ${cells[i].second}";accessibilityDelegate=Look.role("android.widget.RadioButton"){int(key,cells.size-1)==i}
     setOnClickListener{v->
      p.edit().putInt(key,i).apply();paint();gate();changed()
      if(ValueAnimator.areAnimatorsEnabled()){v.scaleX=.93f;v.scaleY=.93f;v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()}
     }
     all.add(this)
    },LinearLayout.LayoutParams(0,-1,1f).apply{marginStart=dp(4);marginEnd=dp(4)})
    repeat(across-part.size){l.addView(Space(this@Settings),LinearLayout.LayoutParams(0,dp(76),1f).apply{marginStart=dp(4);marginEnd=dp(4)})}
    col.addView(l,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8);marginStart=-dp(4);marginEnd=-dp(4)})
   }
   paint();put(col,name,needs)
  }
  /** Lựa chọn có hình mẫu vẽ bằng chính bàn phím. */
  fun tiles(key:String,name:String,list:List<String>,note:String,across:Int,art:(Int)->Skin,rows:List<String>,height:Int,changed:()->Unit):()->Unit{
   if(seek(name,note+" "+list.joinToString(" ")))return{}
   val col=column();col.addView(texts(name,note))
   val across=if(resources.configuration.fontScale>1.3f)2 else across
   val boards=ArrayList<MiniBoard>();val cells=ArrayList<LinearLayout>()
   fun paint(){val now=int(key,list.size-1);cells.forEachIndexed{i,c->
    (c.background as LayerDrawable).let{(it.getDrawable(0) as GradientDrawable).setStroke(dp(2),if(i==now)look.accent else 0)}
    (c.getChildAt(1) as TextView).setTextColor(if(i==now)look.accent else look.ink);c.isSelected=i==now}}
   for(part in list.indices.chunked(across)){
    val l=LinearLayout(this@Settings)
    for(i in part)l.addView(LinearLayout(this@Settings).apply{
     orientation=LinearLayout.VERTICAL;setPadding(dp(5),dp(5),dp(5),dp(4))
     background=LayerDrawable(arrayOf(round(0,dp(17)),look.ripple(round(0,dp(17)))))
     addView(MiniBoard(context,height,rows).rounded(dp(12)).also(boards::add))
     addView(look.label(list[i],14f,look.ink,true).apply{gravity=Gravity.CENTER;setPadding(0,dp(6),0,dp(4))},LinearLayout.LayoutParams(-1,-2))
     contentDescription="$name: ${list[i]}";accessibilityDelegate=Look.role("android.widget.RadioButton"){int(key,list.size-1)==i}
     setOnClickListener{if(p.getInt(key,0)!=i){p.edit().putInt(key,i).apply();paint();changed()}}
     cells.add(this)
    },LinearLayout.LayoutParams(0,-2,1f))
    repeat(across-part.size){l.addView(Space(this@Settings),LinearLayout.LayoutParams(0,1,1f))}
    col.addView(l,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8);marginStart=-dp(5);marginEnd=-dp(5)})
   }
   val draw={boards.forEachIndexed{i,m->m.show(art(i))}}
   boards.forEachIndexed{i,m->waiting.add{m.show(art(i));m.appear()}}
   paint();put(col,name,null)
   return draw
  }
  fun slider(key:String,name:String,note:String,start:Int,normal:Int=-1,needs:(()->Boolean)?=null,changed:()->Unit){
   if(seek(name,note))return
   val col=column().apply{setPadding(dp(16),dp(14),dp(16),dp(8))}
   val value=look.label("",15.5f,look.accent,true)
   fun say(n:Int)=if(n==normal)"Chuẩn" else "$n%"
   col.addView(LinearLayout(this@Settings).apply{
    addView(texts(name,note),LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(12)});addView(value)
   })
   val bar=SeekBar(this@Settings).apply{
    max=100;progress=p.getInt(key,start);value.text=say(progress);contentDescription=name;keyProgressIncrement=5
    fun rail(c:Int)=GradientDrawable().apply{setColor(c);cornerRadius=dp(3).toFloat()}
    progressDrawable=LayerDrawable(arrayOf(rail(look.well),ClipDrawable(rail(look.accent),Gravity.START,ClipDrawable.HORIZONTAL))).apply{
     setId(0,android.R.id.background);setId(1,android.R.id.progress)
     for(i in 0..1){setLayerHeight(i,dp(6));setLayerGravity(i,Gravity.CENTER_VERTICAL or Gravity.FILL_HORIZONTAL)}
    }
    thumb=GradientDrawable().apply{shape=GradientDrawable.OVAL;setColor(look.accent);setStroke(dp(3),look.card);setSize(dp(26),dp(26))}
    splitTrack=false;minimumHeight=dp(48);setPadding(dp(14),0,dp(14),0)
    setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
     override fun onProgressChanged(b:SeekBar,n:Int,user:Boolean){
      // Gần mức chuẩn thì hút về đúng mức chuẩn.
      val v=if(user && normal>=0 && kotlin.math.abs(n-normal)<=2)normal else n
      value.text=say(v);p.edit().putInt(key,v).apply();changed()}
     override fun onStartTrackingTouch(b:SeekBar){b.parent.requestDisallowInterceptTouchEvent(true)}
     override fun onStopTrackingTouch(b:SeekBar){}
    })
   }
   // Nút bớt và thêm cho người khó kéo chính xác.
   col.addView(LinearLayout(this@Settings).apply{
    gravity=Gravity.CENTER_VERTICAL
    addView(look.iconButton(R.drawable.g_minus,"$name: bớt",look.soft){bar.progress-=5},LinearLayout.LayoutParams(dp(48),dp(48)))
    addView(bar,LinearLayout.LayoutParams(0,dp(48),1f))
    addView(look.iconButton(R.drawable.g_plus,"$name: thêm",look.soft){bar.progress+=5},LinearLayout.LayoutParams(dp(48),dp(48)))
   },LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(2);marginStart=-dp(12);marginEnd=-dp(12)})
   put(col,name,needs)
  }
  fun text(s:String){if(seek(s,""))return;add(look.label(s,15f,look.soft).apply{setPadding(dp(16),dp(13),dp(16),dp(14));setLineSpacing(0f,1.16f)})}
 }
 private fun ask(s:String,note:String="",yes:String="Xóa",f:()->Unit){Sheet(look,s,note).button(yes,true,true){f();true}.button("Hủy").show()}

 // ----- Màn hình đầu -----
 private val rows=ArrayList<Triple<Group,LinearLayout,TextView>>()
 private var hero:MiniBoard?=null
 private var heroTap:View?=null
  private var worn=""
  private var tryout:EditText?=null
  private var skins:FrameLayout?=null
  private var quick=-1
  private fun previewRows():List<String> = if(InputPolicy.noDigits(if(int("skin",2)==Skin.BERRY)!p.getBoolean("berryDigits",false) else p.getBoolean("hideDigits",false),p.getInt("input",0)==1)) MiniBoard.FULL
   else listOf("1 2 3 4 5 6 7 8 9 0")+MiniBoard.FULL
  private fun fillHome(at:Page){
  val body=at.body
  body.addView(LinearLayout(this).apply{
   gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(50);setPadding(dp(16),0,dp(16),0);background=look.ripple(round(look.card,dp(25)));contentDescription="Tìm cài đặt"
   addView(look.icon(R.drawable.g_search));addView(look.label("Tìm cài đặt",16f,look.soft),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(12)})
   accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{searched=false;query="";go(FIND)}
  },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  status=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  body.addView(status);state=-1
  // Ô gõ thử nằm ngay trên bàn phím thu nhỏ đang mặc giao diện hiện tại, chạm vào bàn phím để đổi.
  val shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=round(look.card,dp(26));clipToOutline=true}
  shell.addView(object:EditText(this){override fun isSuggestionsEnabled()=false}.apply{
   tryout=this;hint="Gõ thử ở đây";maxLines=5;gravity=Gravity.CENTER_VERTICAL;isSaveEnabled=false;textSize=17f;minHeight=dp(58)
   setTextColor(look.ink);setHintTextColor(look.soft);setPadding(dp(18),dp(14),dp(18),dp(14));background=null
   inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
   setOnFocusChangeListener{_,has->shell.foreground=if(has)GradientDrawable().apply{setColor(0);cornerRadius=dp(26).toFloat();setStroke(dp(2),look.accent)} else null}
  },LinearLayout.LayoutParams(-1,-2))
  val shownRows=previewRows()
  val board=MiniBoard(this,38,shownRows);hero=board;worn=""
  shell.addView(FrameLayout(this).apply{
   clipToOutline=true;background=round(0,dp(18));outlineProvider=object:ViewOutlineProvider(){override fun getOutline(v:View,o:android.graphics.Outline){o.setRoundRect(0,0,v.width,v.height,dp(18).toFloat())}}
   addView(board)
   addView(View(context).apply{
    heroTap=this;background=look.ripple(ColorDrawable(0));contentDescription="Đổi giao diện bàn phím";accessibilityDelegate=Look.role("android.widget.Button")
    setOnClickListener{go("theme")}
   },FrameLayout.LayoutParams(-1,dp(38*shownRows.size+15)))
  },LinearLayout.LayoutParams(-1,-2).apply{marginStart=dp(10);marginEnd=dp(10)})
  // Đổi giao diện ngay tại đây, không phải vào trang con.
  skins=FrameLayout(this).also{shell.addView(it,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(10),dp(10),dp(10),dp(10))})};quick=-1
  body.addView(shell,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  body.addView(LinearLayout(this).apply{
   gravity=Gravity.CENTER_VERTICAL;setPadding(dp(18),dp(16),dp(14),dp(16));contentDescription="$GUIDE, tập từng thao tác ngay trên bàn phím"
   background=RippleDrawable(ColorStateList.valueOf(0x33ffffff),GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xff16988c.toInt(),0xff00706a.toInt(),0xff0a4a63.toInt())).apply{cornerRadius=dp(24).toFloat()},round(-1,dp(24)))
   addView(LinearLayout(context).apply{
    orientation=LinearLayout.VERTICAL
    addView(look.label(GUIDE,18f,-1,true));addView(look.label("Vuốt để xóa, gọi điện, làm toán… tập ngay trên bàn phím",14f,0xd9ffffff.toInt()).apply{setLineSpacing(0f,1.1f)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(3)})
   },LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(14)})
   addView(look.label("Tập thử",15f,0xff00645f.toInt(),true).apply{gravity=Gravity.CENTER;background=round(-1,dp(21));setPadding(dp(18),0,dp(18),0)},LinearLayout.LayoutParams(-2,dp(42)))
   accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{relearn()}
  },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(4)})
  for((part,list) in groups.groupBy{it.part}.toSortedMap(compareBy{listOf("Bàn phím","Gõ chữ","Dữ liệu của bạn","Trợ giúp").indexOf(it)})){
   val big=if(part=="Bàn phím")list.take(4) else emptyList()
   if(big.isNotEmpty()){
    title(body,part)
    for(pair in big.chunked(2))body.addView(LinearLayout(this).apply{for((n,g) in pair.withIndex()){
     val now=look.label("",13.5f,look.soft).apply{maxLines=2;minLines=2;ellipsize=android.text.TextUtils.TruncateAt.END}
     val tile=LinearLayout(context).apply{
      orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(14),dp(12),dp(12));background=look.ripple(round(look.card,dp(24)))
      addView(cap(g.icon,26));addView(look.label(g.name,16f,look.ink,true).apply{maxLines=2},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)});addView(now,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(2)})
      accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{searched=false;query="";go(g.id)}
     }
     addView(tile,LinearLayout.LayoutParams(0,-1,1f).apply{if(n==0)marginEnd=dp(5) else marginStart=dp(5)});rows.add(Triple(g,tile,now))
    }},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
   }
   val c=Card(body,if(big.isEmpty())part else "")
   for(g in list-big.toSet()){
    val now=look.note("").apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END}
    val row=LinearLayout(this).apply{
     gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(68);setPadding(dp(14),dp(11),dp(12),dp(11));background=look.ripple(ColorDrawable(look.card))
     addView(cap(g.icon,26))
     addView(LinearLayout(context).apply{
      orientation=LinearLayout.VERTICAL;addView(look.label(g.name,16.5f,look.ink,true));addView(now,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(1)})
     },LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(14)})
     addView(chevron());accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{searched=false;query="";go(g.id)}
    }
    c.add(row,54);rows.add(Triple(g,row,now))
   }
  }
  // Chỉ giới thiệu ứng dụng khác khi bàn phím đã dùng được. Nút tải mở trang tải bằng trình duyệt.
  appSlot=FrameLayout(this).also{body.addView(it,LinearLayout.LayoutParams(-1,-2))}
  drawStatus(true)
  sync()
 }
 /** Ghi lại giá trị đang dùng của từng nhóm, chỉ vẽ lại bàn phím thu nhỏ khi giao diện thật sự đổi. */
 private fun sync(){
  int("skin",2).let{k->if(k!=quick)skins?.run{quick=k;removeAllViews();addView(Segment(look,"Giao diện",SKINS,k){i,_->if(p.getInt("skin",0)!=i){quick=i;p.edit().putInt("skin",i).apply();if(built=="theme" || built=="keys" || built=="look")reload();sync()}})}}
  for((g,_,now) in rows)g.now().let{if(now.text.toString()!=it)now.text=it}
  val look=listOf("skin","shape","gapX","gapY","clear","photoFocus","glassStyle","frost","bend","rim","spring","glassDynamic").joinToString{"${p.all[it]}"}+p.getBoolean("photo",false)+Photo.exists(this)+night+previewRows().size
  if(look==worn)return
  worn=look
  // Lần đầu: để danh sách hiện ra trước, bàn phím thu nhỏ vẽ ngay sau đó.
  val board=hero?:return
  val first=board.isEmpty()
  previewRows().let{rows->board.lay(rows);heroTap?.run{layoutParams=layoutParams.apply{height=dp(38*rows.size+15)}}}
  if(first)stage.postDelayed({if(!isDestroyed && board===hero){board.show(Skin.of(this));board.appear()}},90) else board.show(Skin.of(this))
 }
 private fun mark(){
  for((g,row,_) in rows){val on=wide && g.id==shown();row.background=look.ripple(if(row.orientation==LinearLayout.VERTICAL)round(if(on)look.tint else look.card,dp(24)) else ColorDrawable(if(on)look.tint else look.card));row.isSelected=on}
 }
 /** Đang ở bước nào: 0 chưa bật, 1 đã bật nhưng chưa chọn, 2 đang dùng. */
 private fun current():Int{
  val imm=getSystemService(InputMethodManager::class.java)
  // Từ Android 14, tên bàn phím đang dùng chỉ đọc được qua InputMethodManager.
  if(Build.VERSION.SDK_INT>=34 && imm.currentInputMethodInfo?.packageName==packageName)return 2
  if(android.provider.Settings.Secure.getString(contentResolver,"default_input_method").orEmpty().startsWith("$packageName/"))return 2
  return if(imm.enabledInputMethodList.any{it.packageName==packageName})1 else 0
 }
 private lateinit var appSlot:FrameLayout
 private fun drawStatus(force:Boolean){
  val box=status?:return
  val now=current()
  if(!force && now==state)return
  state=now;box.removeAllViews()
  appSlot.visibility=if(now==2)View.VISIBLE else View.GONE
  if(now==2 && appSlot.childCount==0){
   val style=ZenApps.Style(ZenApps.BOARD,look.dark,look.card,look.ink,look.soft,20f,false,p)
   appSlot.addView(ZenApps(this,style),FrameLayout.LayoutParams(-1,-2).apply{topMargin=dp(6);bottomMargin=dp(6)})
  }
  if(now==2){
   box.addView(LinearLayout(this).apply{
    gravity=Gravity.CENTER_VERTICAL;background=round(look.goodTint,dp(16));setPadding(dp(12),dp(7),dp(16),dp(7))
    addView(look.icon(R.drawable.g_done,look.ink).apply{scaleX=.85f;scaleY=.85f})
    addView(look.label("Đang là bàn phím của máy",14.5f,look.good,true),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(8)})
   },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
   return
  }
  val c=Card(box)
  c.add(look.label("Còn ${2-now} bước là dùng được",18f,look.ink,true).apply{setPadding(dp(16),dp(16),dp(16),dp(12))})
  fun step(i:Int,name:String,note:String,f:()->Unit){
   val done=now>i;val live=now==i
   c.add(LinearLayout(this).apply{
    gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(66);setPadding(dp(16),dp(12),dp(14),dp(12));background=look.ripple(ColorDrawable(look.card))
    val face=round(if(done)look.good else if(live)look.accent else look.well,dp(16))
    if(done)addView(look.icon(R.drawable.g_done,look.card).apply{background=face},LinearLayout.LayoutParams(dp(32),dp(32)))
    else addView(look.label("${i+1}",15f,if(live)look.onAccent else look.soft,true).apply{gravity=Gravity.CENTER;background=face},LinearLayout.LayoutParams(dp(32),dp(32)))
    addView(LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;addView(look.label(name,16.5f,if(done || live)look.ink else look.soft));addView(look.note(note))},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(14)})
    if(live)addView(chevron())
    if(done || live)setOnClickListener{f()}
   },62)
  }
  step(0,"Bật bàn phím","Gạt công tắc Zenboard trong danh sách"){startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))}
  step(1,"Chọn Zenboard","Đặt làm bàn phím đang dùng"){openPicker()}
 }

 // ----- Gõ chữ -----
 private fun typing(b:LinearLayout){
  val telex={p.getInt("input",0)==0}
  Card(b,"Bộ gõ").apply{
   choice("input","Gõ dấu bằng","Telex","VNI","English",note="VNI: 1 sắc, 2 huyền, 3 hỏi, 4 ngã, 5 nặng, 6 â ê ô, 7 ơ ư, 8 ă, 9 đ, 0 bỏ thanh. Gõ trùng số để lấy lại chữ số."){if(wide)sync()}
   choice("mode","Kiểu Telex","Đầy đủ","Đơn giản",note="Đầy đủ: phím w đứng riêng ra ư. Đơn giản: ư gõ bằng uw.",needs=telex)
  }
  Card(b,"Dấu và từ").apply{
   toggle("modern","Đặt dấu kiểu mới","hoà, thuý thay cho hòa, thúy")
   toggle("valid","Chỉ thêm dấu cho chữ có thể là tiếng Việt","Chữ không thành tiếng Việt được giữ nguyên phím đã gõ",true)
   toggle("en","Giữ từ tiếng Anh thông dụng","windows, password, facebook",true)
   toggle("aim","Đoán phím khi chạm lệch mép","Chạm giữa phím thì luôn đúng phím đó",true)
  }
  hint(b,"Dấu gõ ở đâu trong từ cũng được: dduowcj, duowcjd và dduocwj đều ra được. Quên dấu mũ ở vần bắt buộc phải có thì máy tự thêm: vietj ra việt.")
  Card(b,"Gõ nhanh (Telex)").apply{
   toggle("enh","Phụ âm đôi","cc ra ch, nn ra ng, uu ra ươ",needs=telex)
   toggle("ini","Phụ âm đầu","f ra ph, j ra gi, w ra qu",needs=telex)
   toggle("fin","Phụ âm cuối","h ra nh, k ra ch, g ra ng",needs=telex)
  }
 }
 private fun fixing(b:LinearLayout){
  val spell=on("spell");val learn=on("personal")
  Card(b,"Gợi ý").apply{
   toggle("spell","Gợi ý từ và tự sửa","Vuốt lên phím có gợi ý để chọn từ",true)
   choice("hintPlace","Từ gợi ý hiện ở","Trên phím","Trên thanh","Cả hai","Ẩn",note="Thanh nằm phía trên bàn phím, cùng chỗ với thanh dán. Chọn Ẩn thì không hiện từ gợi ý nào, chữ gõ sai vẫn được tự sửa.",needs=spell)
   toggle("phrase","Gợi ý cả cụm","Thêm tối đa bốn chữ sau từ gợi ý khi đủ chắc chắn",true,spell)
   toggle("enTips","Gợi ý từ tiếng Anh","Hiện khi nhận ra bạn đang gõ tiếng Anh",true,spell)
  }
  Card(b,"Gợi ý thông minh").apply{
   toggle("faces","Gợi ý emoji khi gõ :))","Gõ :)) hoặc :v, :(, <3 thì hiện vài emoji để chọn, kể cả khi thanh công cụ đang tắt",true)
   toggle("wordIcons","Gợi ý emoji theo từ","Gõ sinh nhật, cà phê, cảm ơn thì hiện emoji hợp nghĩa ngay trên bàn phím. Chạm để chèn, chạm tiếp để thêm",true)
   toggle("calc","Tính nhanh khi gõ phép tính","Gõ 25*4 là hiện 100, gõ 250k x 3 là hiện 750k. Chạm để chèn vào",true)
   toggle("tails","Gợi ý đuôi email và trang web","Gõ tên trong ô email thì hiện @gmail.com, gõ tên trang thì hiện .com, .vn, .com.vn để chạm chèn vào. Địa chỉ bạn hay gõ cũng hiện, giữ vào để quên",true)
   toggle("quick","Gợi ý thông tin hay dùng và chữ tắt","Gõ vài ký tự đầu của số điện thoại, địa chỉ nhà, hoặc gõ đúng chữ tắt thì hiện nội dung để chạm chèn vào. Nhập ở trang Mẫu câu",true)
   toggle("lineTone","Gợi ý thêm dấu cả câu","Gõ không dấu từ ba từ trở lên thì hiện nút Thêm dấu. Chạm mới đổi, bấm xóa ngay sau đó để trả lại",true)
  }
  Card(b,"Tự sửa").choice("level","Mức tự sửa","Khi chắc chắn","Tắt","Mạnh tay",note="Sửa khi bấm dấu cách. Bấm xóa ngay sau đó để lấy lại chữ cũ.",order=listOf(1,0,2),needs=spell)
  Card(b,"Dấu câu và viết hoa").apply{
   toggle("caps","Viết hoa đầu câu",on=true)
   toggle("period","Hai dấu cách thành dấu chấm",on=true)
   toggle("smart","Xóa khoảng trắng thừa trước dấu câu",on=true)
   toggle("space","Tự thêm dấu cách sau dấu câu")
  }
  Card(b,"Học từ bạn").apply{
   toggle("personal","Học theo thói quen của bạn","Kho từ Zenboard được mã hóa trên máy.",true)
   toggle("kinds","Phân biệt ứng dụng khi học","Tắt để dùng chung gợi ý cho tất cả ứng dụng",true,learn)
   toggle("perApp","Gợi ý riêng từng ứng dụng","Chỉ dùng mã ứng dụng rút gọn trên máy. Tắt để dùng chung theo nhóm.",true){learn() && p.getBoolean("kinds",true)}
   toggle("adaptSize","Nới phím thường gõ nhầm","Dựa trên các lần tự sửa một chữ cái rồi gõ tiếp.",false,learn)
   button("Xóa các từ đã học",danger=true){ask("Xóa toàn bộ từ, cặp từ và địa chỉ đã học?","Không lấy lại được, trừ khi bạn có tệp sao lưu."){Personal.reset(this@Settings);getSharedPreferences("adapt",0).edit().clear().apply();say("Đã xóa")}}
  }
 }
 private fun pairs()=p.getString("pairs","ko=không\ndc=được\nđc=được\nntn=như thế nào").orEmpty().lines()
 private fun wordHistory(){
  Personal.vocabulary{words,rules->
   if(isDestroyed || isFinishing || built!="short")return@vocabulary
   val search=android.widget.EditText(this).apply{
    hint="Tìm từ đã học";isSingleLine=true
    imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
   }
   val adapter=android.widget.ArrayAdapter(this,android.R.layout.simple_list_item_1,words)
   val list=android.widget.ListView(this).apply{this.adapter=adapter}
   val body=android.widget.LinearLayout(this).apply{
    orientation=android.widget.LinearLayout.VERTICAL
    addView(search);addView(list,android.widget.LinearLayout.LayoutParams(-1,0,1f))
   }
   val dialog=android.app.AlertDialog.Builder(this).setTitle("${words.size} từ · $rules quy tắc tự sửa")
    .setView(body).setNegativeButton("Đóng",null).create()
   dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
   dialog.show()
   dialog.window?.setLayout(-1,(resources.displayMetrics.heightPixels*.72f).toInt())
   search.addTextChangedListener(object:android.text.TextWatcher{
    override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
    override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){adapter.filter.filter(s)}
    override fun afterTextChanged(s:android.text.Editable?){}
   })
   list.setOnItemClickListener{_,_,i,_->
    val word=adapter.getItem(i)?:return@setOnItemClickListener
    ask("Quên từ đã chọn?","Xóa từ, cụm từ và quy tắc sửa liên quan. Giữ nguyên gõ tắt tự tạo.",yes="Quên"){
     dialog.dismiss()
     Personal.forgetEverywhere(word){if(!isDestroyed && !isFinishing && built=="short"){reload();wordHistory()}}
    }
   }
  }
 }
 private fun shortcuts(b:LinearLayout){
  Card(b).toggle("short","Dùng gõ tắt","Bấm cách để thay chữ tắt. ngdd → ngày, thgdd → giờ, phbanr (Telex) → phiên bản Zenboard.",true)
  if(probe!=null){Card(b,"Danh sách").apply{button("Thêm từ gõ tắt"){};button("Sửa cả danh sách dạng văn bản"){}};Card(b,"Chữ tắt chỉ gợi ý").button("Thêm chữ tắt chỉ gợi ý"){};return}
  val spot=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};b.addView(spot)
  fun store(list:List<String>){p.edit().putString("pairs",list.filter{it.isNotBlank()}.joinToString("\n")).apply()}
  fun draw(){
   spot.removeAllViews()
   Card(spot,"Danh sách").apply{
    button("Thêm từ gõ tắt",more=true){pair(-1,::store){draw()}}
    pairs().forEachIndexed{i,s->if('=' in s)button(s.substringBefore('=').trim(),s.substringAfter('=').trim()){pair(i,::store){draw()}}}
    button("Sửa cả danh sách dạng văn bản","Tiện khi dán nhiều từ một lúc"){
     val f=Field(look,"Mỗi dòng một cặp","ntn=như thế nào",pairs().joinToString("\n"),6,helper="Viết chữ tắt, dấu bằng, rồi chữ đầy đủ.")
     Sheet(look,"Danh sách gõ tắt").add(f).button("Lưu",true){
      val bad=f.text.lines().firstOrNull{it.isNotBlank() && (it.indexOf('=')<1 || it.substringAfter('=').isBlank())}
      if(bad!=null){f.error="Dòng \"${bad.take(30)}\" chưa đủ hai vế. Viết như ntn=như thế nào.";false}else{store(f.text.lines());draw();true}
     }.button("Hủy").show()
    }
   }
  }
  draw()
  // Chữ tắt ở trên tự thay khi bấm cách. Loại này chỉ mời, nội dung được mã hóa cùng Mẫu câu.
  val calls=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};b.addView(calls)
  fun list(){
   calls.removeAllViews()
   Card(calls,"Chữ tắt chỉ gợi ý").apply{
    text("Hợp với số tài khoản hay đoạn dài. Gõ đúng chữ tắt thì nội dung hiện phía trên phím, chạm mới thay.")
    button("Thêm chữ tắt chỉ gợi ý",more=true){edit(-1,must=true){list()}}
    Snips.items.forEachIndexed{i,s->if(s.key.isNotEmpty())button(s.key,Handy.label(s.text)){edit(i,must=true){list()}}}
   }
  }
  list();Snips.load(this){if(!isDestroyed && built=="short")list()}
  Personal.start(applicationContext)
  Card(b,"Tự học").apply{
   button("Từ đã học và thống kê","Tìm và quên từng từ, kể cả trong cụm từ và quy tắc sửa"){wordHistory()}
   val list=Personal.learned()
   val places=Personal.addresses()
   val phones=Personal.phones
   if(list.isEmpty() && places.isEmpty() && phones.isEmpty())text("Chưa có gì. Khi bạn chọn cùng một gợi ý cho một chữ tắt, hoặc sửa cùng một lỗi hai lần, bàn phím sẽ nhớ và tự đổi. Bấm xóa ngay sau khi nó đổi để bỏ.")
   for((from,to) in list.take(60))button("$from ra $to","Chạm để bỏ"){ask("Không tự đổi \"$from\" thành \"$to\" nữa?",yes="Bỏ"){Personal.unfix(from);stage.postDelayed({if(built=="short")reload()},150)}}
   for(a in phones)button(a,"Số điện thoại đã học. Chạm để quên"){ask("Quên $a?",yes="Quên"){Personal.dropPhone(a);stage.postDelayed({if(built=="short")reload()},150)}}
   for(a in places)button(a,"Địa chỉ đã học. Chạm để quên"){ask("Quên $a?",yes="Quên"){Personal.dropAddress(a);stage.postDelayed({if(built=="short")reload()},150)}}
  }
 }
 private fun pair(at:Int,store:(List<String>)->Unit,done:()->Unit){
  val now=pairs().getOrNull(at)
  val short=Field(look,"Chữ tắt","ntn",now?.substringBefore('=')?.trim().orEmpty())
  val full=Field(look,"Thay bằng","như thế nào",now?.substringAfter('=')?.trim().orEmpty())
  Sheet(look,if(now==null)"Thêm từ gõ tắt" else "Sửa từ gõ tắt").add(short).add(full).button("Lưu",true){
   val a=short.text.trim();val b=full.text.trim();val list=pairs()
   val same=list.indexOfFirst{'=' in it && it.substringBefore('=').trim().equals(a,true)}
   when{
    a.isEmpty()->{short.error="Hãy nhập chữ tắt";false}
    '=' in a || a.any{it.isWhitespace()}->{short.error="Chữ tắt không có khoảng trắng và dấu bằng";false}
    same>=0 && same!=at->{short.error="\"$a\" đã có trong danh sách";false}
    b.isEmpty()->{full.error="Hãy nhập chữ đầy đủ";false}
    else->{store(if(now==null)list+"$a=$b" else list.mapIndexed{i,x->if(i==at)"$a=$b" else x});done();true}
   }
  }.apply{if(now!=null)button("Xóa từ này",danger=false){store(pairs().filterIndexed{i,_->i!=at});done();true}}.button("Hủy").show(if(now==null)short.edit else null)
 }
 private fun snippets(b:LinearLayout){
  if(probe!=null){Card(b,"Thông tin hay dùng").apply{button("Thêm số điện thoại"){};button("Thêm địa chỉ"){};button("Thêm dòng khác"){}};Card(b,"Mẫu câu của bạn").button("Thêm mẫu câu","Số tài khoản, địa chỉ, câu trả lời sẵn"){};return}
  val spot=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};b.addView(spot)
  hint(b,"Mở bằng cách giữ dấu phẩy trên bàn phím rồi chạm hình dấu trang. Tất cả được mã hóa trên máy này, chỉ rời máy khi bạn tự tạo tệp sao lưu. Đừng lưu mật khẩu ở đây.")
  fun draw(){
   spot.removeAllViews()
   Card(spot,"Thông tin hay dùng").apply{
    text("Gõ ba ký tự đầu là bàn phím mời nguyên dòng, không cần gõ dấu. Ô điện thoại còn trống thì mời sẵn số.")
    button("Thêm số điện thoại",more=true){edit(-1,Handy.PHONE){draw()}}
    button("Thêm địa chỉ",more=true){edit(-1,Handy.HOME){draw()}}
    button("Thêm dòng khác",more=true){edit(-1,Handy.OTHER){draw()}}
    Snips.items.forEachIndexed{i,s->if(s.kind.isNotEmpty())button(s.text.take(80),short(s)){edit(i){draw()}}}
   }
   if(Snips.items.none{it.kind.isEmpty()})empty(spot,R.drawable.g_snip,"Chưa có mẫu câu nào","Lưu sẵn số tài khoản, địa chỉ hay câu trả lời, rồi dán bằng một chạm.")
   Card(spot,"Mẫu câu").apply{
    button("Thêm mẫu câu",more=true){edit(-1){draw()}}
    Snips.items.forEachIndexed{i,s->if(s.kind.isEmpty())button(s.name.ifBlank{s.text.take(40)},listOf(short(s),if(s.name.isBlank())"" else s.text.take(80)).filter{it.isNotEmpty()}.joinToString(". ")){edit(i){draw()}}}
   }
  }
  Snips.load(this){if(!isDestroyed && built=="snips")draw()}
 }
 private fun short(s:Snip)=if(s.key.isEmpty())"" else "Chữ tắt: ${s.key}"
 /** [kind] là loại của mục mới, xem [Snip.kind]. [must]: bắt buộc có chữ tắt. */
 private fun edit(at:Int,kind:String="",must:Boolean=false,done:()->Unit){
  val now=Snips.items.getOrNull(at)
  val sort=now?.kind?:kind
  val what=when(sort){Handy.PHONE->"số điện thoại";Handy.HOME->"địa chỉ";Handy.OTHER->"dòng hay dùng";else->if(must)"chữ tắt" else "mẫu câu"}
  val key=Field(look,if(must)"Chữ tắt" else "Chữ tắt (không bắt buộc)","stk",now?.key.orEmpty(),helper="Gõ đúng chữ này thì bàn phím mời nội dung, không tự thay.")
  val name=Field(look,"Tên (không bắt buộc)","Số tài khoản",now?.name.orEmpty())
  val text=if(sort.isEmpty())Field(look,"Nội dung sẽ dán","",now?.text.orEmpty(),3) else Field(look,"Nội dung",if(sort==Handy.PHONE)"0912 345 678" else "",now?.text.orEmpty())
  fun store(list:List<Snip>)=Snips.save(this,list){ok->if(!isDestroyed){if(ok)done() else say("Không lưu được")}}
  Sheet(look,(if(now==null)"Thêm " else "Sửa ")+what).apply{if(must)add(key);if(sort.isEmpty())add(name)}.add(text).apply{if(!must)add(key)}.button("Lưu",true){
   val s=Snip(name.text.trim().take(60),if(sort.isEmpty())text.text.take(4000) else text.text.trim(),key.text.trim(),sort)
   val same=Snips.items.withIndex().any{(i,x)->i!=at && s.key.isNotEmpty() && x.key.equals(s.key,true)}
   if(must && s.key.isEmpty()){key.error="Hãy nhập chữ tắt";false}
   else if(s.key.length>20 || s.key.any{!it.isLetterOrDigit()}){key.error="Chữ tắt chỉ gồm chữ và số, liền nhau, tối đa 20 ký tự";false}
   else if(same){key.error="Chữ tắt này đã dùng cho mục khác";false}
   else if(s.text.length>Handy.MOST && (s.key.isNotEmpty() || sort.isNotEmpty())){text.error="Nội dung tối đa ${Handy.MOST} ký tự";false}
   else if(sort==Handy.PHONE && Handy.digits(s.text).length !in 6..15){text.error="Số điện thoại chưa đúng";false}
   else if(s.text.isBlank()){text.error="Hãy nhập nội dung sẽ dán";false}
   else if(now==null && Snips.items.size>=Snips.MAX){text.error="Đã đủ ${Snips.MAX} mẫu câu. Xóa bớt một mẫu rồi thêm lại.";false}
   else{store(if(now==null)Snips.items+s else Snips.items.mapIndexed{i,x->if(i==at)s else x});true}
  }.apply{if(now!=null)button("Xóa $what"){ask("Xóa $what này?"){store(Snips.items.filterIndexed{i,_->i!=at})};true}}.button("Hủy").show(if(now!=null)null else if(must)key.edit else if(sort.isEmpty())name.edit else text.edit)
 }

 // ----- Bàn phím -----
 private var refresh:()->Unit={}
 private var queued=false
 /** Gộp các lần đổi trong cùng một khung hình, để kéo thanh trượt không giật. */
 private fun soon(){if(!queued){queued=true;stage.postOnAnimation{queued=false;if(!isDestroyed)refresh()}}}
 /** Bàn phím mẫu ở đầu trang. Màn đủ cao thì nó đứng yên khi cuộn, để thấy ngay mọi thay đổi. */
 private fun sample(at:Page):MiniBoard?{
  if(probe!=null)return null
  val board=MiniBoard(this,46,haptics=haptics).rounded(dp(22))
  if(resources.configuration.screenHeightDp>=600)at.pin(board) else at.body.addView(board,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
  return board
 }
 /** Hiệu ứng bấm, hình dáng và khoảng cách phím. Chạm một hiệu ứng là bàn phím mẫu diễn ngay. */
 private fun keyPage(at:Page){
  val b=at.body;val board=sample(at)
  hint(b,"Chạm bàn phím mẫu để thử hiệu ứng và độ rung.")
  Card(b,"Hiệu ứng khi bấm").apply{
   toggle("motion","Hiệu ứng mượt","Phím nhún, từ gợi ý bay lên, trang emoji trượt theo tay",true){refresh()}
   picks("press","Kiểu hiệu ứng",PressLayer.names.mapIndexed{i,n->PRESS[i] to n},order=PressLayer.order,needs=on("motion")){refresh();board?.demo()}
  }
  val keys=Card(b,"Hình dáng và khoảng cách")
  rest{keys.tiles("shape","Hình dáng nút",Skin.shapes.toList(),"",3,{Skin(int("skin",2),look.dark,null,.4f,.5f,it)},listOf("a b"),44){refresh()}}
  rest{keys.slider("gapX","Khoảng cách ngang","",50,50){soon()}}
  rest{keys.slider("gapY","Khoảng cách dọc","",50,50){soon()}}
  rest{keys.slider("clear","Độ trong của nút","Càng cao càng thấy rõ nền. Có tác dụng khi dùng ảnh nền hoặc kiểu Kính lỏng.",40,needs={p.getInt("skin",0)==Skin.GLASS || p.getBoolean("photo",false)}){soon()}}
  if(board!=null){refresh={board.show(Skin.of(this));gate();if(wide)sync()};refresh()}
 }
 private inner class PackIcon(val installed:Boolean):View(this@Settings){
  val pen=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
   strokeCap=android.graphics.Paint.Cap.ROUND;strokeWidth=2f
  }
  var loading=false
  override fun onDraw(c:android.graphics.Canvas){
   c.save();c.translate(width/2f,height/2f);c.scale(width/44f,height/44f)
   pen.style=android.graphics.Paint.Style.FILL;pen.color=if(installed)look.goodTint else look.tint
   c.drawCircle(0f,0f,18f,pen)
   pen.style=android.graphics.Paint.Style.STROKE;pen.color=if(installed)look.good else look.accent
   if(installed){
    c.drawLine(-7f,0f,-2f,5f,pen);c.drawLine(-2f,5f,7f,-5f,pen)
   }else{
    c.drawLine(0f,-8f,0f,4f,pen)
    c.drawLine(-5f,-1f,0f,4f,pen);c.drawLine(0f,4f,5f,-1f,pen)
    c.drawLine(-6f,8f,6f,8f,pen)
   }
   if(loading){
    val animate=ValueAnimator.areAnimatorsEnabled()
    val angle=if(animate)(android.os.SystemClock.uptimeMillis()%1100)*360f/1100 else -90f
    c.drawArc(-19f,-19f,19f,19f,angle,235f,false,pen)
    if(animate)postInvalidateOnAnimation()
   }
   c.restore()
  }
 }
 private fun translationPage(b:LinearLayout){
  Card(b).toggle("translate","Dịch ngoại tuyến","Tự tải gói còn thiếu khi chạm Dịch lần đầu.",true){reload()}
  if(!p.getBoolean("translate",true))return
  val from=p.getString("translateFrom","vi")!!
  val to=p.getString("translateTo","en")!!
  val codes=LanguagePacks.codes
  if(probe!=null){Card(b,"Gói ngôn ngữ").text("Chọn ngôn ngữ nhập và dịch sang, tải gói dùng ngoại tuyến");return}
  fun choose(source:Boolean){
   val items=codes.filter{it!=if(source)to else from}
   android.app.AlertDialog.Builder(this).setTitle(if(source)"Ngôn ngữ nhập" else "Dịch sang")
    .setItems(items.map(LanguagePacks::name).toTypedArray()){_,n->
     p.edit().putString(if(source)"translateFrom" else "translateTo",items[n]).apply();reload()
    }.show()
  }
  val pair=LinearLayout(this).apply{gravity=Gravity.CENTER;setPadding(dp(6),dp(8),dp(6),dp(8))}
  fun language(code:String,source:Boolean){
   val label=if(source)"Nhập" else "Dịch sang"
   val col=LinearLayout(this).apply{
    orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;minimumHeight=dp(64)
    background=look.ripple(round(look.card,dp(16)))
    addView(look.label(label,13f,look.soft).apply{gravity=Gravity.CENTER})
    addView(look.label(LanguagePacks.name(code)+" ▾",16f,look.ink,true).apply{gravity=Gravity.CENTER})
    setOnClickListener{choose(source)}
   }
   pair.addView(col,LinearLayout.LayoutParams(0,-2,1f))
  }
  language(from,true)
  pair.addView(look.label("⇄",24f,look.accent,true).apply{
   gravity=Gravity.CENTER;contentDescription="Đảo chiều dịch";background=look.ripple(round(look.tint,dp(24)))
   setOnClickListener{p.edit().putString("translateFrom",to).putString("translateTo",from).apply();reload()}
  },LinearLayout.LayoutParams(dp(46),dp(46)))
  language(to,false)
  Card(b,"Cặp ngôn ngữ").add(pair)
  hint(b,"Chạm mã ngôn ngữ để đảo chiều và dịch lại câu gốc. Giữ để chọn gói đã tải. Bản dịch do Google cung cấp.")
  val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  b.addView(list)
  val manager=com.google.mlkit.common.model.RemoteModelManager.getInstance()
  manager.getDownloadedModels(com.google.mlkit.nl.translate.TranslateRemoteModel::class.java).addOnCompleteListener(this){task->
   if(!list.isAttachedToWindow)return@addOnCompleteListener
   if(!task.isSuccessful){Card(list).button("Không đọc được danh sách. Thử lại"){reload()};return@addOnCompleteListener}
   val local=task.result.map{it.language}.toSet()
   val active=listOf(from,to).filter{it!="en"}
   val all=codes.filter{it!="en"}.sortedBy{when(it){in active->0;in local->1;else->2}}
   val selected=Card(list,"Gói đang dùng")
   hint(list,"Tiếng Anh có sẵn. Mỗi gói khác khoảng 30 MB. Nên tải qua Wi-Fi.")
   val others=Card(list,"Thêm ngôn ngữ")
   for(code in all){
    val card=if(code in active)selected else others
    val name=LanguagePacks.name(code)
    val has=code in local
    val icon=PackIcon(has)
    val row=card.row()
    val info=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    info.addView(look.label(name,16f,look.ink,true))
    val status=look.label(if(has)"Đã tải · Dùng ngoại tuyến" else "Chưa tải",13f,if(has)look.good else look.soft)
    info.addView(status)
    row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
    row.addView(icon,LinearLayout.LayoutParams(dp(44),dp(44)))
    row.contentDescription=if(has)"Xóa gói $name" else "Tải gói $name"
    row.accessibilityDelegate=Look.role("android.widget.Button")
    fun follow(job:com.google.android.gms.tasks.Task<Void>){
     row.isEnabled=false;icon.loading=true;icon.invalidate()
     status.text=if(has)"Đang xóa…" else "Đang tải…"
     job.addOnCompleteListener(this@Settings){result->
      if(row.isAttachedToWindow){
       icon.loading=false;icon.invalidate();row.isEnabled=true
       if(result.isSuccessful)reload() else status.text="Thử lại · Kiểm tra kết nối"
      }
     }
    }
    fun runJob(){follow(LanguagePacks.change(code,has))}
    row.setOnClickListener{
     if(!has)runJob()
     else android.app.AlertDialog.Builder(this).setTitle("Xóa gói $name?").setMessage("Lần dịch sau sẽ cần tải lại.")
      .setNegativeButton("Hủy",null).setPositiveButton("Xóa"){_,_->runJob()}.show()
    }
    card.add(row)
    LanguagePacks.pending[code]?.let(::follow)
   }
  }
 }
 private fun talking(b:LinearLayout){
  demo(b,"Gõ bằng giọng nói")
  Card(b,"Khi nói").choice("voiceStyle","Chữ hiện ra khi nói",*FlowCurve.names,note="Cần bật Hiệu ứng mượt trong mục Phím và hiệu ứng.",needs=on("motion"))
  Card(b,"Cách dùng").apply{
   text("Nhấn giữ phím 1# có hình micro rồi nói. Nói “dấu chấm”, “dấu phẩy”, “xuống dòng” để thêm dấu. Chạm ABC để về bàn phím. Chạm 1# để mở số và ký hiệu.")
   text("Lần đầu máy sẽ hỏi quyền micro. Cho phép rồi nhấn giữ 1# lần nữa.")
  }
 }
 private fun themes(at:Page){
  val b=at.body
  val board=sample(at)
  Card(b,"Bộ giao diện").tiles("skin","Kiểu bàn phím",SKINS,"Chỉ đổi vẻ ngoài, cách gõ và cử chỉ của ba kiểu như nhau.",3,{Skin(it,look.dark,null,.4f,.5f,0)},listOf("z e n","|a b|"),34){refresh()}
  Card(b,"Samsung"){int("skin",2)==Skin.SAMSUNG}.toggle("dynamic","Dynamic","Lấy màu chủ đạo từ biểu tượng ứng dụng. Nếu không có màu phù hợp, dùng màu hệ thống. Tắt ảnh nền để sử dụng.",false,{!p.getBoolean("photo",false)}){refresh()}
  Card(b,"Berry"){int("skin",2)==Skin.BERRY}.toggle("berryDigits","Hiện hàng số trên cùng","Tắt thì giống bàn phím BlackBerry: bốn hàng, số in nhỏ ở góc phím Q đến P, giữ phím để gõ số. VNI luôn có hàng số.",false){refresh()}
  val glass={int("skin",2)==Skin.GLASS}
  Card(b,"Kính lỏng",glass).apply{
   choice("glassStyle","Chất kính","Crystal","Frosted","Obsidian",note="Trong sáng, mờ dịu hoặc đen khói."){refresh()}
   toggle("glassDynamic","Dynamic trên kính","Phối màu theo biểu tượng ứng dụng khi không dùng ảnh nền.",false,{!p.getBoolean("photo",false)}){refresh()}
   slider("frost","Độ mờ","",42,42){soon()}
   slider("bend","Khúc xạ ở mép","",62,62){soon()}
   slider("rim","Ánh viền","",58,58){soon()}
   slider("spring","Đàn hồi","",55,55){soon()}
  }
  rest{Card(b,"Ảnh nền").apply{
   val has=Photo.exists(this@Settings)
   button(if(has && probe==null)"Đổi ảnh nền" else "Chọn ảnh nền","Ảnh được chép vào máy, không gửi đi đâu"){
    runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),PICK)}
     .onFailure{say("Máy không có ứng dụng chọn ảnh")}
   }
   if(has){
    toggle("photo","Dùng ảnh nền"){refresh();gate()}
    slider("photoFocus","Vị trí ảnh","Chọn phần trên hay phần dưới của ảnh",50,needs=on("photo",false)){soon()}
    button("Bỏ ảnh nền",danger=true){ask("Xóa ảnh nền khỏi bàn phím?","Ảnh gốc trong máy vẫn còn."){Photo.remove(this@Settings);p.edit().putBoolean("photo",false).apply();reload()}}
   }
  }}
  if(board!=null){refresh={board.show(Skin.of(this));gate();if(wide)sync()};refresh()}
 }
 private fun layoutPage(b:LinearLayout){
  Fold.migrate(p)
  Card(b,"Kéo để chỉnh cỡ").apply{
   text("Trên thanh công cụ (giữ dấu phẩy để mở), chạm nút Chỉnh cỡ bàn phím. Kéo mép trên để cao hay thấp, kéo giữa phím để nâng hạ. Kéo mép trái hoặc phải để chỉnh chiều rộng trên cả màn gập và màn mở. Mỗi màn nhớ riêng.")
   button("Bỏ cỡ đã kéo tay","Trở về các lựa chọn bên dưới, cho mọi màn"){say(if(Sizes.any(p))"Đã trở về cỡ mặc định" else "Bàn phím đang ở cỡ mặc định");Sizes.forget(p,Sizes.ROW,Sizes.LIFT,Sizes.EDGE)}
  }
  Card(b,"Tùy chỉnh phím").apply{
   toggle("layoutByApp","Bố cục riêng từng ứng dụng","Trong Chỉnh cỡ, chạm Kiểu để đổi bố cục. Lưu chiều cao, độ nâng và vị trí hai nửa riêng theo ứng dụng và màn hình.",false)
   button("Xóa cỡ riêng từng ứng dụng"){ask("Xóa cỡ đã lưu theo ứng dụng?"){
    val e=p.edit();p.all.keys.filter{it.startsWith("app.")}.forEach{e.remove(it)};e.apply()
   }}
   button("Kéo thả phím chữ","Đổi chỗ hai chữ hoặc chạm để nới rộng phím"){KeyEditor.open(this@Settings)}
  }
  Card(b,"Bảng ký hiệu").apply{
   toggle("sideDigits","Cụm số 3 × 4","Chạm 1# để mở bốn hàng. Nút 1234 đổi nhanh sang hàng số ngang.",false){gate()}
   toggle("leftPad","Đặt cụm số bên trái","Tắt để đặt số bên phải.",false,needs=on("sideDigits",false))
  }
  Card(b,"Hàng số"){int("skin",2)!=Skin.BERRY}.toggle("hideDigits","Ẩn hàng số phía trên","Giữ phím q đến p để gõ số, hoặc chạm 1# để mở số và ký hiệu. Khi bật cử chỉ, vuốt trái từ dấu chấm để mở emoji. Khi gõ VNI thì hàng số luôn hiện vì cần để bỏ dấu.",needs={p.getInt("input",0)!=1}){if(wide)sync()}
  Card(b,"Khi mở máy ra").apply{
   val split={p.getInt("layoutOpen",0)==Fold.SPLIT}
   choice("layoutOpen","Bố cục khi mở",*OPEN,note="Chia đôi: mỗi nửa nằm sát một ngón cái."){Sizes.forget(p,Sizes.EDGE)}
   choice("gap","Khoảng giữa khi chia đôi","Vừa","Hẹp","Rộng",order=listOf(1,0,2),needs=split){Sizes.forget(p,Sizes.EDGE)}
   toggle("doubleB","Phím B ở cả hai bên","Khi bàn phím chia đôi",needs=split)
   choice("wide","Chiều cao khi mở","Chuẩn","Thấp","Cao",order=listOf(1,0,2)){Sizes.forget(p,Sizes.ROW,on=listOf("Open","Side"))}
  }
  Card(b,"Khi gập máy lại").apply{
   choice("layoutClosed","Bố cục khi gập",*CLOSED,note="Gọn: hàng phím thấp hơn một chút để chừa chỗ xem nội dung. Máy tự đổi khi gập hoặc mở."){Sizes.forget(p,Sizes.EDGE,on=listOf("Closed"))}
   choice("small","Chiều cao khi gập","Chuẩn","Thấp","Cao",order=listOf(1,0,2)){Sizes.forget(p,Sizes.ROW,on=listOf("Closed","Float"))}
  }
  Card(b,"Vị trí").apply{
   choice("dock","Bàn phím nằm ở","Như bây giờ","Sát đáy",note="Sát đáy: hạ các phím xuống tận mép dưới màn hình, ẩn hàng nút nhỏ bên dưới. Muốn ẩn bàn phím thì vuốt quay lại.")
   choice("bottom","Nâng khỏi mép dưới","Chuẩn","+8","+16","+24"){Sizes.forget(p,Sizes.LIFT)}
   toggle("float","Bàn phím nổi","Thu nhỏ và cho kéo đi. Kéo thanh ngang ở mép trên để dời chỗ, chạm mũi tên xuống để gắn lại.")
  }
  Card(b,"Một tay").choice("oneHand","Dồn bàn phím về một bên","Tắt","Bên trái","Bên phải",note="Chỉ áp dụng khi màn hẹp; màn rộng vẫn dùng bố cục chia đôi hoặc đầy đủ."){Sizes.forget(p,Sizes.EDGE,on=listOf("Closed"))}
 }
 /** Các nút ghim trên thanh công cụ: số thứ tự, mũi tên đổi chỗ, tối đa năm nút. */
 private fun toolbar(b:LinearLayout){
  val able=on("tools")
  demo(b,"Xóa và lấy lại từ")
  Card(b,"Cử chỉ").apply{
   toggle("berrySwipe","Vuốt trên phím chữ","Trái để xóa từ, phải để lấy lại từng từ trong 20 giây, xuống để mở ký hiệu. Khi ẩn hàng số, vuốt trái từ dấu chấm để mở emoji.",true)
   toggle("trackpad","Giữ dấu cách để bật trackpad","Kéo ngang để di chuyển từng ký tự, kéo dọc để đổi dòng. Vuốt ngang nhanh trên dấu cách để đi theo từ. Tắt để giữ dấu cách đổi kiểu gõ.",true)
  }
  Card(b,"Thanh công cụ").apply{
   toggle("tools","Cho phép mở thanh công cụ","Giữ dấu phẩy để mở. Giữ lần nữa hoặc chạm × để ẩn.",true)
   choice("pickerMode","Nút đổi bàn phím","Tự động","Luôn hiện","Ẩn",note="Tự động: ẩn khi phát hiện nút đổi bàn phím của hệ thống.",order=listOf(2,0,1),needs=able)
  }
  if(probe!=null){Card(b,"Nút đang ghim").button("Thứ tự các nút trên thanh","Ghim, bỏ ghim, sắp xếp tối đa năm nút"){};return}
  val spot=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;tag="Thứ tự các nút trên thanh"};b.addView(spot);gates.add(spot to able)
  fun draw(){
   spot.removeAllViews()
   val now=pinned()
   fun keep(list:List<String>){p.edit().putString("pinnedTools",list.joinToString(",")).apply();if(wide)sync();draw();gate()}
   fun line(c:Card,k:String,f:LinearLayout.()->Unit)=c.add(LinearLayout(this).apply{
    gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(60);setPadding(dp(12),dp(4),dp(6),dp(4))
    // Riêng nút đổi bàn phím là ký tự của phông chữ, các nút khác do KeyFace vẽ.
    addView(KeyFace(context,if(k=="⌨")"" else k,look.dark).apply{text=k;textSize=21f;gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(look.ink);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},LinearLayout.LayoutParams(dp(42),dp(42)))
    addView(look.label(InputPolicy.labels[k].orEmpty(),16.5f),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(12)});f()
   },66)
   fun LinearLayout.tool(res:Int,name:String,on:Boolean=true,f:()->Unit)=addView(look.iconButton(res,name,if(on)look.ink else look.soft){f()}.apply{isEnabled=on;if(!on)alpha=.35f},LinearLayout.LayoutParams(dp(48),dp(48)))
   val c=Card(spot,"Nút đang ghim (${now.size} trên ${InputPolicy.PINS})")
   if(now.isEmpty())c.text("Chưa ghim nút nào. Các nút vẫn nằm trong phần ⋯ của thanh công cụ.")
   now.forEachIndexed{i,k->
    val name=InputPolicy.labels[k].orEmpty()
    fun swap(to:Int)=keep(now.toMutableList().apply{add(to,removeAt(i))})
    line(c,k){
     tool(R.drawable.g_up,"$name: lên trước",i>0){swap(i-1)}
     tool(R.drawable.g_down,"$name: xuống sau",i<now.size-1){swap(i+1)}
     tool(R.drawable.g_close,"$name: bỏ ghim"){keep(now-k)}
    }
   }
   val rest=InputPolicy.labels.keys-now.toSet()
   if(rest.isNotEmpty()){
    val more=Card(spot,if(now.size<InputPolicy.PINS)"Thêm nút" else "Bỏ bớt một nút để thêm nút khác")
    for(k in rest)line(more,k){tool(R.drawable.g_plus,"Ghim ${InputPolicy.labels[k]}",now.size<InputPolicy.PINS){keep(now+k)}}
   }
   if(p.contains("pinnedTools"))Card(spot).button("Trở về thứ tự mặc định"){p.edit().remove("pinnedTools").apply();if(wide)sync();draw();gate()}
  }
  draw()
 }
 private fun feeling(b:LinearLayout){
  val feel:(View)->Unit={haptics.play(it,p.getInt("vibeLevel",0),p.getInt("vibeStyle",0),Haptics.Event.KEY)}
  Card(b,"Âm phím").apply{
   toggle("keySounds","Âm thanh khi gõ","Tắt trong ô riêng tư và khi máy ở chế độ im lặng hoặc rung.",false){samples.prepare(it);gate()}
   val heard:()->Unit={if(!p.getBoolean("keySounds",false))say("Đang nghe thử. Bật Âm thanh khi gõ để dùng.");samples.prepare(true)}
   picks("keySound","Chọn âm phím",KeySounds.kits.mapIndexed{i,k->SOUND[i] to k.name},"Chạm để nghe thử. Đàn piano: mỗi phím một nốt, từ Z trầm lên P cao, hàng số là phím đen.",listOf(10,11,12,13)+(0..9),2,changed=heard)
   slider("keyVolume","Âm lượng","",35,35){samples.prepare(true)}
  }
  Card(b,"Rung").apply{
   toggle("vibe","Rung khi bấm phím",on=true)
   choice("vibeLevel","Độ rung","Theo máy","Nhẹ","Vừa","Mạnh",note="Chạm vào từng nút để cảm nhận ngay.",needs=on("vibe"),changed=feel)
   choice("vibeStyle","Kiểu rung","Rõ phím","Gọn","Êm",note="Có tác dụng khi độ rung là Nhẹ, Vừa hoặc Mạnh.",needs={p.getBoolean("vibe",true) && p.getInt("vibeLevel",0)>0},changed=feel)
  }
 }

 // ----- Dữ liệu của bạn -----
 private fun clipboard(b:LinearLayout){
  demo(b,"Bộ nhớ tạm")
  val history=on("history",false)
  Card(b,"Lịch sử sao chép").apply{
   toggle("history","Lưu những gì đã sao chép","Chỉ đọc khi mở bàn phím ở ô nhập thông thường")
   toggle("photos","Lưu cả ảnh",needs=history)
   choice("limit","Số mục gần đây","200","50","100","500",order=listOf(1,2,0,3),needs=history)
   choice("ttl","Tự xóa mục chưa ghim sau","24 giờ","1 giờ","7 ngày","Không xóa",order=listOf(1,0,2,3),needs=history)
   button("Tìm và sửa văn bản đã lưu"){startActivity(Intent(this@Settings,ClipManager::class.java))}
   button("Xóa lịch sử chưa ghim",danger=true){ask("Xóa tất cả mục chưa ghim?","Các mục đã ghim vẫn còn."){ClipStore.get(this@Settings).clearRecent();say("Đã xóa")}}
  }
  hint(b,"Bộ lọc bỏ qua mật khẩu và mã nhưng không nhận ra được mọi bí mật. Mục đã ghim không tự xóa.")
  Card(b,"Gợi ý dán").apply{
   text("Vuốt lên từ hàng phím trên cùng để giữ thanh Dịch và bộ nhớ tạm. Vuốt xuống để ẩn. Thanh ghi nhớ lựa chọn khi đổi ứng dụng.")
   toggle("recent","Văn bản vừa sao chép","Hiện thành từng viên phía trên phím, kéo ngang để xem thêm",true)
   toggle("otp","Mã xác thực vừa sao chép","Hiện trong 60 giây",true)
   toggle("inline","Tự điền của Android","Mật khẩu và địa chỉ đã lưu trong máy",true)
  }
 }
 private fun backup(b:LinearLayout){
  Card(b,"Tệp sao lưu").apply{
   button("Sao lưu những gì đã học","Gồm từ đã học, gõ tắt, mẫu câu và cài đặt, khóa bằng mật khẩu bạn đặt"){
    password("Đặt mật khẩu cho tệp sao lưu","Quên mật khẩu thì không mở lại được tệp này.",true){secret=it
     runCatching{startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"Zenboard-sao-luu.zen"),SAVE)}
      .onFailure{say("Máy không có ứng dụng chọn tệp")}}
   }
   button("Khôi phục từ tệp sao lưu","Gộp thêm vào những gì đang có, cài đặt lấy theo tệp"){
    runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),LOAD)}
     .onFailure{say("Máy không có ứng dụng chọn tệp")}
   }
  }
  hint(b,"Lịch sử sao chép và ảnh nền không nằm trong tệp sao lưu.")
 }
 /** Dựng lại trang đang mở tại đúng chỗ đang cuộn. */
 private fun reload(){
  if(isDestroyed || built.isEmpty())return
  val y=(pane.getChildAt(0) as? Page)?.scroll?.scrollY?:0
  fill(built);flush();fit();sync()
  (pane.getChildAt(0) as Page).scroll.let{v->v.post{v.scrollTo(0,y)}}
 }
 @Deprecated("Deprecated in Java") override fun onActivityResult(code:Int,result:Int,data:Intent?){
  @Suppress("DEPRECATION") super.onActivityResult(code,result,data)
  val uri=data?.data
  if(code==SAVE){val word=secret;secret="";if(result==RESULT_OK && uri!=null && word.isNotEmpty())save(uri,word);return}
  if(code==LOAD){if(result==RESULT_OK && uri!=null)password("Mật khẩu của tệp sao lưu","",false){load(uri,it)};return}
  if(code!=PICK || result!=RESULT_OK || uri==null)return
  kotlin.concurrent.thread{
   val ok=Photo.save(applicationContext,uri)
   if(ok){p.edit().putBoolean("photo",true).apply();Photo.get(applicationContext)}
   runOnUiThread{if(ok)reload() else say("Không đọc được ảnh này. Hãy thử ảnh khác.")}
  }
 }
 private var secret=""
 private fun say(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
 private fun password(title:String,note:String,fresh:Boolean,f:(String)->Unit){
  val field=Field(look,"Mật khẩu",secret=true,helper=if(fresh)"Ít nhất 6 ký tự" else "")
  Sheet(look,title,note).add(field).button("Tiếp tục",true){
   val s=field.text
   if(fresh && s.length<6){field.error="Mật khẩu cần ít nhất 6 ký tự";false}
   else if(s.isEmpty()){field.error="Hãy nhập mật khẩu";false}
   else{f(s);true}
  }.button("Hủy").show(field.edit)
 }
 private fun save(uri:android.net.Uri,word:String){
  Personal.start(applicationContext)
  kotlin.concurrent.thread{
   val ok=runCatching{
    val data=Backup.seal(Backup.pack(p.all,checkNotNull(Personal.export()),Snips.all(applicationContext)),word)
    checkNotNull(contentResolver.openOutputStream(uri,"wt")).use{it.write(data)}
   }.isSuccess
   runOnUiThread{say(if(ok)"Đã sao lưu" else "Chưa sao lưu được. Hãy thử lại")}
  }
 }
 private fun load(uri:android.net.Uri,word:String){
  Personal.start(applicationContext)
  kotlin.concurrent.thread{
   val note=runCatching{
    val data=checkNotNull(contentResolver.openInputStream(uri)).use{input->
     val out=java.io.ByteArrayOutputStream();val part=ByteArray(16384)
     while(true){val n=input.read(part);if(n<0)break;check(out.size()+n<=8_000_000);out.write(part,0,n)}
     out.toByteArray()}
    val text=Backup.open(data,word)?:return@runCatching "Đây không phải tệp sao lưu của Zenboard"
    val content=Backup.unpack(text)
    p.edit().apply{for((k,v) in content.prefs)when(v){is Boolean->putBoolean(k,v);is Int->putInt(k,v);is String->putString(k,v)}}.apply()
    if(!Personal.absorb(content.habits))return@runCatching "Chưa lưu được từ đã học. Hãy thử lại"
    if(!Snips.merge(applicationContext,content.snips))return@runCatching "Đã khôi phục, nhưng chưa lưu được mẫu câu"
    "Đã khôi phục"
   }.getOrElse{if(it is javax.crypto.AEADBadTagException)"Sai mật khẩu" else "Không đọc được tệp này"}
   runOnUiThread{if(!isDestroyed){say(note);reload()}}
  }
 }

 // ----- Trợ giúp -----
 private fun reporting(b:LinearLayout){
  Card(b,"Chẩn đoán").apply{
   toggle("traceOptIn","Ghi phím để tìm lỗi","Tối đa 90 phím trong RAM. Tắt để xóa và ngừng ghi.",changed={if(!it){Trace.clear();fill("report")}})
  }
  if(probe!=null){Card(b,"Gửi báo cáo").apply{button("Chép báo cáo"){};button("Gửi qua ứng dụng khác"){};button("Xóa các phím đã nhớ"){}};return}
  // Chụp lại trước khi gõ vào các ô bên dưới làm trôi mất.
  val want=Field(look,"Bạn muốn ra chữ gì?")
  val list=Field(look,"Các phím vừa gõ","Chưa có phím nào. Gõ lại chỗ bị sai rồi quay lại trang này.",Trace.text(),5,
   helper="Đọc lại và xóa phần riêng tư trước khi gửi. Các phím chỉ nằm trong bộ nhớ, không tự gửi đi đâu, và không ghi ở ô mật khẩu.")
  for(f in listOf(want,list))b.addView(f,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8);bottomMargin=dp(8)})
  fun made()=Trace.report(version(),"${Build.MODEL}, Android ${Build.VERSION.RELEASE}","Kiểu gõ: ${if(p.getInt("input",0)==1)"VNI" else "Telex"}, mức tự sửa ${p.getInt("level",0)}",want.text,list.text)
  Card(b,"Gửi báo cáo").apply{
   button("Chép báo cáo","Kiểm tra nội dung riêng tư trước khi chia sẻ"){getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Zenboard",made()));say("Đã chép")}
   button("Gửi qua ứng dụng khác"){startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,made()),"Gửi báo cáo"))}
   button("Xóa các phím đã nhớ",danger=true){Trace.clear();list.edit.setText("")}
  }
 }
 private val updates by lazy{UpdateCheck(this)}
 private fun about(b:LinearLayout){
  if(probe==null)b.addView(LinearLayout(this).apply{
   gravity=Gravity.CENTER_VERTICAL;setPadding(dp(4),dp(8),0,dp(8))
   addView(ImageView(context).apply{setImageResource(R.mipmap.ic_app);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},LinearLayout.LayoutParams(dp(60),dp(60)))
   addView(LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;addView(look.label("Zenboard ${version()}",19f,look.ink,true));addView(look.note("Tiếng Việt theo cách bạn gõ"))},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(16)})
  })
  Card(b,"Cập nhật").button("Kiểm tra cập nhật","Chỉ kết nối GitHub khi bạn bấm. Không gửi nội dung đã gõ."){
   updates.check(version())
  }
  if(probe==null)b.addView(Coffee.row(CoffeeHost(this)),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
  Card(b,"Mẹo dùng").apply{
   button(GUIDE,"Xem lại từng thao tác bằng hình động"){guide(0)}
   text("Vuốt lên một phím đang có gợi ý để chọn cả từ. Vuốt lên phím cách để nhận chữ sửa.")
   text("Vuốt hàng phím trên cùng sang trái để mở emoji, vuốt sang phải ở bất kỳ đâu để quay lại.")
   text("Thanh dán: chạm một viên để dán, giữ để xem nhiều chữ hơn, vuốt lên để bỏ viên đó, vuốt xuống để ẩn thanh.")
   text("Giữ dấu phẩy để mở thanh công cụ. Vuốt ngang trên dấu cách để chuyển từng từ. Giữ rồi kéo để di chuyển con trỏ giữa các dòng. Vuốt phím xóa sang trái để xóa cả từ.")
   text("Giữ 1# để nói, chạm 1# để mở số và ký hiệu. Đang ở ký hiệu thì chạm ABC để về chữ, giữ ABC để nói. Thanh công cụ có chỉnh văn bản, chỉnh cỡ bàn phím, bộ nhớ tạm, mẫu câu và bàn phím nổi.")
   text("Muốn sửa dấu chữ đã viết thì đặt con trỏ ngay sau chữ đó rồi gõ thêm dấu.")
  }
  Card(b,"Quyền riêng tư và giấy phép").apply{
   text("Zenboard xử lý chữ trên máy. Khi bạn bấm Kiểm tra cập nhật, ứng dụng hỏi GitHub về bản phát hành mới nhất. Không gửi chữ đã gõ hay dữ liệu học. Khi nói để gõ, Zenboard nghe ngay trên máy và không lưu âm thanh. Nếu bạn đổi sang bộ nghe của điện thoại, bộ đó có thể gửi âm thanh lên máy chủ của hãng.")
   button("Mã nguồn mở đã dùng"){
    val s="VietTelex, MIT © 2026 Phil Trinh: bộ xử lý Telex, chọn phím khi chạm lệch, dữ liệu emoji.\n\nEmoji: Unicode CLDR, Unicode License v3.\n\n"+runCatching{assets.open("LICENSES-data.txt").bufferedReader().use{it.readText()}}.getOrDefault("")
    Sheet(look,"Mã nguồn mở đã dùng").add(look.label(s,14.5f,look.soft).apply{setLineSpacing(0f,1.14f)}).button("Đóng").show()
   }
  }
 }
 private companion object{
  const val PICK=7;const val SAVE=8;const val LOAD=9

  const val FIND="find"
  /** Hình nhỏ của từng hiệu ứng bấm và từng âm phím, theo số đã lưu. */
  private val PRESS=listOf(R.drawable.p_nhun,R.drawable.p_nay,R.drawable.p_chim,R.drawable.p_sang,R.drawable.p_gon,R.drawable.p_hat,R.drawable.p_vien,R.drawable.p_bong,R.drawable.p_tat,R.drawable.p_phao,R.drawable.p_tim,R.drawable.p_bot,R.drawable.p_hoa,R.drawable.p_set,R.drawable.p_muc,R.drawable.p_vet,R.drawable.p_lan,R.drawable.p_tuyet,R.drawable.p_lua)
  private val SOUND=listOf(R.drawable.p_go,R.drawable.p_co,R.drawable.p_trong,R.drawable.p_ly,R.drawable.p_lach,R.drawable.p_but,R.drawable.p_giot,R.drawable.p_may,R.drawable.p_tay,R.drawable.p_ngoc,R.drawable.p_dt,R.drawable.p_dan,R.drawable.p_vit,R.drawable.p_gio)
  const val GUIDE="Hướng dẫn sử dụng"
  val SKINS=listOf("Samsung","Berry","Kính lỏng")
  val OPEN=Fold.OPEN
  val CLOSED=Fold.CLOSED
  val COMMON=listOf("Độ rung","Mức tự sửa","Chọn ảnh nền","Kiểu hiệu ứng","Bố cục khi mở","Đặt dấu kiểu mới","Sao lưu những gì đã học")
 }
}
