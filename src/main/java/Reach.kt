package vn.labansung

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/** Gọi điện và soạn thư từ nút trên thanh dán. Chỉ chạy khi người dùng bấm nút. */
internal object Reach{
 private fun tel(text:String)=Uri.fromParts("tel",text.filter{it.isDigit() || it=='+'},null)
 private fun go(ctx:Context,i:Intent)=runCatching{ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.isSuccess
 private fun sorry(ctx:Context,why:String)=Toast.makeText(ctx,why,Toast.LENGTH_SHORT).show()
 /** Gọi luôn. Chưa có quyền thì hỏi một lần rồi gọi. */
 fun call(ctx:Context,text:String){
  if(ctx.checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
   go(ctx,Intent(ctx,AskCall::class.java).putExtra(AskCall.NUMBER,text));return
  }
  if(!go(ctx,Intent(Intent.ACTION_CALL,tel(text))))dial(ctx,text)
 }
 /** Không được cấp quyền thì mở trang quay số có sẵn số. */
 fun dial(ctx:Context,text:String){if(!go(ctx,Intent(Intent.ACTION_DIAL,tel(text))))sorry(ctx,"Máy này không gọi điện được")}
 fun mail(ctx:Context,address:String){if(!go(ctx,Intent(Intent.ACTION_SENDTO,Uri.fromParts("mailto",address,null))))sorry(ctx,"Chưa có ứng dụng thư nào")}
}

/** Bàn phím không tự hỏi quyền được nên cần một màn hình trong suốt đứng ra hỏi. */
class AskCall:Activity(){
 override fun onCreate(b:Bundle?){super.onCreate(b);if(b==null)requestPermissions(arrayOf(Manifest.permission.CALL_PHONE),1)}
 override fun onRequestPermissionsResult(code:Int,names:Array<out String>,got:IntArray){
  val number=intent.getStringExtra(NUMBER).orEmpty()
  if(number.isNotEmpty() && names.isNotEmpty()){if(got.firstOrNull()==PackageManager.PERMISSION_GRANTED)Reach.call(this,number) else Reach.dial(this,number)}
  finish()
 }
 companion object{const val NUMBER="number"}
}
