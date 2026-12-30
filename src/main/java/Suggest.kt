package vn.labansung

/** Ảnh chụp phần đang gõ vào đúng lúc bấm phím. Hai lần giống hệt nhau thì gợi ý cũng giống nhau, khỏi tính lại. */
data class Ask @JvmOverloads constructor(val raw:String,val shown:String,val previous:String,val before:String,val context:List<String>,
 val options:Options,val literal:Boolean,val english:Boolean,val predict:Boolean,val next:Boolean,
 val personal:Boolean,val kind:String,val foreign:Boolean,val phrase:Boolean,val bar:Boolean,val bold:Boolean,
 /** Người dùng vừa bấm xóa để lấy lại chữ này nên không sửa nó. */
 val rejected:Boolean,val model:WordModel?,val touches:Touches=Touches.NONE,val speller:Speller?=null){
 /** Chắc chắn không có gì để gợi ý. */
 val empty get()=!predict || shown.isEmpty() && !next
}

/** Gợi ý cho một [Ask]. [tips] là từ theo chữ cái kế tiếp, xếp theo ưu tiên; [longer] là cụm dài hơn của cùng từ đó. */
class Tips(val ask:Ask,val tips:Map<Char,String> =emptyMap(),val longer:Map<Char,String> =tips,val correction:String?=null,
 val words:List<Pair<String,Boolean>> =emptyList(),
 /** Kết quả rà lỗi phím bấm, để phím cách dùng lại. [checked] là đã rà, dù không thấy gì để sửa. */
 val checked:Boolean=false,val repair:String?=null)

/** Dữ liệu học riêng của người dùng mà [Suggest] cần hỏi. */
interface Own{
 fun fix(word:String,sure:Boolean):String?
 fun expand(letters:String):String?
 fun kept(word:String):Boolean
 /** Người dùng đã gõ và giữ cặp từ này ít nhất hai lần. */
 fun uses(previous:String,word:String):Boolean
 fun <T> guess(model:WordModel,own:Boolean,kind:String,trust:(String)->Boolean,f:(Guess)->T):T
}

/** Tính gợi ý. Chỉ đọc [Ask], không chạm vào bàn phím, nên chạy được ở luồng nền. */
class Suggest(private val lex:Lexicon,private val english:English,private val own:Own){
 companion object{
  /** Phần đang gõ quy về phím Telex để sửa lỗi. Khi gõ VNI mà chưa có số thì chữ s, f, r, x, j không phải là dấu. */
  fun plain(raw:String,options:Options,literal:Boolean):String?{
   if(literal)return null
   if(!options.vni)return raw
   if(raw.none{it.isDigit()} && Viet.render(raw,options.copy(vni=false,english=false))!=raw)return null
   return Viet.telexKeys(raw,options)
  }
 }
 private fun <T> Ask.guess(f:(Guess)->T)=model?.let{own.guess(it,personal,kind,lex::known,f)}
 private fun keys(a:Ask)=plain(a.raw,a.options,a.literal)
 /** Chữ nên thay cho phần đang gõ, hoặc null. Gợi ý trên phím cách và lúc bấm phím cách đều hỏi ở đây nên luôn khớp nhau. */
 fun repaired(a:Ask):String?{
  val m=a.model?:return null
  if(a.english || a.literal || a.rejected || a.personal && own.kept(a.shown))return null
  val known=lex.known(a.shown)
  if(Viet.escaped(a.raw,a.shown,a.options) || a.personal && own.uses(a.previous,a.shown))return null
  val s=a.speller
  // Biết đủ chỗ chạm thì tìm từ hợp nhất với các chỗ đó. Từ người dùng hay gõ thì để yên.
  val aimed=s!=null && !a.options.vni && a.touches.covers(a.raw)
  if(aimed && !lex.supplemental(a.shown) && !lex.slang(a.raw) && !lex.slang(a.shown))
   s!!.read(a.touches,a.raw,a.shown,a.previous,a.before,known,lex.foreign(a.raw) || Viet.english(a.raw.lowercase()))?.let{return Viet.format(a.raw,it)}
  return lex.repair(keys(a)?:return null,a.shown,a.options.copy(vni=false),m,a.previous,a.before,a.bold,aimed && !a.bold)
 }
 fun run(a:Ask):Tips{
  if(a.empty)return Tips(a)
  val shown=a.shown
  val native=a.guess{it.next(a.context,shown,keys=if(a.options.vni || a.literal)"" else a.raw.lowercase())}?.mapValues{(_,w)->Viet.format(shown,w)}.orEmpty()
  // Đang gõ tiếng Anh thì từ tiếng Anh đứng trước, phím còn trống mới tới từ tiếng Việt.
  val foreign=a.foreign && (a.english || lex.sounds(a.raw,shown,a.previous))
  val tips=if(!foreign)native else english.predictions(a.raw).let{e->
   val clear=lex.known(shown) || lex.plausible(shown)
   if(e.isEmpty())native else e.entries.take(if(clear)2 else 3).associate{it.key to it.value}.let{it+native.filterKeys{k->k !in it}.entries.take(3-it.size).associate{(k,w)->k to w}}
  }
  // Đủ chắc chắn thì nối thêm tối đa bốn chữ.
  val longer=if(a.phrase)a.guess{g->tips.mapValues{(_,w)->
   if(lex.known(w))g.more(a.context+w)?.joinToString(" ",w+" ")?:w else w}}?:tips else tips
  val alternatives by lazy(LazyThreadSafetyMode.NONE){lex.suggest(shown,a.model,a.previous,a.before)}
  var checked=false;var repair:String?=null
  val correction=if(foreign && !lex.known(shown))english.fix(a.raw) else if(shown.length>=2)
   (if(a.personal)own.fix(shown,false) else null)?.let{Viet.format(shown,it)}
    ?:(Fixes.words[shown.lowercase()]?:Fixes.words[a.raw.lowercase()])?.let{Viet.format(shown,it)}
    ?:Fixes.phrase(a.previous,shown)?.takeIf{it.first==a.previous}?.second
    ?:repaired(a).also{checked=true;repair=it}?:a.model?.let{m->
     if(lex.known(shown))lex.context(shown,m,a.previous,a.before,50.0)
     else keys(a)?.let{lex.split(it,shown,a.options.copy(vni=false),m,a.previous,a.before)}?.let{it.first+" "+it.second}}
    ?:Fixes.teen(shown)?:(if(a.personal && !lex.known(shown))own.expand(shown) else null)?.let{Viet.format(shown,it)}?:alternatives.firstOrNull{
     // Đang gõ dở một vần có thật (tie của tiếng) thì đừng gợi ý bớt chữ.
     !lex.supplemental(it) && (it.length>=shown.length || !lex.plausible(shown))} else null
  if(!a.bar)return Tips(a,tips,longer,correction,emptyList(),checked,repair)
  // Trên thanh rộng hơn nên có thêm cụm bắt đầu bằng chữ đang gõ và các cách bỏ dấu khác.
  val now=correction?:shown
  val phrase=if(longer!==tips && shown.length>=2 && lex.known(now))a.guess{it.more(a.context+now)}?.joinToString(" ","$now ") else null
  val rest=if(!foreign && a.model!=null && shown.length>=2 && (shown==Marks.plain(shown) || !lex.known(shown)))alternatives else emptyList()
  val words=(listOfNotNull(a.raw.takeIf{it.isNotBlank() && it!=shown}?.let{it to false})+listOfNotNull(correction?.let{it to true})+(listOfNotNull(phrase)+longer.values+rest).map{it to false})
   .distinctBy{it.first.lowercase()}.filter{!it.first.equals(shown,true)}.take(8)
  return Tips(a,tips,longer,correction,words,checked,repair)
 }
}
