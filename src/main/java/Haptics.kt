package vn.labansung

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View

/** Rung phím theo độ mạnh và kiểu đã chọn. Mức 0 giữ đúng phản hồi của hệ thống. */
class Haptics(ctx:Context){
 /** ARM: vừa đủ ngưỡng chọn. DISARM: vừa lùi khỏi ngưỡng. STEP: qua một nấc khi kéo. */
 enum class Event{KEY,FIX,ARM,DISARM,STEP}
 private val motor=ctx.getSystemService(Vibrator::class.java)
 private val rich=motor!=null && motor.hasVibrator() &&
  motor.areAllPrimitivesSupported(Composition.PRIMITIVE_TICK,Composition.PRIMITIVE_CLICK)
 private val soft=Build.VERSION.SDK_INT>=31 && motor!=null && motor.areAllPrimitivesSupported(Composition.PRIMITIVE_LOW_TICK)
 private val cache=HashMap<Int,VibrationEffect>()

 fun play(view:View,strength:Int,style:Int,event:Event){
  if(strength==0 || motor==null || !motor.hasVibrator()){
   val modern=Build.VERSION.SDK_INT>=34
   view.performHapticFeedback(when(event){
    Event.KEY->HapticFeedbackConstants.KEYBOARD_TAP
    Event.FIX->HapticFeedbackConstants.GESTURE_END
    Event.ARM->if(modern)HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CLOCK_TICK
    Event.DISARM->if(modern)HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE else HapticFeedbackConstants.CLOCK_TICK
    Event.STEP->if(modern)HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
   })
   return
  }
  val effect=cache.getOrPut(strength*100+style*10+event.ordinal){build(strength,style,event)}
  if(Build.VERSION.SDK_INT>=33)motor.vibrate(effect,VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
  else motor.vibrate(effect)
 }

 private fun build(strength:Int,style:Int,event:Event):VibrationEffect{
  val level=listOf(.28f,.55f,1f)[(strength-1).coerceIn(0,2)]
  if(rich){
   val c=VibrationEffect.startComposition()
   val tap=when(style){1->Composition.PRIMITIVE_TICK;2->if(soft)Composition.PRIMITIVE_LOW_TICK else Composition.PRIMITIVE_TICK;else->Composition.PRIMITIVE_CLICK}
   when(event){
    Event.KEY->c.addPrimitive(tap,level)
    Event.ARM->c.addPrimitive(Composition.PRIMITIVE_CLICK,level*.8f)
    Event.DISARM->c.addPrimitive(Composition.PRIMITIVE_TICK,level*.35f)
    Event.STEP->c.addPrimitive(Composition.PRIMITIVE_TICK,level*.6f)
    Event.FIX->c.addPrimitive(Composition.PRIMITIVE_TICK,level*.4f).addPrimitive(Composition.PRIMITIVE_TICK,level*.7f,45).addPrimitive(tap,level,45)
   }
   return c.compose()
  }
  val ms=when(style){1->8L;2->22L;else->14L}
  if(motor.hasAmplitudeControl()){
   val amp=(255*level*(if(style==2).6f else 1f)).toInt().coerceIn(1,255)
   return when(event){
    Event.KEY,Event.ARM->VibrationEffect.createOneShot(ms,amp)
    Event.DISARM,Event.STEP->VibrationEffect.createOneShot(8,(amp/2).coerceAtLeast(1))
    Event.FIX->VibrationEffect.createWaveform(longArrayOf(ms,35,ms),intArrayOf(amp/2,0,amp),-1)
   }
  }
  // Máy không chỉnh được biên độ: đổi độ dài để phân biệt mức.
  return VibrationEffect.createOneShot(if(event==Event.DISARM || event==Event.STEP)8L else ms+(strength-1)*8L,VibrationEffect.DEFAULT_AMPLITUDE)
 }
}
