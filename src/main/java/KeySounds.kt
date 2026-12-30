package vn.labansung
import android.content.Context
import android.media.*
import android.os.*
import kotlin.math.pow

class KeySounds(private val ctx:Context){
 /** [pick] chọn tiếng thứ mấy và cao độ cho một phím; số đếm tăng dần để các tiếng thay nhau. */
 class Kit(val name:String,val note:String,val files:IntArray,val streams:Int=4,val demo:List<String> =listOf("a"),val pick:(String,Int)->Pair<Int,Float>)
 companion object{
  private fun low(key:String)=when(key){"Space"->.79f;"⌫"->.9f;"↵"->.68f;else->1f}
  private fun plain(name:String,file:Int)=Kit(name,"",intArrayOf(file)){k,_->0 to low(k)}
  private const val WHITE="zxcvbnmasdfghjklqwertyuiop"
  private val STEPS=intArrayOf(0,2,4,5,7,9,11)
  private val BLACK=intArrayOf(61,63,66,68,70,73,75,78,80,82)
  /** Nốt của phím theo số MIDI: Z là Đô trầm, lên dần tới P theo phím trắng; hàng số là phím đen. */
  fun note(key:String):Int{
   val c=key.lowercase()
   if(c.length==1){
    val i=WHITE.indexOf(c[0]);if(i>=0)return 48+i/7*12+STEPS[i%7]
    if(c[0] in '0'..'9')return BLACK[(c[0]-'0'+9)%10]
   }
   return when(key){"Space"->36;"⌫"->41;"↵"->43;","->45;"."->47;else->40}
  }
  val kits=listOf(
   plain("Gỗ nhẹ",R.raw.key_0),plain("Cơ xanh",R.raw.key_1),plain("Trầm",R.raw.key_2),plain("Thủy tinh",R.raw.key_3),plain("Lách cách",R.raw.key_4),
   plain("Bút bi",R.raw.key_5),plain("Giọt nước",R.raw.key_6),plain("Máy chữ",R.raw.key_7),plain("Cao su",R.raw.key_8),plain("Pha lê",R.raw.key_9),
   Kit("Cạch cạch kiểu iPhone","Chữ, phím xóa và phím cách mỗi loại một tiếng",intArrayOf(R.raw.key_cach,R.raw.key_cach_xoa,R.raw.key_cach_phu),demo=listOf("a","s","⌫","Space")){k,_->
    (when(k){"⌫"->1;"Space","↵","⇧"->2;else->if(k.length>1)2 else 0}) to 1f},
   Kit("Đàn piano","Mỗi phím một nốt, hàng số là phím đen",intArrayOf(R.raw.key_dan_2,R.raw.key_dan_3,R.raw.key_dan_4,R.raw.key_dan_5,R.raw.key_dan_6),12,listOf("a","d","g","k")){k,_->
    val n=note(k);val i=((n-30)/12).coerceIn(0,4);i to 2f.pow((n-36-12*i)/12f)},
   Kit("Vịt quạc quạc","Hai con vịt thay nhau",intArrayOf(R.raw.key_vit_1,R.raw.key_vit_2),demo=listOf("a","s")){k,n->n%2 to (when(k){"Space"->.8f;"⌫"->1.22f;"↵"->.7f;else->1f+(n*5%7-3)*.025f})},
   Kit("Tiếng rắm","Năm kiểu, phím cách và Enter dài hơn",intArrayOf(R.raw.key_ram_1,R.raw.key_ram_2,R.raw.key_ram_3,R.raw.key_ram_4,R.raw.key_ram_5),demo=listOf("a","Space")){k,n->
    when(k){"Space"->3 to 1f;"↵"->4 to .9f;"⌫"->1 to 1.25f;else->n%3 to 1f+(n*5%7-3)*.03f}})
 }
 private val audio=ctx.getSystemService(AudioManager::class.java)
 private val timer=Handler(Looper.getMainLooper())
 private var pool:SoundPool?=null
 private var selected=-1
 private var sounds=IntArray(0)
 private val ready=HashSet<Int>()
 private var preview=false
 private var volume=.35f
 private var count=0
 fun prepare(sample:Boolean=false){
  val p=ctx.prefs()
  if(!sample && !p.getBoolean("keySounds",false)){close();return}
  volume=p.getInt("keyVolume",35).coerceIn(0,100)/100f
  val pick=p.getInt("keySound",0).coerceIn(kits.indices)
  if(selected==pick){if(sample){if(ready.size==sounds.size)demo() else preview=true};return}
  close();preview=sample
  val kit=kits[pick]
  val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
  val engine=SoundPool.Builder().setMaxStreams(kit.streams).setAudioAttributes(attributes).build()
  pool=engine;selected=pick
  engine.setOnLoadCompleteListener{source,id,status->
   if(source===pool && status==0){ready+=id;if(preview && ready.size==sounds.size){preview=false;demo()}}
  }
  sounds=IntArray(kit.files.size){engine.load(ctx,kit.files[it],1)}
 }
 private fun demo(){timer.removeCallbacksAndMessages(null);kits[selected].demo.forEachIndexed{i,k->if(i==0)play(k) else timer.postDelayed({play(k)},i*190L)}}
 fun play(key:String){
  if(selected<0 || volume<=0 || audio.ringerMode!=AudioManager.RINGER_MODE_NORMAL)return
  val (i,pitch)=kits[selected].pick(key,count++ and 0xffff)
  val id=sounds.getOrElse(i){0}
  if(id in ready)pool?.play(id,volume,volume,1,0,pitch.coerceIn(.5f,2f))
 }
 fun close(){timer.removeCallbacksAndMessages(null);pool?.release();pool=null;selected=-1;sounds=IntArray(0);ready.clear();preview=false}
}
