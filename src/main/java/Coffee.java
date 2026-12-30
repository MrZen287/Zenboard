package vn.labansung;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** "Mời Zen một ly cà phê": the same invitation as in DeepZalo, in this app's own clothes. */
final class Coffee {
 private static final String ACCOUNT="35333333333",OWNER="TRAN QUY TRONG",BANK="Techcombank";
 private final CoffeeHost app;
 private Coffee(CoffeeHost app){this.app=app;}

 /** The row in the settings. */
 static View row(CoffeeHost app){
  LinearLayout v=app.line(false);v.setPadding(app.d(16),app.d(12),app.d(16),app.d(12));v.setBackground(app.ripple(app.soft,16));
  ImageView cup=new ImageView(app);cup.setImageDrawable(new Cup(app));v.addView(cup,app.d(36),app.d(36));
  LinearLayout t=app.line(true);t.setPadding(app.d(14),0,app.d(8),0);t.addView(app.label("Mời Zen một ly cà phê",16,app.ink));t.addView(app.label("Tiếp thêm động lực chăm chút ứng dụng mỗi ngày",13,app.muted));app.fill(v,t);
  ImageView go=new ImageView(app);go.setImageDrawable(app.getDrawable(android.R.drawable.ic_media_next));v.addView(go,app.d(16),app.d(16));
  v.setOnClickListener(x->new Coffee(app).show());return v;
 }

 private void show(){
  Bitmap qr=art("qr.png");if(qr==null)return;
  LinearLayout body=app.line(true);app.sheet("Mời Zen một ly cà phê",body);
  LinearLayout bank=app.line(false);bank.setPadding(0,app.d(8),0,app.d(18));body.addView(bank,-1,-2);
  // Always dark on white: a scanner needs it, also at night. The file has a stray mark along its top edge.
  int in=qr.getWidth()/20;ImageView code=new ImageView(app);BitmapDrawable d=new BitmapDrawable(app.getResources(),Bitmap.createBitmap(qr,in,in,qr.getWidth()-2*in,qr.getHeight()-2*in));
  code.setImageDrawable(d);code.setBackground(app.shape(Color.WHITE,14));code.setPadding(app.d(6),app.d(6),app.d(6),app.d(6));code.setElevation(app.d(2));code.setContentDescription("Mã QR "+BANK+", "+OWNER+", "+ACCOUNT);
  int side=Math.min(app.d(168),app.getResources().getDisplayMetrics().widthPixels*2/5);bank.addView(code,side,side);
  LinearLayout facts=app.line(true);facts.setPadding(app.d(18),0,0,0);app.fill(bank,facts);
  String[][] said={{"Chủ TK",OWNER},{"Số TK",ACCOUNT},{"Ngân hàng",BANK}};
  for(int i=0;i<3;i++){
   TextView k=app.label(said[i][0],13,app.muted);if(i>0)k.setPadding(0,app.d(9),0,0);facts.addView(k);
   TextView w=app.label(said[i][1],16,app.ink);w.setSingleLine();w.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,2);w.setFontFeatureSettings("tnum");facts.addView(w,-1,app.d(24));
  }
  body.addView(app.action("Chuyển ngay",this::banks,true),-1,app.d(50));
  LinearLayout two=app.line(false);two.setPadding(0,app.d(8),0,0);body.addView(two,-1,-2);
  TextView copy=app.action("Chép STK",null,false),keep=app.action("Lưu QR",null,false);
  copy.setOnClickListener(v->{if(copy())done(copy,"Đã chép xong! Oh yeah...");});keep.setOnClickListener(v->{if(save(qr))done(keep,"Đã lưu xong! Oh yeah...");});
  two.addView(copy,new LinearLayout.LayoutParams(0,app.d(48),1));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,app.d(48),1);p.leftMargin=app.d(8);two.addView(keep,p);
  TextView thanks=app.label("Chào bạn, cảm ơn bạn đã mời Zen một ly cà phê. Mỗi ly cà phê tiếp thêm động lực để Zen chăm chút ứng dụng này mỗi ngày. Cảm ơn bạn đã đồng hành cùng dự án. Chúc bạn và gia đình một ngày bình an, nhiều niềm vui.",14,app.muted);
  thanks.setLineSpacing(app.d(3),1);thanks.setPadding(0,app.d(18),0,0);body.addView(thanks);
  TextView meet=app.label("Kết nối với Zen",17,app.ink);meet.setPadding(0,app.d(22),0,app.d(4));body.addView(meet);
  contact(body,"Zalo","zen_contact_zalo.png","https://zaloapp.com/qr/p/1pd66mb481umm",null);
  contact(body,"Group Telegram","zen_contact_telegram.png","https://t.me/ZALOMOD","tg://resolve?domain=ZALOMOD");
  contact(body,"Kết bạn với Zen","zen_contact_telegram.png","https://t.me/MrZen287","tg://resolve?domain=MrZen287");
  contact(body,"WhatsApp","zen_contact_whatsapp.webp","https://wa.me/qr/EG26VQXQKF76M1?s=v",null);
 }
 /** The button itself says it is done, then goes back to its own name. */
 private void done(TextView b,String said){
  if(b.getTag()!=null)return;
  CharSequence was=b.getText();b.setTag(said);b.setText(said);b.setTextColor(app.jade);
  b.postDelayed(()->{b.setText(was);b.setTextColor(app.ink);b.setTag(null);},1800);
 }
 private LinearLayout line(LinearLayout to,String name,Drawable icon,int size,Runnable run){
  LinearLayout v=app.line(false);v.setPadding(app.d(8),app.d(8),app.d(8),app.d(8));v.setMinimumHeight(app.d(52));v.setBackground(app.ripple(0,12));
  ImageView i=new ImageView(app);i.setImageDrawable(icon);i.setBackground(app.shape(0,8));v.addView(i,app.d(size),app.d(size));
  TextView t=app.label(name,16,app.ink);t.setPadding(app.d(14),0,0,0);app.fill(v,t);v.setOnClickListener(x->run.run());
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.leftMargin=p.rightMargin=-app.d(8);to.addView(v,p);return v;
 }
 private void contact(LinearLayout to,String name,String file,String link,String direct){
  Bitmap b=art(file);Drawable icon=b==null?null:new BitmapDrawable(app.getResources(),b);
  if(file.contains("whatsapp")&&icon!=null){GradientDrawable round=new GradientDrawable();round.setShape(GradientDrawable.OVAL);round.setColor(0xff25d366);LayerDrawable l=new LayerDrawable(new Drawable[]{round,icon});int m=app.d(3);l.setLayerInset(1,m,m,m,m);icon=l;}
  line(to,name,icon,30,()->{if((direct==null||!open(direct))&&!open(link))app.toast("Không mở được liên kết");});
 }
 /** Choose the bank to pay from; its app opens with the account number already copied. */
 private void banks(){
  LinearLayout body=app.line(true);Sheet d=app.sheet("Chuyển từ ngân hàng nào?",body);
  TextView hint=app.label("Số tài khoản của Zen được chép sẵn, bạn chỉ cần dán vào.",14,app.muted);hint.setPadding(0,0,0,app.d(8));body.addView(hint);
  try(BufferedReader in=new BufferedReader(new InputStreamReader(app.getAssets().open("coffee/banks.tsv"),StandardCharsets.UTF_8))){
   for(String s;(s=in.readLine())!=null;){
    String[] p=s.split("\t",2);if(p.length<2)continue;
    Bitmap b=art("bank-"+p[0]+".webp");RoundIcon icon=b==null?null:new RoundIcon(b);
    line(body,p[1],icon,34,()->{if(!copy()){app.toast("Không chép được số tài khoản");return;}d.drop();if(!open("https://dl.vietqr.io/pay?app="+p[0]))app.toast("Đã chép số tài khoản");});
   }
  }catch(IOException e){app.toast("Không tải được danh sách ngân hàng");}
 }
 private boolean open(String link){
  try{app.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));return true;}catch(ActivityNotFoundException|SecurityException e){return false;}
 }
 private boolean copy(){
  ClipboardManager c=app.getSystemService(ClipboardManager.class);if(c==null)return false;
  c.setPrimaryClip(ClipData.newPlainText(BANK,ACCOUNT));return true;
 }
 private boolean save(Bitmap qr){
  ContentResolver r=app.getContentResolver();ContentValues v=new ContentValues();Uri at=null;
  v.put(MediaStore.Images.Media.DISPLAY_NAME,"Zen-Techcombank-QR.png");v.put(MediaStore.Images.Media.MIME_TYPE,"image/png");v.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Zen");v.put(MediaStore.Images.Media.IS_PENDING,1);
  try{
   at=r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(at==null)throw new IOException("no place");
   try(OutputStream out=r.openOutputStream(at)){if(out==null||!qr.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("not written");}
   v.clear();v.put(MediaStore.Images.Media.IS_PENDING,0);r.update(at,v,null,null);return true;
  }catch(IOException|RuntimeException e){
   if(at!=null)try{r.delete(at,null,null);}catch(RuntimeException ignored){}
   app.toast("Không lưu được mã QR");return false;
  }
 }
 private Bitmap art(String name){try(InputStream in=app.getAssets().open("coffee/"+name)){return BitmapFactory.decodeStream(in);}catch(IOException e){return null;}}

 private static final class RoundIcon extends Drawable{
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final Bitmap b;private final Matrix m=new Matrix();
  RoundIcon(Bitmap b){this.b=b;p.setShader(new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));}
  @Override protected void onBoundsChange(Rect r){m.setRectToRect(new RectF(0,0,b.getWidth(),b.getHeight()),new RectF(r),Matrix.ScaleToFit.FILL);p.getShader().setLocalMatrix(m);}
  @Override public void draw(Canvas c){Rect r=getBounds();float k=r.width()*.24f;c.drawRoundRect(r.left,r.top,r.right,r.bottom,k,k,p);}
  @Override public void setAlpha(int a){p.setAlpha(a);}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 /** DeepZalo's steaming cup, without its glitter. */
 private static final class Cup extends Drawable{
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path steam=new Path();private final boolean dark;private final int mist;private final Runnable again=this::invalidateSelf;
  Cup(CoffeeHost app){dark=app.night;mist=app.muted;}
  @Override public void draw(Canvas c){
   Rect b=getBounds();long now=SystemClock.uptimeMillis();boolean move=android.animation.ValueAnimator.areAnimatorsEnabled();
   c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
   p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(1.2f);
   for(int i=0;i<3;i++){
    float f=move?(now+i*730L)%2600L/2600f:.42f,x=7.3f+i*3.7f,y=10-5*f;
    p.setColor(mist);p.setAlpha(Math.round(190*(float)Math.sin(Math.PI*f)));steam.rewind();steam.moveTo(x,y+2);steam.cubicTo(x-2,y,x+2,y-1.5f,x,y-3.5f);c.drawPath(steam,p);
   }
   int china=dark?0xffe0b98f:0xff9a6845;
   p.setColor(china);p.setStrokeWidth(1.7f);c.drawOval(15.5f,12,22,18,p);p.setStyle(Paint.Style.FILL);c.drawRoundRect(4,11.5f,18,21,3,3,p);
   p.setColor(dark?0xff6b4630:0xff5c3d2a);c.drawOval(5.2f,11.3f,16.8f,14.5f,p);p.setColor(china);c.drawRoundRect(2.8f,21.5f,20,22.8f,.65f,.65f,p);
   c.restore();if(move&&isVisible()&&getCallback() instanceof View&&((View)getCallback()).isShown())scheduleSelf(again,now+33);
  }
  @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
