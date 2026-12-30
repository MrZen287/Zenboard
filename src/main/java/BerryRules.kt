package vn.labansung

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object BerryRules {
 private val date=DateTimeFormatter.ofPattern("dd/MM/yyyy",Locale.ROOT)
 private val time=DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT)
 fun expand(raw:String,shown:String,personal:Map<String,String>,allow:Boolean,now:()->LocalDateTime,version:()->String):String? {
  if(!allow)return null
  val key=raw.lowercase()
  val composed=shown.lowercase()
  if(key in personal || composed in personal)return null
  return when(key){
   "ngdd"->date.format(now())
   "thgdd"->time.format(now())
   "phbản","phbanr"->version()
   else->if(composed=="phbản")version() else null
  }
 }
 enum class Swipe { TAP, DELETE, RESTORE, SYMBOLS }
 fun swipe(dx:Float,dy:Float):Swipe=when{
  dy>=40f && dy>kotlin.math.abs(dx)*1.45f->Swipe.SYMBOLS
  kotlin.math.abs(dx)>=56f && kotlin.math.abs(dx)>kotlin.math.abs(dy)*1.65f->if(dx<0)Swipe.DELETE else Swipe.RESTORE
  else->Swipe.TAP
 }
 const val DURATION_MS=340
 const val RISE_DP=64f
 // Speed is in dp/ms. Match the release velocity within a comfortable range.
 fun boost(speed:Float)=(speed*DURATION_MS/RISE_DP).coerceIn(1.25f,2.65f)
 fun progress(t:Float,boost:Float=1.85f):Float {
  val x=t.coerceIn(0f,1f)
  // Hermite: tiếp nối tốc độ nhả tay và hạ vận tốc về 0 ở cuối.
  return x*x*(3f-2f*x)+boost*x*(1f-x)*(1f-x)
 }
 fun flightY(start:Float,density:Float,q:Float)=start-RISE_DP*density*q
 fun flightAlpha(initial:Float,t:Float):Float {
  val x=((t-.16f)/.84f).coerceIn(0f,1f)
  return initial*(1f-x*x*(3f-2f*x))
 }
 fun scale(q:Float)=1f-.055f*q*q
 fun active(elapsedNs:Long)=elapsedNs in 0 until DURATION_MS*1_000_000L
}