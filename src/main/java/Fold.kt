package vn.labansung

import android.content.SharedPreferences

/** Bố cục nhớ riêng cho màn mở và màn gập: pref layoutOpen (0 chia đôi, 1 liền) và layoutClosed (0 gọn, 1 vừa màn), 2 lệch trái, 3 lệch phải. */
object Fold {
  val OPEN=arrayOf("Chia đôi","Liền","Lệch trái","Lệch phải")
  val CLOSED=arrayOf("Gọn","Vừa màn","Lệch trái","Lệch phải")
 const val SPLIT=0;const val SNUG=0;const val LEFT=2;const val RIGHT=3
 /** Chuyển lựa chọn chung của các bản trước sang hai lựa chọn riêng. */
 fun migrate(p:SharedPreferences){
  if(p.getBoolean("fold2",false))return
  val edit=p.edit().putBoolean("fold2",true)
  when(p.getInt("layout",0)){
   1->edit.putInt("layoutOpen",1).putInt("layoutClosed",1)
   3->edit.putInt("layoutOpen",LEFT).putInt("layoutClosed",LEFT)
   4->edit.putInt("layoutOpen",RIGHT).putInt("layoutClosed",RIGHT)
  }
  edit.apply()
 }
}
