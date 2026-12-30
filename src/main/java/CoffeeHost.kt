package vn.labansung
import android.content.ContextWrapper
import android.widget.*
import android.view.*

class CoffeeHost(val host:Settings):ContextWrapper(host){
 private val look=Look(host)
 @JvmField val ink=look.ink
 @JvmField val muted=look.soft
 @JvmField val jade=look.accent
 @JvmField val night=look.dark
 @JvmField val soft=look.card
 fun d(n:Int)=look.dp(n)
 fun line(vertical:Boolean)=LinearLayout(host).apply{orientation=if(vertical)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
 fun fill(parent:LinearLayout,v:View)=parent.addView(v,LinearLayout.LayoutParams(0,-2,1f))
 fun shape(color:Int,r:Int)=round(color,d(r))
 fun ripple(color:Int,r:Int)=look.ripple(shape(color,r))
 fun label(s:String,n:Int,c:Int)=look.label(s,n.toFloat(),c)
 fun sheet(title:String,body:View)=Sheet(look,title).add(body).button("Đóng").show()
 fun action(s:String,run:Runnable?,strong:Boolean)=look.button(s,strong){run?.run()}.apply{
  setAutoSizeTextTypeUniformWithConfiguration(10,16,1,2)
 }
 fun toast(s:String)=Toast.makeText(host,s,Toast.LENGTH_SHORT).show()
}
