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
 fun progress(t:Float):Float {
  val x=t.coerceIn(0f,1f)
  // Android's default accelerate/decelerate curve, shared with the tutorial.
  return ((1.0-kotlin.math.cos(Math.PI*x))*.5).toFloat()
 }
 fun flightY(start:Float,density:Float,q:Float)=start-RISE_DP*density*q
 fun flightAlpha(initial:Float,q:Float)=initial*(1f-.5f*q)
 fun active(elapsedNs:Long)=elapsedNs in 0 until DURATION_MS*1_000_000L
}
