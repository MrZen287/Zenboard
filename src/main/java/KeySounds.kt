package vn.labansung
import android.content.Context
import android.media.*

class KeySounds(private val ctx:Context){
 companion object{
  val names=listOf("Gỗ nhẹ","Cơ xanh","Trầm","Thủy tinh","Lách cách","Bút bi","Giọt nước","Máy chữ","Cao su","Pha lê")
  private val files=intArrayOf(R.raw.key_0,R.raw.key_1,R.raw.key_2,R.raw.key_3,R.raw.key_4,R.raw.key_5,R.raw.key_6,R.raw.key_7,R.raw.key_8,R.raw.key_9)
 }
 private val audio=ctx.getSystemService(AudioManager::class.java)
 private var pool:SoundPool?=null
 private var selected=-1
 private var sound=0
 private var loaded=false
 private var preview=false
 private var volume=.35f
 fun prepare(sample:Boolean=false){
  val p=ctx.prefs()
  if(!sample && !p.getBoolean("keySounds",false)){close();return}
  volume=p.getInt("keyVolume",35).coerceIn(0,100)/100f
  val pick=p.getInt("keySound",0).coerceIn(files.indices)
  if(selected==pick){if(sample){if(loaded)play("") else preview=true};return}
  close();preview=sample
  val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
  val engine=SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
  pool=engine;selected=pick
  engine.setOnLoadCompleteListener{source,id,status->
   if(source===pool && id==sound && status==0){loaded=true;if(preview)play("");preview=false}
  }
  sound=engine.load(ctx,files[pick],1)
 }
 fun play(key:String){
  if(!loaded || volume<=0 || audio.ringerMode!=AudioManager.RINGER_MODE_NORMAL)return
  val pitch=when(key){"Space"->.79f;"⌫"->.9f;"↵"->.68f;else->1f}
  pool?.play(sound,volume,volume,1,0,pitch)
 }
 fun close(){pool?.release();pool=null;selected=-1;loaded=false;preview=false}
}
