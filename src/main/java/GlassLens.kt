package vn.labansung

import android.graphics.*
import kotlin.math.*

/**
 * Mặt kính của một phím: mép vát bẻ cong nền phía sau và tách nhẹ ba màu như lăng kính,
 * viền mảnh bắt sáng ở hai góc chéo, ánh sáng gom lại ở đáy. Vẽ hết trong một lượt.
 */
@android.annotation.TargetApi(33)
internal object GlassLens {
 private const val CODE="""
 uniform shader sharp;
 uniform shader mist;
 uniform float2 center;
 uniform float2 halfSize;
 uniform float radius;
 uniform float bevel;
 uniform float strength;
 uniform float light;
 uniform float haze;
 uniform float veil;
 uniform float night;
 uniform float unit;
 half4 main(float2 p){
   float2 v=p-center;
   float2 q=abs(v)-halfSize+radius;
   float2 z=max(q,float2(0.0));
   float len=length(z);
   float d=radius-len-min(max(q.x,q.y),0.0);
   float2 side=float2(v.x<0.0?-1.0:1.0,v.y<0.0?-1.0:1.0);
   float2 n=len>0.01?side*z/len:(q.x>q.y?float2(side.x,0.0):float2(0.0,side.y));
   float s=1.0-clamp(d/bevel,0.0,1.0);
   float2 o=-n*(s*s*s*strength*bevel*1.7);
   half3 c=half3(sharp.eval(p+o*1.22).r,sharp.eval(p+o).g,sharp.eval(p+o*0.80).b);
   half3 m=mist.eval(p+o*0.5).rgb;
   half3 col=mix(c,m,half(haze*(1.0-0.55*s)));
   half lum=dot(col,half3(0.3,0.59,0.11));
   col=mix(half3(lum),col,1.16);
   float y=clamp(v.y/halfSize.y*0.5+0.5,0.0,1.0);
   float x=v.x/halfSize.x;
   half3 body=mix(half3(1.0),half3(0.035,0.045,0.085),half(night));
   col=mix(col,body,half(veil*mix(0.50-0.20*y,0.42-0.10*y,night)));
   float pool=exp(-2.4*(x-0.18)*(x-0.18))*smoothstep(0.45,1.0,y);
   float sky=1.0-smoothstep(0.0,0.52,y);
   col+=half3(half(light*(pool*mix(0.20,0.17,night)+sky*mix(0.14,0.085,night))));
   float l=dot(n,float2(-0.447,-0.894));
   col*=half(1.0-s*s*mix(0.10,0.30,night)*(0.45+0.55*max(-l,0.0)));
   float spec=pow(max(l,0.0),1.5)+0.72*pow(max(-l,0.0),2.2)+0.13;
   col+=half3(half(light*spec*s*s*s*s*0.26));
   float edge=smoothstep(0.0,0.7*unit,d)*(1.0-smoothstep(0.75*unit,1.75*unit,d));
   half3 prism=half3(0.5+0.5*cos(6.283*(l*0.55+x*0.2+float3(0.0,0.33,0.67))));
   half3 rim=mix(half3(1.0),prism,half(mix(0.26,0.34,night)));
   col=mix(col,rim,half(clamp(edge*spec*light*1.5,0.0,0.96)));
   return half4(clamp(col,half3(0.0),half3(1.0)),1.0);
 }
 """
 fun create(sharp:Shader,mist:Shader,b:RectF,r:Float,strength:Float,edge:Float,haze:Float,veil:Float,dark:Boolean,u:Float):Shader=RuntimeShader(CODE).apply{
  val small=min(b.width(),b.height())/2
  setInputShader("sharp",sharp);setInputShader("mist",mist)
  setFloatUniform("center",b.centerX(),b.centerY())
  setFloatUniform("halfSize",b.width()/2,b.height()/2)
  setFloatUniform("radius",r.coerceIn(1f,max(1f,small)))
  setFloatUniform("bevel",(small*.62f).coerceIn(1f,15*u))
  setFloatUniform("strength",strength);setFloatUniform("light",.35f+1.1f*edge)
  setFloatUniform("haze",haze.coerceIn(0f,1f));setFloatUniform("veil",veil)
  setFloatUniform("night",if(dark)1f else 0f);setFloatUniform("unit",u)
 }
}

/** Nền lụa ánh sáng của Kính lỏng: các dải lụa gối nhau, mỗi nếp sáng dần rồi gập xuống. Tính một lần rồi giữ lại. */
internal object Silk{
 private const val W=360
 private const val H=250
 /** Bốn màu góc, màu gờ sáng, màu rãnh tối. */
 private class Dye(val c:IntArray,val high:Int,val low:Int,val ridge:Float,val hollow:Float,val prism:Float)
 private val dyes=arrayOf(
  Dye(intArrayOf(0x8fc4ff,0xd9bcff,0x9ff0dd,0xffc3cf),0xffffff,0x6d86e6,.80f,.30f,.10f),
  Dye(intArrayOf(0x1b3fae,0x6a2bb0,0x0a6f83,0xb0356f),0x8fb8ff,0x05061c,.56f,.75f,.18f),
  Dye(intArrayOf(0xc9defa,0xe2d8f7,0xd2efe9,0xf8dfe2),0xffffff,0x9fb4dc,.70f,.20f,.08f),
  Dye(intArrayOf(0x2b4272,0x4e3d6e,0x2a5a62,0x6d4256),0x9db7e0,0x10131f,.42f,.55f,.10f),
  Dye(intArrayOf(0x131a29,0x1a1728,0x0c1d22,0x1f1719),0x8398ba,0x000000,.34f,.88f,.09f))
 private val kept=object:LinkedHashMap<Long,Bitmap>(8,.75f,true){override fun removeEldestEntry(e:MutableMap.MutableEntry<Long,Bitmap>)=size>6}
 @Synchronized fun get(style:Int,dark:Boolean,accent:Int?):Bitmap{
  val which=if(style==2)4 else if(style==1)(if(dark)3 else 2) else if(dark)1 else 0
  return kept.getOrPut((which.toLong() shl 33) or (if(accent==null)0L else (1L shl 32) or (accent.toLong() and 0xffffffffL))){weave(dyes[which],accent)}
 }
 private fun smooth(a:Float,b:Float,x:Float):Float{val t=((x-a)/(b-a)).coerceIn(0f,1f);return t*t*(3-2*t)}
 private fun fold(q:Float,edge:Float):Float{val t=q-floor(q);return smooth(0f,1-edge,t).pow(1.7f)*(1-smooth(1-edge,1f,t))}
 private fun weave(k:Dye,accent:Int?):Bitmap{
  fun parts(c:Int)=floatArrayOf((c shr 16 and 255)/255f,(c shr 8 and 255)/255f,(c and 255)/255f)
  val tone=accent?.let(::parts)
  fun dyed(c:Int,much:Float)=parts(c).also{p->if(tone!=null)for(i in 0..2)p[i]+=(tone[i]-p[i])*much}
  val corner=k.c.map{dyed(it,.42f)};val high=dyed(k.high,.12f);val low=dyed(k.low,.25f)
  val out=IntArray(W*H);var seed=7
  for(j in 0 until H){
   val y=j/H.toFloat()
   for(i in 0 until W){
    val x=i*1.5f/W
    val a=sin(1.9f*x+1.4f*sin(2.3f*y+.6f)+.4f)
    val b=cos(2.7f*y-1.2f*sin(1.7f*x+.5f)+1.1f)
    val wx=.5f+.5f*sin(2f*x-1.35f+.75f*b);val wy=.5f+.5f*sin(2.9f*y-1.5f+.8f*a)
    val ph=(x*.46f+y)*2.35f+.42f*a+.24f*b
    val q=ph*1.15f+.34f;val t=q-floor(q)
    val m=.5f+.5f*sin(1.6f*x+1.1f*y+.3f);val n=.5f+.5f*sin(2.6f*x-1.7f*y+2f)
    val under=k.hollow*smooth(0f,.05f,t)*exp(-6f*t)*(.4f+.6f*m)
    val ridge=(k.ridge*.95f*(fold(q,.085f)*(.45f+.55f*m)+.55f*fold(ph*1.9f+.32f*b+.1f,.07f)*n)).coerceIn(0f,1f)
    seed=seed*1103515245+12345
    // Rắc nhiễu dưới một bậc màu để dải chuyển không bị vằn.
    val grain=((seed ushr 16 and 255)/255f-.5f)/255f
    var c=0xff
    for(e in 0..2){
     var v=(corner[0][e]*(1-wx)+corner[1][e]*wx)*(1-wy)+(corner[2][e]*(1-wx)+corner[3][e]*wx)*wy
     v=v*(1-under)+low[e]*under
     val shine=(high[e]+k.prism*cos(5.5f*ph+2.1f*e)).coerceIn(0f,1f)
     v+=(shine-v)*ridge
     c=c shl 8 or ((v+grain)*255+.5f).toInt().coerceIn(0,255)
    }
    out[j*W+i]=c
   }
  }
  return Bitmap.createBitmap(out,W,H,Bitmap.Config.ARGB_8888)
 }
}
