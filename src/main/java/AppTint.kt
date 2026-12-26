package vn.labansung

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color

/** Chỉ xét biểu tượng của ứng dụng đang nhập. Không đọc nội dung cửa sổ. */
object AppTint {
 fun read(ctx:Context,name:String):Int?=runCatching {
  val icon=ctx.packageManager.getApplicationIcon(name).mutate()
  val bitmap=Bitmap.createBitmap(36,36,Bitmap.Config.ARGB_8888)
  try{
   icon.setBounds(0,0,36,36)
   icon.draw(Canvas(bitmap))
   val weights=FloatArray(24)
   val hsv=FloatArray(3)
   for(y in 0..35)for(x in 0..35){
    val pixel=bitmap.getPixel(x,y)
    if(Color.alpha(pixel)<160)continue
    Color.colorToHSV(pixel,hsv)
    if(hsv[1]<.18f || hsv[2]<.2f)continue
    weights[((hsv[0]+7.5f)/15).toInt()%24]+=hsv[1]*hsv[2]
   }
   val best=weights.indices.maxBy{weights[it]}
   if(weights[best]<10f)null else Color.HSVToColor(floatArrayOf(best*15f,.74f,.86f))
  }finally{bitmap.recycle()}
 }.getOrNull()
}
