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
 const val DURATION_MS=1000
 const val RISE_DP=80f
 // Speed is in dp/ms. Match the release velocity within a comfortable range.
 fun boost(speed:Float)=(speed*DURATION_MS/RISE_DP-2f).coerceIn(0f,4f)
 fun progress(t:Float,boost:Float=1f):Float {
  val x=t.coerceIn(0f,1f)
  val rest=1f-x
  return 1f-rest*rest/(1f+boost*x)
 }
 fun flightY(start:Float,density:Float,q:Float)=start-RISE_DP*density*q
 fun flightAlpha(initial:Float,t:Float):Float {
  val x=((t-.08f)/.92f).coerceIn(0f,1f)
  return initial*(1f-x*x*(3f-2f*x))
 }
 fun scale(q:Float)=1f-.09f*q
 fun active(elapsedNs:Long)=elapsedNs in 0 until DURATION_MS*1_000_000L
}