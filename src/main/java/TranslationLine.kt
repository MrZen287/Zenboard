package vn.labansung

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.*
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.*
import android.widget.*

/** Draw a local caret without transferring Android input focus away from the client app. */
internal class TranslationLine(ctx:Context,private val job:OfflineTranslation,private val dark:Boolean,private val animateChanges:Boolean):TextView(ctx){
 val owner get()=job
 private val u=resources.displayMetrics.density
 private val blue=if(dark)0xff96caff.toInt() else 0xff2462a9.toInt()
 private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
 private val blink=object:Runnable{override fun run(){
  if(!isAttachedToWindow || job.upper)return
  lit=!lit;invalidate();postDelayed(this,510)
 }}
 private var lit=true
 private var pressAt=0
 private var dragging=false
 private var popup:PopupMenu?=null
 private var melt:Melt?=null
 private var slide=0f
 private var seam=0f
 private var start=0L
 init{
  gravity=Gravity.CENTER_VERTICAL or Gravity.START
  setSingleLine();setHorizontallyScrolling(true);ellipsize=null
  setPadding((6*u).toInt(),0,(6*u).toInt(),0)
  textSize=16f
  setHintTextColor(if(dark)0xffb2bac6.toInt() else 0xff646a74.toInt())
  setOnLongClickListener{menu();true}
  setOnClickListener{if(job.failed)job.start() else job.cursor(pressAt)}
 }
 override fun onAttachedToWindow(){super.onAttachedToWindow();blinkAgain()}
 override fun onDetachedFromWindow(){removeCallbacks(blink);popup?.dismiss();super.onDetachedFromWindow()}
 private fun blinkAgain(){
  removeCallbacks(blink);lit=true
  if(!job.upper && isAttachedToWindow)postDelayed(blink,510)
  invalidate()
 }
 private fun x(pos:Int)=paddingLeft+(layout?.getPrimaryHorizontal(pos.coerceIn(0,layout?.text?.length?:0))?:0f)
 private fun top()=(height-(layout?.height?:0))/2f
 fun update(){
  val old=text.toString()
  val draft=job.draft
  val next=draft.text
  if(old!=next && animateChanges && old.length>next.length && layout!=null){
   val a=old.commonPrefixWith(next).length
   val b=old.length-old.drop(a).commonSuffixWith(next.drop(a)).length
   val w=(x(b)-x(a)).toInt().coerceAtMost(width)
   val h=layout.height
   if(w>1 && h>0 && old.substring(a,b).isNotBlank()){
    val image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    val c=Canvas(image);c.translate(paddingLeft-x(a),0f);layout.draw(c)
    seam=x(a);slide=w.toFloat();start=android.os.SystemClock.uptimeMillis()
    melt=Melt(image,top(),u,seam,duration=.55f,lift=.22f)
   }
  }
  val span=SpannableString(next)
  var at=0
  for(p in draft.pieces){
   val end=at+p.source.length
   if(p.direct)span.setSpan(ForegroundColorSpan(blue),at,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
   at=end
  }
  if(!job.upper && draft.left!=draft.right)span.setSpan(android.text.style.BackgroundColorSpan(0x554a99ff),draft.left,draft.right,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
  job.erase.preview?.takeIf{it.last<span.length}?.let{span.setSpan(android.text.style.BackgroundColorSpan(0x66ef635f),it.first,it.last+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)}
  text=span
  hint=job.status.ifEmpty{"Gõ để dịch…"}
  contentDescription="Google Dịch. "+job.status+" "+next
  blinkAgain()
  post{
   if(!isAttachedToWindow || layout==null)return@post
   val pos=x(job.erase.preview?.first?:draft.caret)
   val room=width-paddingRight-4*u
   val limit=(layout.getLineWidth(0)+paddingLeft-room).toInt().coerceAtLeast(0)
   val left=when{pos-scrollX>room->pos-room;pos-scrollX<paddingLeft->pos-paddingLeft;else->scrollX.toFloat()}
   scrollTo(left.toInt().coerceIn(0,limit),0)
  }
 }
 override fun onDraw(c:Canvas){
  val t=((android.os.SystemClock.uptimeMillis()-start)/190f).coerceIn(0f,1f)
  if(slide>0 && t<1){
   c.save();c.clipRect(0f,0f,seam,height.toFloat());super.onDraw(c);c.restore()
   c.save();c.translate(slide*(1-t)*(1-t),0f);c.clipRect(seam,0f,(width+scrollX).toFloat(),height.toFloat());super.onDraw(c);c.restore()
   postInvalidateOnAnimation()
  }else super.onDraw(c)
  melt?.let{if(it.draw(c,it.elapsed(frameTime())))postInvalidateOnAnimation() else melt=null}
  if(!job.upper && lit && job.draft.left==job.draft.right){
   val at=x(job.draft.caret)
   pen.color=blue;pen.strokeWidth=1.6f*u
   c.drawLine(at,height/2-10*u,at,height/2+10*u,pen)
  }
 }
 private fun menu(){
  val d=job.draft
  val ctx=context
  val manager=ctx.getSystemService(ClipboardManager::class.java)
  val copy=manager.primaryClip?.takeIf{it.itemCount>0}?.getItemAt(0)?.text?.toString()
  val s=d.text
  var a=pressAt.coerceIn(0,s.length);var b=a
  if(d.left<d.right && a in d.left..d.right){a=d.left;b=d.right}
  else if(s.isNotEmpty()){
   while(a>0 && !s[a-1].isWhitespace())a--
   while(b<s.length && !s[b].isWhitespace())b++
  }
  job.cursor(a,b)
  popup=PopupMenu(ctx,this).apply{
   if(a<b)menu.add("Sao chép")
   if(s.isNotEmpty())menu.add("Chọn tất cả")
   menu.add("Dán và dịch").isEnabled=!copy.isNullOrBlank()
   setOnMenuItemClickListener{
    when(it.title.toString()){
     "Chọn tất cả"->{job.cursor(0,s.length);pressAt=0;showSelectionMenu()}
     "Sao chép"->manager.setPrimaryClip(ClipData.newPlainText("Zenboard",s.substring(a,b)))
     "Dán và dịch"->copy?.let{value->job.paste(value)}
    }
    true
   }
   show()
  }
 }
 private fun showSelectionMenu(){
  post{
   if(!isAttachedToWindow || layout==null)return@post
   popup=PopupMenu(context,this).apply{
    menu.add("Sao chép")
    setOnMenuItemClickListener{
     context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Zenboard",job.source))
     true
    };show()
   }
  }
 }
 override fun onTouchEvent(e:MotionEvent):Boolean{
  val offset=getOffsetForPosition(e.x,e.y).coerceIn(0,job.source.length)
  when(e.actionMasked){
   MotionEvent.ACTION_DOWN->{pressAt=offset;dragging=false}
   MotionEvent.ACTION_MOVE->if(offset!=pressAt || dragging){
    dragging=true;cancelLongPress();job.cursor(pressAt,offset)
   }
   MotionEvent.ACTION_UP->if(dragging){isPressed=false;cancelLongPress();return true}
  }
  return super.onTouchEvent(e)
 }
}