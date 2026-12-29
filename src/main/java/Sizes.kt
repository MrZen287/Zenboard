package vn.labansung

import android.content.SharedPreferences
import kotlin.math.max

/**
 * Cỡ bàn phím do người dùng kéo tay, nhớ riêng cho từng màn: Closed (màn gập hoặc máy thường), Open (màn mở), Side (màn ngang thấp), Float (bàn phím nổi).
 * sizeRow là chiều cao một hàng (phần mười dp), sizeLift là khoảng nâng khỏi đáy (dp), sizeEdge là các mép dọc.
 *
 * Mép dọc tính theo phần vạn bề rộng bàn phím: hai số khi phím liền, bốn số khi chia đôi (trái và phải của từng nửa).
 */
object Sizes{
 const val FULL=10000
 const val ROW="sizeRow";const val LIFT="sizeLift";const val EDGE="sizeEdge"
 private val screens=listOf("Closed","Open","Side","Float")
 fun screen(wide:Boolean,floating:Boolean,tall:Int)=when{floating->"Float";wide && tall<480->"Side";wide->"Open";else->"Closed"}
 fun edgeKey(screen:String,split:Boolean)=EDGE+screen+if(split)"Split" else "Full"
 fun lowest(tall:Int)=if(tall<480)30 else 38
 /** Hàng cao nhất, tính bằng dp. Năm hàng chiếm khoảng bảy phần mười màn hình. */
 fun highest(tall:Int)=max(lowest(tall),tall*14/100)
 /** Phím và khoảng nâng cộng lại không vượt quá phần này của màn hình, để còn thấy ô đang gõ. */
 const val ROOM=.85f

 private const val HALF=2300
 private const val WHOLE=5500
 private const val RIM=80
 private const val SPARE=150
 /** Các hàng có hơn năm phím mỗi nửa (hàng cách, hàng Shift) lấn vào giữa, nên khe phải đủ chỗ cho chúng. */
 private fun need(l:Float,r:Float)=max(max(1.5f*l-.5f*r,.5f*(l+r)),.5f*l)+SPARE
 fun fits(e:IntArray)=when(e.size){
  2->e[0]>=0 && e[1]<=FULL && e[1]-e[0]>=WHOLE
  4->e[0]>=RIM && e[3]<=FULL-RIM && e[1]-e[0]>=HALF && e[3]-e[2]>=HALF && e[2]-e[1]>=need((e[1]-e[0])/5f,(e[3]-e[2])/5f)
  else->false
 }
 /** Dời các mép trong [which] đi [by], dừng ở chỗ xa nhất còn hợp lệ. */
 fun move(from:IntArray,which:List<Int>,by:Int):IntArray{
  fun at(d:Int)=from.copyOf().also{for(i in which)it[i]+=d}
  if(!fits(from))return from
  if(fits(at(by)))return at(by)
  // Miền hợp lệ là miền lồi nên chia đôi luôn tìm ra điểm dừng.
  var good=0;var bad=by
  while(kotlin.math.abs(bad-good)>1){val mid=(good+bad)/2;if(fits(at(mid)))good=mid else bad=mid}
  return at(good)
 }
 fun pack(e:IntArray)=e.joinToString(",")
 fun edges(s:String?,split:Boolean):IntArray?{
  val list=s?.split(',')?.map{it.toIntOrNull()?:return null}?:return null
  return list.toIntArray().takeIf{it.size==(if(split)4 else 2) && fits(it)}
 }
 /** Mép ban đầu khi chưa kéo: khớp với tỉ lệ có sẵn của bố cục. [lean] xem [InputPolicy.lean], [gap] là hệ số khoảng giữa. */
 fun start(split:Boolean,lean:Int,gap:Float):IntArray{
  if(!split)return intArrayOf(if(lean>0)lean*100 else 0,if(lean<0)FULL+lean*100 else FULL)
  val all=202f+1274f+490f*gap
  val a=(101f/all*FULL).toInt();val b=(738f/all*FULL).toInt()
  return intArrayOf(a,b,FULL-b,FULL-a)
 }
 /** Quên cỡ đã kéo để các lựa chọn trong Cài đặt có tác dụng trở lại. */
 fun forget(p:SharedPreferences,vararg what:String,on:List<String> =screens){
  val edit=p.edit()
  for(s in on){
   if(ROW in what)edit.remove(ROW+s)
   if(LIFT in what)edit.remove(LIFT+s)
   if(EDGE in what){edit.remove(edgeKey(s,true));edit.remove(edgeKey(s,false))}
  }
  edit.apply()
 }
 fun any(p:SharedPreferences)=p.all.keys.any{it.startsWith(ROW) || it.startsWith(LIFT) || it.startsWith(EDGE)}
}
