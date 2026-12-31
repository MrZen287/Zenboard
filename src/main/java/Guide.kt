package vn.labansung

import android.animation.ValueAnimator
import android.content.SharedPreferences
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Một bước hướng dẫn. Mỗi dòng trong [lines] được diễn từ mốc [starts] cùng vị trí, [stills] là khung đại diện khi máy tắt hiệu ứng. */
class Lesson(val title:String,val lines:List<String>,val starts:List<Int>,val stills:List<Int>,val length:Int,val note:String="",val play:GuideStage.(Int)->Unit)

/**
 * Hướng dẫn hiện một lần sau khi cài đặt mới và chọn Zenboard làm bàn phím, mở lại được từ trang cài đặt.
 * [closed] nhận true khi người dùng muốn gõ thử ngay.
 */
class Guide(private val look:Look,start:Int,private val closed:(Boolean)->Unit){
 private val p=look.ctx.prefs()
 private val sheet=Sheet(look,"Cách dùng Zenboard")
 private val stage=GuideStage(look){line->mark(line)}
 private val dots=LinearLayout(look.ctx).apply{gravity=Gravity.CENTER_VERTICAL}
 private val texts=FrameLayout(look.ctx)
 private val rows=ArrayList<List<TextView>>()
 private var tried=false
 private val back:TextView=look.button("Bỏ qua",false){if(step==0)sheet.close() else open(step-1)}
 private val next:TextView=look.button("Tiếp",true){if(step<LESSONS.lastIndex)open(step+1) else{tried=true;sheet.close()}}
 var step=start.coerceIn(0,LESSONS.lastIndex)
  private set
 init{
  for(l in LESSONS){
   dots.addView(View(look.ctx))
   val col=LinearLayout(look.ctx).apply{orientation=LinearLayout.VERTICAL}
   col.addView(look.label(l.title,18f,look.ink,true).apply{isAccessibilityHeading=true;setPadding(look.dp(4),0,0,look.dp(6))})
   rows.add(l.lines.mapIndexed{i,s->look.label(if(s==SWIPE && stage.bare && stage.edge==".")"Vuốt trái từ dấu chấm để mở bảng emoji" else if(s==SWIPE && stage.bare)"Vuốt hàng phím trên cùng sang trái để mở bảng emoji" else s,15.5f).apply{
    gravity=Gravity.CENTER_VERTICAL;minHeight=look.dp(48);setLineSpacing(0f,1.08f);setPadding(look.dp(14),look.dp(7),look.dp(12),look.dp(7))
    accessibilityDelegate=Look.role("android.widget.Button");setOnClickListener{stage.jump(i)}
    col.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=look.dp(4)})
   }})
   if(l.title==CLIP)col.addView(history())
   val off=l.title in listOf(CLIP,TOOLS) && !p.getBoolean("tools",true)
   val note=if(off)"Thanh công cụ đang tắt. Bật lại trong mục Cử chỉ và thanh công cụ của trang cài đặt." else l.note
   if(note.isNotEmpty())col.addView(look.note(note).apply{setPadding(look.dp(4),look.dp(6),look.dp(4),0)})
   texts.addView(col)
  }
  sheet.add(dots,12).add(stage,14).add(texts,4)
  sheet.foot(LinearLayout(look.ctx).apply{
   addView(back,LinearLayout.LayoutParams(0,-1,1f).apply{marginEnd=look.dp(10)});addView(next,LinearLayout.LayoutParams(0,-1,1.6f))
  })
  sheet.closed={p.edit().putInt(KEY,SEEN).apply();stage.stop();closed(tried)}
  open(step);sheet.show()
 }
 /** Lịch sử sao chép mặc định tắt, nên cho bật ngay tại bước nói về nó. */
 private fun history()=LinearLayout(look.ctx).apply{
  gravity=Gravity.CENTER_VERTICAL;minimumHeight=look.dp(56);setPadding(look.dp(14),look.dp(8),look.dp(12),look.dp(8));background=look.ripple(round(look.well,look.dp(14)))
  val knob=Knob(look,p.getBoolean("history",false))
  addView(LinearLayout(context).apply{
   orientation=LinearLayout.VERTICAL;addView(look.label("Lưu lịch sử sao chép",15.5f,look.ink,true));addView(look.note("Cần bật để xem lại các lần sao chép trước"))
  },LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=look.dp(12)})
  addView(knob,LinearLayout.LayoutParams(look.dp(50),look.dp(30)))
  accessibilityDelegate=Look.role("android.widget.Switch"){knob.on}
  setOnClickListener{
   knob.set(!knob.on)
   p.edit().putBoolean("history",knob.on).putLong("historySince",System.currentTimeMillis()).apply()
  }
 }
 private fun open(i:Int){
  val forward=i>=step
  step=i
  for(n in 0 until dots.childCount)dots.getChildAt(n).apply{
   background=round(if(n==i)look.accent else look.off,look.dp(3));alpha=if(n==i)1f else .45f
   layoutParams=LinearLayout.LayoutParams(look.dp(if(n==i)22 else 6),look.dp(6)).apply{marginEnd=look.dp(6);marginStart=if(n==0)look.dp(4) else 0}
  }
  dots.contentDescription="Bước ${i+1} trên ${LESSONS.size}"
  // Các bước chồng lên nhau, bước cao nhất giữ chỗ nên tấm không đổi chiều cao khi sang bước.
  for(n in 0 until texts.childCount)texts.getChildAt(n).apply{
   animate().cancel();visibility=if(n==i)View.VISIBLE else View.INVISIBLE;alpha=1f;translationX=0f
   if(n==i && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()){
    alpha=0f;translationX=look.dp(if(forward)24 else -24).toFloat()
    animate().alpha(1f).translationX(0f).setDuration(Look.STATE+40).setInterpolator(Look.EASE).start()
   }
  }
  back.text=if(i==0)"Bỏ qua" else "Trước"
  next.text=if(i==LESSONS.lastIndex)"Gõ thử ngay" else "Tiếp"
  (sheet.body.parent as ScrollView).scrollTo(0,0)
  stage.play(LESSONS[i])
 }
 private fun mark(line:Int){
  rows[step].forEachIndexed{i,v->
   v.setTextColor(if(i==line)look.ink else look.soft)
   v.background=look.ripple(round(if(i==line)look.tint else 0,look.dp(14)))
  }
 }
 /** Trang cài đặt sắp bị hủy: bỏ cửa sổ, chưa coi là đã xem. */
 fun drop(){stage.stop();sheet.drop()}

 companion object{
  /** 0: máy mới cài, chưa xem. 1: đã xem, hoặc đã dùng từ bản trước. */
  const val KEY="guide"
  const val SEEN=1
  private const val SWIPE="Vuốt hàng số sang trái để mở bảng emoji"
  private const val CLIP="Bộ nhớ tạm"
  private const val TOOLS="Ẩn, hiện thanh công cụ"
  /** Gọi trước mọi lần ghi tùy chọn: chưa có tùy chọn nào nghĩa là mới cài. */
  fun prime(p:SharedPreferences){if(!p.contains(KEY))p.edit().putInt(KEY,if(p.all.isEmpty())0 else SEEN).apply()}
  fun due(p:SharedPreferences)=p.getInt(KEY,SEEN)==0

  val LESSONS=listOf(
   Lesson("Vuốt phím",listOf("Vuốt lên phím có từ gợi ý để lấy cả từ","Vuốt phím xóa sang trái để xóa theo từng từ","Trượt trên phím cách để dời con trỏ"),
    listOf(0,4000,7200),listOf(2250,5650,8600),10200){t->
    when{
     t<4000->{
      text=when{t<350->"Mình ";t<700->"Mình k";t<2700->"Mình kh";else->"Mình không "}
      tap("k",350,t);tap("h",700,t)
      val seen=ramp(t,800,1000)*(1-ramp(t,2450,2600))
      hint("i","khi",seen);hint("a","khá",seen)
      val rise=44*ramp(t,1600,2100)
      if(t<2450)hint("o","không",ramp(t,800,1000),rise) else fly("không",(t-2450).toFloat()/BerryRules.DURATION_MS,"o",44f)
      touch("o",t,1350,2450,0f,-rise)
     }
     t<7200->{
      val way=78*ramp(t,4900,5600)
      val count=(way/36).toInt()
      text=if(t<6000)"Hẹn gặp bạn ngày mai" else "Hẹn gặp bạn "
      touch("⌫",t,4600,6000,-way,0f)
      if(t in 4900..6000 && count>0)pill("⌫","Xóa $count từ")
     }
     else->{
      val way=if(t<8700)-92*ramp(t,7900,8600) else -92+62*ramp(t,8700,9200)
      text="Hẹn gặp bạn";caret=text.length-(-way/15).toInt()
      touch("_",t,7600,9400,way+30,0f)
     }
    }
   },
   Lesson("Xóa và lấy lại từ",listOf("Vuốt trái trên phím chữ, từ cuối tan dần theo ngón tay","Vuốt phải để lấy lại đúng từ vừa xóa","Kéo một phím chữ xuống để mở bảng ký hiệu"),
    listOf(0,2700,5300),listOf(1500,4300,6500),7700,"Bật tắt trong mục Cử chỉ và thanh công cụ."){t->
    val whole="Hẹn gặp bạn ngày mai";val kept="Hẹn gặp bạn ngày ".length
    if(t<5300){
     val gone=ramp(t,900,1900)*(1-ramp(t,3500,4500))
     text=whole.take(whole.length-((whole.length-kept)*gone+.5f).toInt())
     touch("j",t,600,2150,-118*ramp(t,850,1900),0f);touch("d",t,3200,4750,118*ramp(t,3450,4500),0f)
    }else{
     text=whole;page=GuideStage.SIGNS;open=ramp(t,6000,6300)*(1-ramp(t,7250,7500))
     touch("t",t,5600,6250,0f,58*ramp(t,5750,6150))
    }
   },
   Lesson("Gọi điện và làm toán",listOf("Vừa chép số điện thoại thì có nút gọi, email thì có nút soạn thư","Gõ phép tính là hiện kết quả, chạm để chèn"),
    listOf(0,3300),listOf(1900,5700),7600,"Chạm nút tròn là gọi luôn."){t->
    if(t<3300){
     chip="0912 345 678";phone=true;shelf=ramp(t,500,800)*(1-ramp(t,2850,3100));poke(68*u,shelfY,1900,t)
     if(t in 2050..2950)heard="Đang gọi…"
    }else{
     text="25*4".take(((t-3500)/320).coerceIn(0,4))+(if(t>6000)"=100" else "")
     tap("2",3820,t);tap("5",4140,t);tap("4",4780,t)
     chip="=100";shelf=ramp(t,4950,5200)*(1-ramp(t,6100,6350));poke(36*u,shelfY,5900,t)
    }
   },
   Lesson("Emoji",listOf(SWIPE,"Chạm để chèn, giữ một emoji để chọn màu da","Vuốt sang phải ở bất kỳ đâu để về bàn phím"),
    listOf(0,2000,4000),listOf(950,2650,4650),6000){t->
    text="Vui quá "+(if(t>2600)"😄" else "")+(if(t>3300)"🎉" else "")
    if(t<4300){
     val way=.62f*ramp(t,650,1150)
     page=GuideStage.EMOJI;open=if(t<1250)way else way+(1-way)*ramp(t,1250,1550)
     touchAt(keyX(edge),keyY(edge),t,450,1250,-way*wide,0f)
     poke(cellX(2),cellY(0),2600,t);poke(cellX(3),cellY(1),3300,t)
    }else{
     val way=.62f*ramp(t,4450,4950)
     page=GuideStage.EMOJI;open=if(t<5050)1-way else (1-way)*(1-ramp(t,5050,5350))
     touchAt(cellX(1),cellY(1),t,4250,5050,way*wide,0f)
    }
   },
   Lesson("Gõ bằng giọng nói",listOf("Nhấn giữ phím 1# có hình micro rồi nói, chữ tự hiện ra","Nói “dấu chấm”, “dấu phẩy”, “xuống dòng” để thêm dấu","Chạm ABC để về bàn phím"),
    listOf(0,4200,5900),listOf(3000,5400,6300),7600,"Lần đầu máy sẽ hỏi quyền micro. Cho phép rồi nhấn giữ 1# lần nữa để nói. Chạm 1# để mở số và ký hiệu."){t->
    val said="Chiều nay họp lúc ba giờ".split(' ')
    text=said.take(((t-2100)/300).coerceIn(0,said.size)).joinToString(" ")+(if(t>5000)"." else "")
    page=GuideStage.VOICE;open=ramp(t,1300,1550)*(1-ramp(t,6500,6750))
    voice=if(t in 2000..3900 || t in 4500..5000).5f+.5f*sin(t/90f) else 0f
    heard=if(t in 4500..5600)"“dấu chấm”" else ""
    hold("!#1",t,650,1100)
    poke(abcX,abcY,6350,t)
   },
   Lesson(CLIP,listOf("Vừa sao chép xong, nội dung hiện ngay trên bàn phím. Chạm để dán","Giữ dấu phẩy rồi chạm nút Bộ nhớ tạm để dán lại những lần sao chép trước"),
    listOf(0,3800),listOf(1500,6900),9000){t->
    if(t<3800){
     text=if(t<2100)"Gửi tới " else "Gửi tới 12 Lê Lợi, Huế"
     chip="12 Lê Lợi, Huế";shelf=ramp(t,500,800)*(1-ramp(t,3200,3450))
     poke(chipX,shelfY,2050,t)
    }else{
     text=if(t<7500)"" else "Hẹn 9 giờ sáng thứ Bảy"
     tools=ramp(t,4900,5150)*(1-ramp(t,6150,6350))
     hold(",",t,4100,4900)
     page=GuideStage.CLIPS;open=ramp(t,6150,6400)*(1-ramp(t,7550,7800))
     poke(toolX(0),shelfY,6050,t);poke(cardX(1),cardY(0),7450,t)
    }
   },
   Lesson(TOOLS,listOf("Giữ dấu phẩy để hiện thanh công cụ","Giữ dấu phẩy lần nữa, hoặc chạm ×, để ẩn"),
    listOf(0,2800),listOf(1800,3700),7600,"Chọn các nút nằm trên thanh trong mục Cử chỉ và thanh công cụ của trang cài đặt."){t->
    text=""
    // Ẩn bằng cách giữ lần nữa, rồi mở lại để diễn cách chạm ×.
    tools=when{t<4300->ramp(t,1300,1550)*(1-ramp(t,3800,4000));t<5700->ramp(t,5200,5450);else->1-ramp(t,6400,6650)}
    hold(",",t,500,1300);hold(",",t,3000,3800);hold(",",t,4500,5200)
    poke(toolX(5),shelfY,6250,t)
   }
  )
 }
}

/** Sân diễn của hướng dẫn: ô nhập thu nhỏ ở trên, bàn phím thu nhỏ đúng giao diện đang dùng ở dưới, và một ngón tay thao tác mẫu. */
class GuideStage(private val look:Look,private val onLine:(Int)->Unit):FrameLayout(look.ctx){
 internal val u=resources.displayMetrics.density
 private val skin=Skin.of(look.ctx)
 /** Người dùng đã ẩn hàng số: bàn phím mẫu cũng bỏ hàng đó, các hàng còn lại cao lên để sân diễn giữ nguyên cỡ. */
 val bare=look.ctx.prefs().let{InputPolicy.noDigits(if(skin.kind==Skin.BERRY)!it.getBoolean("berryDigits",false) else it.getBoolean("hideDigits",false),it.getInt("input",0)==1)}
 /** Phím đặt tay để vuốt mở emoji. */
 val edge=if(!bare)"8" else if(look.ctx.prefs().getBoolean("berrySwipe",true))"." else "i"
 private val board=if(bare)MiniBoard(look.ctx,ROW*5/4,MiniBoard.FULL) else MiniBoard(look.ctx,ROW,listOf("1 2 3 4 5 6 7 8 9 0")+MiniBoard.FULL)
 private val strip=LinearLayout(look.ctx).apply{setBackgroundColor(skin.shelf)}
 private val floor=FrameLayout(look.ctx)
 private val under=Layer{drawText(it)}
 private val over=Layer{drawOver(it)}
 private var lesson:Lesson?=null
 private var line=-1
 private var clock=0f
 private var last=0L
 private var running=false
 private val animated get()=ValueAnimator.areAnimatorsEnabled()
 private inner class Layer(private val f:(Canvas)->Unit):View(context){override fun onDraw(c:Canvas)=f(c)}

 // ----- Những gì một bước được đặt trong từng khung hình -----
 var text=""
 /** Vị trí con trỏ, -1 là cuối chữ. */
 var caret=-1
 /** Trang đang phủ lên phím và phần đã mở, từ 0 tới 1. */
 var page=0
 var open=0f
 var voice=0f
 var heard=""
 var tools=0f
 var shelf=0f
 var chip=""
 /** Viên trên thanh là số điện thoại, có nút gọi tròn đứng trước. */
 var phone=false
 private var finger=0f
 private var fingerX=0f
 private var fingerY=0f
 private var fromX=0f
 private var fromY=0f
 private var pressing=0f
 private var ripple=-1f
 private var badge=""
 private var badgeKey=""
 private class Word(val s:String,val x:Float,val y:Float,val size:Float,val tone:Float,val alpha:Float)
 private val words=ArrayList<Word>()
 private val pressed=HashMap<String,Float>()

 val wide get()=width.toFloat()
 private val top get()=SKY*u
 val shelfY get()=top-SHELF*u/2
 private val boardH get()=height-top
 fun cellX(i:Int)=wide*(i+.5f)/COLS
 fun cellY(i:Int)=top+boardH*(i+.5f)/LINES
 val abcX get()=wide*.14f
 val abcY get()=height-26*u
 val chipX get()=114*u
 fun toolX(i:Int)=strip.getChildAt(i).let{(it.left+it.right)/2f}
 private val card get()=RectF(0f,0f,(wide-30*u)/2,(boardH-30*u)/2)
 fun cardX(i:Int)=10*u+card.width()/2+i*(card.width()+10*u)
 fun cardY(i:Int)=top+10*u+card.height()/2+i*(card.height()+10*u)

 init{
  importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
  background=round(look.card,look.dp(18)).apply{setStroke(max(1,look.dp(1)),look.line)}
  clipToOutline=true
  addView(under,LayoutParams(-1,-1))
  for(k in listOf("▣","snip","edit","⚙","⋯"))strip.addView(KeyFace(context,k,skin.dark).apply{setTextColor(skin.ink)},LinearLayout.LayoutParams(0,-1,1f))
  strip.addView(KeyFace(context,"",skin.dark).apply{text="×";gravity=Gravity.CENTER;includeFontPadding=false;setTextColor(skin.ink);setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,21f)},LinearLayout.LayoutParams(0,-1,.8f))
  addView(strip,LayoutParams(-1,look.dp(SHELF)).apply{topMargin=look.dp(SKY-SHELF)})
  board.show(skin);floor.addView(board,LayoutParams(-1,-2))
  addView(floor,LayoutParams(-1,-2).apply{topMargin=look.dp(SKY)})
  addView(over,LayoutParams(-1,-1))
 }
 fun play(l:Lesson){lesson=l;line=-1;clock=0f;if(animated)start() else jump(0)}
 /** Diễn lại từ dòng [i]. */
 fun jump(i:Int){
  val l=lesson?:return
  if(animated){clock=l.starts[i].toFloat();start()} else{show(l.stills[i]);if(line!=i){line=i;onLine(i)}}
 }
 private fun start(){last=0L;if(!running && isAttachedToWindow){running=true;postOnAnimation(tick)};show(clock.toInt())}
 fun stop(){running=false;removeCallbacks(tick)}
 private val tick=object:Runnable{override fun run(){
  val l=lesson
  if(!running || l==null || !isAttachedToWindow || windowVisibility!=VISIBLE){running=false;return}
  val now=frameTime()
  clock=(clock+frameStep(last,now)*1000)%l.length;last=now
  show(clock.toInt());postOnAnimation(this)
 }}
 override fun onAttachedToWindow(){super.onAttachedToWindow();if(lesson!=null && animated)start()}
 override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
 override fun onWindowVisibilityChanged(v:Int){super.onWindowVisibilityChanged(v);if(v==VISIBLE && lesson!=null && animated)start()}
 override fun onSizeChanged(w:Int,h:Int,ow:Int,oh:Int){
  super.onSizeChanged(w,h,ow,oh)
  // Vị trí các phím chỉ có sau khi xếp xong.
  post{lesson?.let{if(animated)show(clock.toInt()) else show(it.stills[max(0,line)])}}
 }

 /** Dựng khung hình ở mốc [t] mili giây. Mọi thứ chỉ phụ thuộc [t] nên diễn lại hay nhảy cóc đều được. */
 fun show(t:Int){
  val l=lesson?:return
  if(width==0 || strip.width==0)return
  text="";caret=-1;page=0;open=0f;voice=0f;heard="";tools=0f;shelf=0f;chip="";finger=0f;pressing=0f;ripple=-1f;phone=false;badge="";words.clear()
  for(k in pressed.keys)pressed[k]=0f
  l.play(this,t)
  for((k,v) in pressed)board.key(k)?.apply{scaleX=1-.08f*v;scaleY=1-.08f*v;alpha=1-.3f*v}
  strip.translationY=strip.height*(1-tools);strip.visibility=if(tools>0f)VISIBLE else INVISIBLE
  board.translationX=if(page==EMOJI)-.26f*wide*open else 0f
  under.invalidate();over.invalidate()
  val at=if(animated)l.starts.indexOfLast{t>=it} else line
  if(at!=line){line=at;onLine(at)}
 }

 // ----- Động tác -----
 fun ramp(t:Int,a:Int,b:Int):Float{val x=((t-a)/(b-a).toFloat()).coerceIn(0f,1f);return x*x*(3-2*x)}
 private val spot=Rect()
 private fun at(tag:String):Rect{board.key(tag)?.let{it.getDrawingRect(spot);offsetDescendantRectToMyCoords(it,spot);spot.offset(-board.translationX.toInt(),0)};return spot}
 fun keyX(tag:String)=at(tag).exactCenterX()
 fun keyY(tag:String)=at(tag).exactCenterY()
 private fun point(x:Float,y:Float,dx:Float,dy:Float,shown:Float){
  if(shown<=finger)return
  finger=shown;fromX=x;fromY=y;fingerX=x+dx;fingerY=y+dy
 }
 private fun near(t:Int,from:Int,to:Int)=min(ramp(t,from-220,from-40),1-ramp(t,to+40,to+240))
 private fun down(tag:String,t:Int,from:Int,to:Int){val v=min(ramp(t,from-20,from+50),1-ramp(t,to,to+120));if(v>0f)pressed[tag]=max(v,pressed[tag]?:0f)}
 /** Ngón tay đặt lên phím từ [from] tới [to], đang lệch khỏi chỗ đặt [dx], [dy] dp. */
 fun touch(tag:String,t:Int,from:Int,to:Int,dx:Float,dy:Float){
  touchAt(keyX(tag),keyY(tag),t,from,to,dx*u,dy*u);down(tag,t,from,to)
 }
 /** Như [touch] nhưng chỗ đặt và độ lệch tính bằng điểm ảnh. */
 fun touchAt(x:Float,y:Float,t:Int,from:Int,to:Int,dx:Float,dy:Float){wave(t,from);point(x,y,dx,dy,near(t,from,to))}
 private fun wave(t:Int,from:Int){if(t in from..from+420)ripple=(t-from)/420f}
 fun tap(tag:String,t0:Int,t:Int){if(board.key(tag)==null)return;val r=at(tag);wave(t,t0-60);point(r.exactCenterX(),r.exactCenterY(),0f,0f,near(t,t0-60,t0+60));down(tag,t,t0-60,t0+60)}
 fun poke(x:Float,y:Float,t0:Int,t:Int){wave(t,t0-80);point(x,y,0f,0f,near(t,t0-80,t0+80))}
 fun hold(tag:String,t:Int,from:Int,to:Int){
  val r=at(tag);wave(t,from)
  point(r.exactCenterX(),r.exactCenterY(),0f,0f,near(t,from,to+120));down(tag,t,from,to+120)
  if(t in from..to+240)pressing=((t-from)/(to-from).toFloat()).coerceIn(0f,1f)
 }
 fun hint(tag:String,s:String,alpha:Float,rise:Float=0f){
  if(alpha<=0f)return
  val r=at(tag);val q=(rise/20).coerceIn(0f,1f)
  words.add(Word(s,r.exactCenterX(),r.top+6*u-(rise+16*q)*u,12*u*(1+.5f*q),q,alpha))
 }
 fun fly(s:String,q:Float,tag:String,rise:Float){
  if(q>=1f)return
  val r=at(tag);val e=BerryRules.progress(q)
  words.add(Word(s,r.exactCenterX(),BerryRules.flightY(r.top+6*u-(rise+16)*u,u,e),18*u*BerryRules.scale(e),1f,BerryRules.flightAlpha(1f,q)))
 }
 fun pill(tag:String,s:String){badge=s;badgeKey=tag}

 // ----- Vẽ -----
 private val ink=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{textSize=17*u;color=look.ink}
 private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
 private val label=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
 private val sprites=HashMap<String,Sprite>()
 private val box=RectF()
 private fun middle(p:Paint,y:Float)=y-(p.ascent()+p.descent())/2
 private fun write(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,align:Paint.Align=Paint.Align.CENTER,bold:Boolean=false){
  label.textSize=size;label.color=color;label.textAlign=align;label.typeface=if(bold)Look.MEDIUM else Typeface.DEFAULT
  c.drawText(s,x,middle(label,y),label)
 }
 private fun pane(c:Canvas,l:Float,t:Float,r:Float,b:Float,round:Float,color:Int){brush.style=Paint.Style.FILL;brush.color=color;box.set(l,t,r,b);c.drawRoundRect(box,round,round,brush)}
 /** Biểu tượng bộ nhớ tạm đứng yên ở đầu thanh dán, như thanh thật. */
 private fun board(c:Canvas,x:Float,y:Float){
  brush.style=Paint.Style.STROKE;brush.strokeWidth=1.5f*u;brush.color=skin.ink
  c.drawRoundRect(x-5.5f*u,y-6.2f*u,x+5.5f*u,y+7.2f*u,1.8f*u,1.8f*u,brush)
  brush.style=Paint.Style.FILL;brush.color=skin.shelf;c.drawRect(x-3.4f*u,y-8.5f*u,x+3.4f*u,y-4.4f*u,brush)
  brush.style=Paint.Style.STROKE;brush.color=skin.ink;c.drawRoundRect(x-3.4f*u,y-8.2f*u,x+3.4f*u,y-4.6f*u,1.2f*u,1.2f*u,brush)
  c.drawLine(x-2.6f*u,y-.3f*u,x+2.6f*u,y-.3f*u,brush);c.drawLine(x-2.6f*u,y+3f*u,x+u,y+3f*u,brush);brush.style=Paint.Style.FILL
 }
 private fun drawText(c:Canvas){
  val x=16*u;val y=TEXT*u
  if(text.isEmpty())write(c,"Nhập tin nhắn",x+4*u,y,17*u,look.soft,Paint.Align.LEFT)
  c.drawText(text,x,middle(ink,y),ink)
  val n=if(caret in 0..text.length)caret else text.length
  pane(c,x+ink.measureText(text,0,n),y-11*u,x+ink.measureText(text,0,n)+2*u,y+11*u,u,look.accent)
  if(phone && heard.isNotEmpty())write(c,heard,wide-16*u,y,14.5f*u,0xff1fa463.toInt(),Paint.Align.RIGHT,true)
  if(shelf>0f){
   c.save();c.translate(0f,SHELF*u*(1-shelf))
   pane(c,0f,top-SHELF*u,wide,top+4*u,0f,skin.shelf)
   label.textSize=14.5f*u;label.typeface=Look.MEDIUM
   val w=label.measureText(chip)+26*u;val fixed=!chip.startsWith("=");val x0=(if(phone)48*u else 9*u)+if(fixed)42*u else 0f
   if(fixed)board(c,24*u,shelfY)
   if(phone){brush.style=Paint.Style.FILL;brush.color=0xff1fa463.toInt();c.drawCircle(68*u,shelfY,16*u,brush);handset(c,68*u,shelfY)}
   pane(c,x0,shelfY-16*u,x0+w,shelfY+16*u,16*u,if(skin.dark)0xff393a40.toInt() else -1)
   write(c,chip,x0+w/2,shelfY,14.5f*u,skin.ink,bold=true)
   write(c,"×",wide-24*u,shelfY,20*u,skin.ink)
   c.restore()
  }
 }
 /** Ống nghe điện thoại trắng nằm chéo. */
 private fun handset(c:Canvas,x:Float,y:Float){
  c.save();c.rotate(-45f,x,y);brush.style=Paint.Style.STROKE;brush.strokeCap=Paint.Cap.ROUND;brush.color=-1;brush.strokeWidth=3.4f*u
  box.set(x-7*u,y-6*u,x+7*u,y+8*u);c.drawArc(box,200f,140f,false,brush);brush.strokeWidth=5.2f*u
  c.drawLine(x-6.6f*u,y-1.2f*u,x-6.6f*u,y+1.2f*u,brush);c.drawLine(x+6.6f*u,y-1.2f*u,x+6.6f*u,y+1.2f*u,brush);brush.style=Paint.Style.FILL;c.restore()
 }
 private fun drawOver(c:Canvas){
  if(page!=0 && open>0f)drawPage(c)
  for(w in words){
   val s=sprites.getOrPut(w.s){Sprite(w.s,14*u,u)}
   val calm=if(skin.dark)0xffbbdeff.toInt() else 0xff144478.toInt();val ready=if(skin.dark)0xff6cb6ff.toInt() else 0xff0a63e6.toInt()
   val half=s.wide/2*w.size/s.size+4*u
   c.save();c.translate(w.x.coerceIn(half,max(half,wide-half)),w.y);c.scale(w.size/s.size,w.size/s.size)
   s.draw(c,Skin.blend(calm,ready,w.tone),w.alpha,skin.dark,.5f+.5f*w.tone,w.tone);c.restore()
  }
  if(badge.isNotEmpty()){
   val r=at(badgeKey)
   label.textSize=14*u;label.typeface=Look.MEDIUM
   val w=label.measureText(badge)+24*u;val x=min(r.exactCenterX(),wide-w/2-8*u);val y=r.top-20*u
   pane(c,x-w/2,y-15*u,x+w/2,y+15*u,15*u,look.accent);write(c,badge,x,y,14*u,look.onAccent,bold=true)
  }
  if(finger>0f)drawFinger(c)
 }
 private fun drawPage(c:Canvas){
  c.save();c.clipRect(0f,top,wide,height.toFloat())
  // Emoji trượt vào từ mép phải như bàn phím thật, các trang khác trồi nhẹ lên.
  if(page==EMOJI)c.translate(wide*(1-open),0f)
  val fade=if(page==EMOJI)1f else open
  val layer=if(fade<1f)c.saveLayerAlpha(0f,top,wide,height.toFloat(),(255*fade).toInt()) else -1
  brush.style=Paint.Style.FILL;brush.color=skin.ground;c.drawRect(0f,top,wide,height.toFloat(),brush)
  if(page!=EMOJI)c.translate(0f,12*u*(1-open))
  when(page){
   EMOJI->FACES.forEachIndexed{i,s->write(c,s,cellX(i%COLS),cellY(i/COLS),24*u,skin.ink)}
   SIGNS->SYMBOLS.forEachIndexed{i,row->
    val rowH=boardH/SYMBOLS.size;val w=wide/row.length
    row.forEachIndexed{n,s->
     val l=n*w+2.5f*u;val t=top+i*rowH+3*u
     pane(c,l,t,l+w-5*u,t+rowH-6*u,8*u,if(skin.dark)0x24ffffff else -1);write(c,s.toString(),l+(w-5*u)/2,t+(rowH-6*u)/2,17*u,skin.ink)
    }
   }
   VOICE->{
    val x=wide/2;val y=top+boardH*.43f
    if(heard.isNotEmpty())write(c,heard,x,top+20*u,15*u,skin.ink,bold=true) else write(c,"Đang nghe, bạn nói đi",x,top+20*u,14*u,skin.ink)
    brush.color=0xff4b7dff.toInt()
    for(i in 2 downTo 1){brush.alpha=if(i==2)34 else 62;c.drawCircle(x,y,27*u+(3+8*voice)*u*i,brush)}
    brush.alpha=255
    brush.shader=LinearGradient(x-27*u,y-27*u,x+27*u,y+27*u,0xff2f86ff.toInt(),0xff7a5cff.toInt(),Shader.TileMode.CLAMP)
    c.drawCircle(x,y,27*u,brush);brush.shader=null
    brush.color=-1;box.set(x-4.5f*u,y-12*u,x+4.5f*u,y+3*u);c.drawRoundRect(box,4.5f*u,4.5f*u,brush)
    brush.style=Paint.Style.STROKE;brush.strokeWidth=2.2f*u;brush.strokeCap=Paint.Cap.ROUND
    box.set(x-9*u,y-9*u,x+9*u,y+7*u);c.drawArc(box,15f,150f,false,brush)
    c.drawLine(x,y+7*u,x,y+12*u,brush);c.drawLine(x-5*u,y+12*u,x+5*u,y+12*u,brush);brush.style=Paint.Style.FILL
    val key=if(skin.dark)0x24ffffff else 0x14000000
    pane(c,8*u,abcY-18*u,wide*.26f,abcY+18*u,12*u,key);write(c,"ABC",abcX,abcY,14.5f*u,skin.ink)
    pane(c,wide*.26f+8*u,abcY-18*u,wide*.74f-8*u,abcY+18*u,12*u,key);write(c,"Dấu cách",x,abcY,14.5f*u,skin.ink)
    pane(c,wide*.74f,abcY-18*u,wide-8*u,abcY+18*u,12*u,key);write(c,"Xóa",wide*.86f,abcY,14.5f*u,skin.ink)
   }
   CLIPS->COPIED.forEachIndexed{i,(whenAt,first,second)->
    val r=card;r.offset(10*u+(i%2)*(r.width()+10*u),top+10*u+(i/2)*(r.height()+10*u))
    pane(c,r.left,r.top,r.right,r.bottom,13*u,if(skin.dark)0xff393a40.toInt() else -1)
    write(c,whenAt,r.left+11*u,r.top+16*u,11.5f*u,if(skin.dark)0xff9fcaff.toInt() else 0xff2460a9.toInt(),Paint.Align.LEFT)
    write(c,first,r.left+11*u,r.top+36*u,14*u,skin.ink,Paint.Align.LEFT)
    write(c,second,r.left+11*u,r.top+54*u,14*u,skin.ink,Paint.Align.LEFT)
   }
  }
  if(layer>=0)c.restoreToCount(layer)
  c.restore()
 }
 private val tip=Fingertip(u,look.accent,skin.dark)
 private fun drawFinger(c:Canvas)=tip.draw(c,fromX,fromY,fingerX,fingerY,finger,ripple,pressing)
 // Sân diễn cao đúng bằng bàn phím mẫu, dù trang chứa nó còn thừa chỗ.
 override fun onMeasure(ws:Int,hs:Int)=super.onMeasure(ws,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED))
 companion object{
  const val EMOJI=1;const val VOICE=2;const val CLIPS=3;const val SIGNS=4
  private const val ROW=33;private const val SKY=94;private const val SHELF=44;private const val TEXT=25
  private const val COLS=7;private const val LINES=4
  private val SYMBOLS=listOf("1234567890","+×÷=/_<>[]","!@#₫%^&*()","-'\":;,?.")
  private val FACES="😀 😃 😄 😁 😆 😅 😂 🤣 😊 😍 🎉 😘 😎 🤩 👍 👏 🙏 💪 👋 🤝 👌 🌸 🌻 🍀 ☀️ ⭐ 🔥 🎂".split(' ')
  private val COPIED=listOf(Triple("1 phút trước","12 Lê Lợi, Huế",""),Triple("20 phút trước","Hẹn 9 giờ sáng","thứ Bảy"),Triple("Hôm qua","Cảm ơn bạn nhiều",""),Triple("Đã ghim","Mã khách hàng","KH 2048"))
 }
}
