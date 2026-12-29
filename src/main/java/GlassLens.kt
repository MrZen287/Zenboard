package vn.labansung

import android.graphics.*

@android.annotation.TargetApi(33)
internal object GlassLens {
 // Signed distance to a rounded rectangle. Distortion falls off toward the flat centre.
 private const val CODE="""
 uniform shader paper;
 uniform float2 center;
 uniform float2 halfSize;
 uniform float radius;
 uniform float strength;
 uniform float light;
 half4 main(float2 p){
   float2 v=p-center;
   float2 q=abs(v)-halfSize+radius;
   float2 z=max(q,float2(0.0));
   float inside=radius-length(z)-min(max(q.x,q.y),0.0);
   float edge=1.0-smoothstep(0.0,max(1.0,radius*0.92),max(inside,0.0));
   float2 normal=sign(v)*z/max(length(z),0.01);
   float2 uv=p+normal*(strength*radius*0.54*edge*edge);
   half4 col=paper.eval(uv);
   float glint=pow(abs(dot(normal,float2(-0.52,-0.85))),5.0);
   float lum=light*edge*(0.08+0.44*glint);
   return half4(mix(col.rgb,half3(1.0),half(lum)),1.0);
 }
 """
 fun create(source:Shader,b:RectF,r:Float,strength:Float,edge:Float,dark:Boolean):Shader=RuntimeShader(CODE).apply{
  setInputShader("paper",source)
  setFloatUniform("center",b.centerX(),b.centerY())
  setFloatUniform("halfSize",b.width()/2,b.height()/2)
  setFloatUniform("radius",r.coerceIn(1f,maxOf(1f,minOf(b.width(),b.height())/2)))
  setFloatUniform("strength",strength)
  setFloatUniform("light",edge*if(dark).7f else 1f)
 }
}
