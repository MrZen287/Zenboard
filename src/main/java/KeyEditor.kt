package vn.labansung

import android.content.Context
import android.view.*
import android.widget.*

object KeyEditor {
 fun open(ctx:Context){
  val look=Look(ctx);val p=ctx.prefs()
  val order=InputPolicy.order(p.getString("keyOrder",null)).toCharArray()
  val large=p.getString("bigKeys","").orEmpty().toSet().toMutableSet()
  val box=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
  val keys=ArrayList<TextView>()
  fun paint(){keys.forEachIndexed{i,v->
   val big=order[i] in large
   v.text=order[i].uppercase();v.setTextColor(if(big)look.accent else look.ink)
   v.background=round(if(big)0x4429aadd else 0x20888888,look.dp(6))
   v.contentDescription=v.text.toString()+if(big)", phím rộng" else ""
  }}
  for(row in listOf(0..9,10..18,19..25)){
   val line=LinearLayout(ctx)
   box.addView(line,LinearLayout.LayoutParams(-1,look.dp(48)))
   for(i in row){
    val v=TextView(ctx).apply{
     gravity=Gravity.CENTER;textSize=16f
     setOnClickListener{if(!large.add(order[i]))large.remove(order[i]);paint()}
     setOnLongClickListener{startDragAndDrop(null,View.DragShadowBuilder(it),it,0)}
     setOnDragListener{target,event->
      val from=keys.indexOf(event.localState)
      if(from<0)false else{
       when(event.action){
        DragEvent.ACTION_DRAG_ENTERED->target.alpha=.45f
        DragEvent.ACTION_DRAG_EXITED,DragEvent.ACTION_DRAG_ENDED->target.alpha=1f
        DragEvent.ACTION_DROP->{val old=order[i];order[i]=order[from];order[from]=old;paint()}
       }
       true
      }
     }
    }
    keys.add(v);line.addView(v,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(2,3,2,3)})
   }
  }
  paint()
  Sheet(look,"Sắp xếp phím chữ","Giữ rồi kéo chữ sang vị trí mới. Chạm để nới phím, chạm lần nữa để bỏ.").add(box)
   .button("Lưu",true){p.edit().putString("keyOrder",String(order)).putString("bigKeys",large.joinToString("")).apply();true}
   .button("Mặc định"){p.edit().remove("keyOrder").remove("bigKeys").apply();true}.button("Hủy").show()
 }
}
