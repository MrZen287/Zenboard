package vn.labansung

/** Preserve the best local candidate and blend context options without changing automatic edits. */
object AlmRank{
 fun merge(t:Tips,predictions:List<String>):Tips{
  val a=t.ask
  if(a.empty || a.literal || a.english || a.rejected)return t
  val prefix=Marks.plain(a.shown.lowercase())
  val proposed=linkedMapOf<Char,String>()
  val phrases=mutableMapOf<Char,String>()
  for(item in predictions){
   if(item.length !in 2..32 || !item.all{it.isLetter() || it==' '})continue
   val w=item.substringBefore(' ')
   if(w.length !in 2..12 || w.equals(a.previous,true) || !Marks.fits(a.shown,w))continue
   val flat=Marks.plain(w.lowercase())
   if(!flat.startsWith(prefix))continue
   val k=flat.getOrNull(prefix.length)?:continue
   if(k !in 'a'..'z' || k in proposed)continue
   proposed[k]=Viet.format(a.shown,w)
   if(a.phrase && item.length>w.length)phrases[k]=Viet.format(a.shown,item)
  }
  if(proposed.isEmpty())return t
  val keys=linkedMapOf<Char,String>()
  val max=if(prefix.isEmpty())6 else 4
  val local=t.tips.entries.toList()
  val extra=proposed.entries.toList()
  for(i in 0 until max){
   local.getOrNull(i)?.let{keys.putIfAbsent(it.key,it.value)}
   if(keys.size>=max)break
   extra.getOrNull(i)?.let{keys.putIfAbsent(it.key,it.value)}
   if(keys.size>=max)break
  }
  val longer=keys.mapValues{(k,w)->if(t.tips[k]==w)t.longer[k]?:w else phrases[k]?:w}
  val bar=if(!a.bar)t.words else (t.words.take(2)+longer.values.map{it to false}+t.words.drop(2))
   .distinctBy{it.first.lowercase()}.take(8)
  return Tips(a,keys,longer,t.correction,bar,t.checked,t.repair)
 }
}
