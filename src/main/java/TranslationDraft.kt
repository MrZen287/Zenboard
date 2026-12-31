package vn.labansung

/** A committed pair stays together until that part of the sentence is edited. */
internal data class DraftPart(val source:String,val target:String,val direct:Boolean=false)
internal class TranslationDraft {
 var pieces=listOf<DraftPart>();private set
 var caret=0;private set
 var anchor=0;private set
 val text get()=pieces.joinToString(""){it.source}
 val output get()=pieces.joinToString(""){it.target}
 val left get()=minOf(anchor,caret)
 val right get()=maxOf(anchor,caret)
 fun select(pos:Int,end:Int=pos){
  val n=text.length
  anchor=pos.coerceIn(0,n);caret=end.coerceIn(0,n)
 }
 // A new language pair invalidates translated spans, never hand-written text.
 fun forNewPair():TranslationDraft{
  val next=TranslationDraft()
  next.commit(pieces.map{if(it.direct)it else it.copy(target="")})
  next.select(anchor,caret)
  return next
 }
 fun reset(){pieces=emptyList();select(0)}
 private fun direct(s:String)=DraftPart(s,s,true)
 private fun normalized(list:List<DraftPart>):List<DraftPart>{
  val out=mutableListOf<DraftPart>()
  for(p in list){
   if(p.source.isEmpty() && p.target.isEmpty())continue
   val last=out.lastOrNull()
   if(last!=null && last.direct==p.direct)out[out.lastIndex]=DraftPart(last.source+p.source,last.target+p.target,p.direct)
   else out.add(p)
  }
  return out
 }
 // The source and target lengths can differ. Boundaries snap to whole words.
 private fun boundary(a:String,b:String,n:Int):Int{
  if(n<=0)return 0
  if(n>=a.length)return b.length
  if(a==b)return n
  val words=Regex("""\S+""")
  val aa=words.findAll(a).toList();val bb=words.findAll(b).toList()
  if(aa.isEmpty() || bb.isEmpty())return if(n*2<a.length)0 else b.length
  val count=aa.count{it.range.last<n}
  if(count==0)return 0
  val mapped=((count*bb.size+aa.size/2)/aa.size).coerceIn(1,bb.size)
  val end=bb[mapped-1].range.last+1
  return if(a[n-1].isWhitespace())bb.getOrNull(mapped)?.range?.first?:b.length else end
 }
 private fun piece(p:DraftPart,start:Int,end:Int,top:Boolean):DraftPart?{
  val a=if(top)p.target else p.source
  if(start>=end)return null
  if(start==0 && end==a.length)return p
  if(p.direct)return direct(a.substring(start,end))
  val b=if(top)p.source else p.target
  val lo=boundary(a,b,start);var hi=boundary(a,b,end)
  if(top && a!=b && end<a.length && end>0 && !a[end-1].isWhitespace() && !a[end].isWhitespace()){
   // Keep the original phrase while the user is still erasing its last word.
   val next=a.indexOfFirstFrom(end)
   hi=boundary(a,b,next)
  }
  return if(top)DraftPart(b.substring(lo,hi),a.substring(start,end))
   else DraftPart(a.substring(start,end),b.substring(lo,hi))
 }
 private fun String.indexOfFirstFrom(start:Int):Int{
  var i=start
  while(i<length && !this[i].isWhitespace())i++
  return i
 }
 private fun splice(start:Int,end:Int,value:String,top:Boolean){
  val before=mutableListOf<DraftPart>();val after=mutableListOf<DraftPart>()
  var at=0
  for((index,p) in pieces.withIndex()){
   val n=if(top)p.target.length else p.source.length
   val x=(start-at).coerceIn(0,n);val y=(end-at).coerceIn(0,n)
   if(top && !p.direct && x>0 && y<n && !p.target[x-1].isWhitespace() && !p.target[y].isWhitespace() &&
     p.target.substring(x,y).none{it.isWhitespace()}){
    val t=p.target.replaceRange(x,y,value)
    if(value.isEmpty())before.add(p.copy(target=t))
    else{
     val l=p.target.take(x).indexOfLast{it.isWhitespace()}+1
     val r=p.target.indexOfFirstFrom(y)
     piece(p,0,l,true)?.let(before::add)
     before.add(direct(p.target.substring(l,x)+value+p.target.substring(y,r)))
     piece(p,r,n,true)?.let(after::add)
    }
    pieces=normalized(before+after+pieces.drop(index+1))
    return
   }
   piece(p,0,x,top)?.let(before::add)
   piece(p,y,n,top)?.let(after::add)
   at+=n
  }
  pieces=normalized(before+listOf(if(top)direct(value) else DraftPart(value,""))+after)
  if(!top){
   var offset=0
   pieces=pieces.map{p->
    val touches=start<=offset+p.source.length && start+value.length>=offset
    offset+=p.source.length
    if(touches && !p.direct)p.copy(target="") else p
   }
  }
 }
 fun edit(value:String){
  val start=left
  splice(start,right,value,false)
  select(start+value.length)
 }
 fun mirror(new:String){
  val old=output
  if(new==old)return
  if(new.isEmpty()){reset();return}
  var a=old.commonPrefixWith(new).length
  var b=old.drop(a).commonSuffixWith(new.drop(a)).length
  // A replacement such as Hello -> Hi must protect the entire edited word.
  if(a+b<new.length && a+b<old.length){
   while(a>0 && old[a-1].isLetterOrDigit() && new[a-1].isLetterOrDigit() && old[a].isLetterOrDigit())a--
   while(b>0 && old[old.length-b].isLetterOrDigit() && old[old.length-b-1].isLetterOrDigit())b--
  }
  splice(a,old.length-b,new.substring(a,new.length-b),true)
  select(text.length)
 }
 fun commit(result:List<DraftPart>){pieces=result;select(anchor,caret)}
}
// Preview a source-side deletion without moving the editor's selection.
internal class TranslationErase {
 private data class Undo(val parts:List<DraftPart>,val anchor:Int,val caret:Int,val until:Long)
 private val undo=ArrayDeque<Undo>()
 var preview:IntRange?=null;private set
 fun clear(){preview=null;undo.clear()}
 fun range(draft:TranslationDraft,count:Int):IntRange?{
  if(count<=0)return null
  if(draft.left!=draft.right)return draft.left until draft.right
  val end=draft.left
  val n=InputPolicy.eraseLength(draft.text.take(end),count)
  return if(n==0)null else end-n until end
 }
 fun show(draft:TranslationDraft,count:Int):Int{
  val span=range(draft,count)
  preview=span
  if(span==null)return 0
  return InputPolicy.eraseWordsIn(draft.text.substring(span)).coerceAtLeast(1)
 }
 fun cancel(){preview=null}
 fun cut(draft:TranslationDraft,count:Int,now:Long):Boolean{
  cancel()
  val span=range(draft,count)?:return false
  if(undo.size==8)undo.removeFirst()
  undo.addLast(Undo(draft.pieces,draft.anchor,draft.caret,now+5000))
  draft.select(span.first,span.last+1)
  draft.edit("")
  return true
 }
 fun restore(draft:TranslationDraft,now:Long):Boolean{
  cancel()
  val last=undo.removeLastOrNull()?:return false
  if(now>last.until){clear();return false}
  draft.commit(last.parts)
  draft.select(last.anchor,last.caret)
  return true
 }
}