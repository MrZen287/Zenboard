package vn.labansung

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class UpdateCheck(private val host:Activity){
 private val repo="https://github.com/MrZen287/Zenboard/releases"
 private var running=false
 private data class Result(val text:String,val url:String?=null,val label:String="Tải APK")
 private fun fetch(local:String):Result{
  val c=URL("https://api.github.com/repos/MrZen287/Zenboard/releases/latest").openConnection() as HttpsURLConnection
  try{
   c.instanceFollowRedirects=false;c.connectTimeout=6500;c.readTimeout=8000;c.useCaches=false
   c.setRequestProperty("Accept","application/vnd.github+json")
   c.setRequestProperty("User-Agent","Zenboard-Update")
   when(c.responseCode){
    200->Unit
    403,429->return Result("GitHub đang giới hạn lượt kiểm tra. Thử lại sau.","$repo/latest","Xem GitHub")
    else->error("HTTP")
   }
   val body=c.inputStream.bufferedReader().use{r->
    val out=StringBuilder();val buf=CharArray(4096)
    while(true){val n=r.read(buf);if(n<0)break;require(out.length+n<=524288);out.append(buf,0,n)}
    out.toString()
   }
   val data=JSONObject(body)
   require(!data.optBoolean("draft") && !data.optBoolean("prerelease"))
   val tag=data.getString("tag_name")
   val order=ReleaseVersion.compare(tag,local)
   if(order<=0)return Result(if(order==0)"Bạn đang dùng bản mới nhất ($local)." else "Bản trên máy ($local) mới hơn bản công khai ($tag).")
   val files=data.optJSONArray("assets")
   val prefix="$repo/download/$tag/"
   for(i in 0 until (files?.length()?:0)){
    val url=files!!.getJSONObject(i).optString("browser_download_url")
    val file=url.removePrefix(prefix)
    if(url.startsWith(prefix) && file.matches(Regex("""Zenboard-[a-zA-Z0-9._-]+\.apk""")) &&
       listOf("debug","test","trial","preview","dynamic").none{file.contains(it,true)})
     return Result("Đã có $tag. Máy đang dùng $local. Trình duyệt sẽ tải tệp cài đặt từ GitHub.",url)
   }
   return Result("Đã có $tag. Mở trang phát hành để chọn tệp phù hợp.","$repo/tag/$tag","Xem bản mới")
  }finally{c.disconnect()}
 }
 fun check(local:String){
  if(running)return
  running=true
  Toast.makeText(host,"Đang kiểm tra trên GitHub…",Toast.LENGTH_SHORT).show()
  Thread({
   val r=runCatching{fetch(local)}.getOrElse{Result("Không kiểm tra được. Hãy thử lại khi có mạng.","$repo/latest","Xem GitHub")}
   host.runOnUiThread{
    running=false
    if(host.isFinishing || host.isDestroyed)return@runOnUiThread
    val dialog=Sheet(Look(host),"Cập nhật Zenboard",r.text)
    r.url?.let{url->dialog.button(r.label,true){
     runCatching{host.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{Toast.makeText(host,"Không mở được trình duyệt",Toast.LENGTH_SHORT).show()}
     true
    }}
    dialog.button("Đóng").show()
   }
  },"ZenboardUpdate").start()
 }
}
