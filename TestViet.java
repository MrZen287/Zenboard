import vn.labansung.*;
import java.nio.file.*;
import java.util.*;
import java.text.Normalizer;
class TestViet {
 static int n,fail;
 static void checkPolicy(boolean ok,String label){n++;if(!ok){fail++;System.out.println("BAD "+label);}}
 static void test(Options o,String cases){
  for(String pair:cases.split(" ")){
   String[] a=pair.split("=");
   String got=Viet.INSTANCE.render(a[0],o);
   n++;
   if(!got.equals(a[1])){System.out.println(pair+" got "+got);fail++;}
  }
 }
 static Collection<String> all(Map<Character,String> m){return m.values();}
 static String join(List<String> more){return more==null?"":" "+String.join(" ",more);}
 /** Gõ lần lượt [keys], dấu < là phím xóa. Mỗi lần xóa phải bớt đúng một chữ đang thấy. */
 static String typed(Lexicon l,String keys,boolean vni){
  var o=new Options(0,false,false,false,false,true,vni);String raw="",shown="";boolean literal=false;
  for(char c:keys.toCharArray()){
   if(c=='<'){
    String rest=shown.isEmpty()?"":shown.substring(0,shown.length()-1);
    var x=l.erase(raw,shown,o,"",true);raw=x.getFirst();literal=x.getSecond();shown=raw.isEmpty()?"":literal?raw:l.show(raw,o,"",true);
    n++;if(!shown.equals(rest)){fail++;System.out.println("erase "+keys+": "+shown+" want "+rest);}
   }else{
    String resume=literal?l.resumePartial(shown,c,o,"",true):null;
    if(resume!=null){raw=resume;literal=false;}else raw+=c;
    shown=literal?raw:l.show(raw,o,"",true);
   }
  }
  return shown;
 }
 /** Vuốt từ gốc qua các điểm {ngang, lên, mili giây} tính bằng dp, trả về cú vuốt lúc nhấc tay. */
 static Flick swipe(int[] turns,float[]... path){
  var f=new Flick(2.75f);f.start(500,900,1000);
  for(float[] a:path){int c=f.move(500+a[0]*2.75f,900-a[1]*2.75f,1000+(long)a[2]);if(c>0)turns[0]++;if(c<0)turns[1]++;}
  return f;
 }
 /** Kéo cỡ bàn phím: dừng đúng giới hạn, lưu rồi đọc lại không đổi, bản lưu hỏng thì bỏ qua. */
 static void sizes(){
  var z=Sizes.INSTANCE;var random=new Random(7);
  for(float gap:new float[]{1f,.55f,1.45f})for(int round=0;round<2000;round++){
   int[] e=z.start(true,0,gap);
   n++;if(!z.fits(e))fail++;
   for(int step=0;step<6;step++){
    var which=List.of(List.of(0),List.of(1),List.of(2),List.of(3),List.of(0,1),List.of(2,3)).get(random.nextInt(6));
    int by=random.nextInt(20001)-10000;int[] next=z.move(e,which,by);
    n++;if(!z.fits(next) || Math.abs(next[which.get(0)]-e[which.get(0)])>Math.abs(by))fail++;
    // Các mép không kéo thì đứng yên.
    for(int i=0;i<4;i++)if(!which.contains(i) && next[i]!=e[i])fail++;
    n++;if(!Arrays.equals(z.edges(z.pack(next),true),next))fail++;
    e=next;
   }
  }
  n++;if(!Arrays.equals(z.move(new int[]{0,10000},List.of(0),99999),new int[]{4500,10000}))fail++;
  n++;if(!Arrays.equals(z.start(false,20,1f),new int[]{2000,10000}) || !Arrays.equals(z.start(false,-22,1f),new int[]{0,7800}))fail++;
  n++;if(z.edges("1,2",false)!=null || z.edges("a,b",false)!=null || z.edges(null,true)!=null || z.edges("0,10000",true)!=null)fail++;
  n++;if(z.highest(850)!=119 || z.highest(100)!=30 || !z.screen(true,false,400).equals("Side") || !z.screen(true,true,400).equals("Float"))fail++;
 }
 static void flicks(){
  int[] t=new int[2];
  checkPolicy(swipe(t,new float[]{0,8,60},new float[]{1,16,120},new float[]{1,26,200}).picks() && t[0]==1 && t[1]==0,"flick slow past the line");
  checkPolicy(!swipe(new int[2],new float[]{0,8,100},new float[]{0,15,300}).picks(),"flick short and slow is a tap");
  checkPolicy(swipe(new int[2],new float[]{0,6,10},new float[]{0,14,22}).picks(),"flick short but quick");
  checkPolicy(swipe(new int[2],new float[]{0,1,600},new float[]{0,7,612},new float[]{0,15,624}).picks(),"flick quick after a long hold");
  checkPolicy(swipe(new int[2],new float[]{0,60,30}).picks(),"flick in a single event");
  checkPolicy(swipe(new int[2],new float[]{0,60,150}).picks(),"flick in a single late event");
  t=new int[2];
  checkPolicy(swipe(t,new float[]{0,24,80},new float[]{0,17,120},new float[]{0,22,160},new float[]{0,16,200}).picks() && t[0]==1 && t[1]==0,"flick does not flutter at the line");
  t=new int[2];
  checkPolicy(!swipe(t,new float[]{0,30,80},new float[]{0,10,300},new float[]{0,3,400}).picks() && t[1]==1,"flick pulled back cancels");
  checkPolicy(!swipe(new int[2],new float[]{12,2,40},new float[]{40,9,90},new float[]{80,20,160}).picks(),"sideways is not a flick");
  checkPolicy(swipe(new int[2],new float[]{3,9,50},new float[]{18,22,90},new float[]{30,30,120}).picks(),"flick may lean");
  var s=new Spring(0f);for(int i=0;i<240;i++)s.bounce(1f,30f,.5f,1/120f,.002f);
  var a=new Spring(0f);var b=new Spring(0f);for(int i=0;i<12;i++)a.bounce(1f,30f,.5f,1/120f,1e-6f);for(int i=0;i<6;i++)b.bounce(1f,30f,.5f,1/60f,1e-6f);
  checkPolicy(s.getX()==1f && s.getV()==0f,"spring rests");
  checkPolicy(Math.abs(a.getX()-b.getX())<.001,"spring ignores the frame rate");
 }
 static Ask ask(String raw,String shown,WordModel m,boolean bar,String... before){
  var c=List.of(before);String p=c.isEmpty()?"":c.get(c.size()-1),b=c.size()>1?c.get(c.size()-2):"";
  return new Ask(raw,shown,p,b,c,new Options(),false,false,true,raw.isEmpty(),false,"",true,true,bar,false,false,m);
 }
 static void suggests(Lexicon lex,WordModel model)throws Exception{
  Own none=new Own(){
   public String fix(String w,boolean sure){return null;}
   public String expand(String l){return null;}
   public boolean kept(String w){return false;}
   public boolean uses(String a,String b){return false;}
   public <T> T guess(WordModel m,boolean own,String kind,kotlin.jvm.functions.Function1<? super String,Boolean> trust,kotlin.jvm.functions.Function1<? super Guess,? extends T> f){return f.invoke(new Guess(m,null,"",trust));}
  };
  var english=new English(Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  var s=new Suggest(lex,english,none);
  var br=BerryRules.INSTANCE;
  checkPolicy(br.swipe(-80,4)==BerryRules.Swipe.DELETE,"swipe left");
  checkPolicy(br.swipe(60,-9)==BerryRules.Swipe.RESTORE,"swipe right");
  checkPolicy(br.swipe(9,52)==BerryRules.Swipe.SYMBOLS,"swipe down");
  checkPolicy(br.swipe(4,-81)==BerryRules.Swipe.TAP,"up reserved for flick");
  checkPolicy(br.swipe(-58,52)==BerryRules.Swipe.TAP,"diagonal");
  checkPolicy(br.swipe(20,0)==BerryRules.Swipe.TAP,"normal tap drift");
  kotlin.jvm.functions.Function0<java.time.LocalDateTime> now=()->java.time.LocalDateTime.of(2026,2,3,7,5);
  checkPolicy("03/02/2026".equals(br.expand("Ngdd","Ngđ",Map.of(),true,now,()->"test")),"date");
  checkPolicy("07:05".equals(br.expand("thgdd","thgđ",Map.of(),true,now,()->"test")),"time");
  checkPolicy("test".equals(br.expand("phbanr","phbanr",Map.of(),true,now,()->"test")),"Telex version");
  checkPolicy(br.expand("ngdd","ngđ",Map.of("ngđ","custom"),true,now,()->"test")==null,"shown override");
  checkPolicy(br.expand("ngdd","ngđ",Map.of("ngdd","custom"),true,now,()->"test")==null,"raw override");
  checkPolicy(br.expand("ngdd","ngđ",Map.of(),false,now,()->"test")==null,"restricted");
  checkPolicy(BerryRules.DURATION_MS==340 && BerryRules.RISE_DP==64f && br.active(339999999L) && !br.active(340000000L),"flight duration");
  for(float speed:new float[]{-.4f,0f,.2f,.35f,1.7f}){
   float boost=br.boost(speed);
   checkPolicy(br.progress(.01f,boost)>.012f && br.progress(0f,boost)==0 && br.progress(1f,boost)==1,"no pause");
   for(int hz:new int[]{60,90,120}){
    float prev=0f,opacity=.8f;
    for(int frame=1;frame<=Math.ceil(hz*.34);frame++){
     float t=Math.min(1f,frame*1000f/(hz*BerryRules.DURATION_MS)), q=br.progress(t,boost),alpha=br.flightAlpha(.8f,t);
     checkPolicy(q>=prev && q<=1f && alpha<=opacity && alpha>=0f && br.scale(q)>=.90f && br.scale(q)<=br.scale(prev),"flight "+hz);
     prev=q;opacity=alpha;
    }
    checkPolicy(opacity==0 && br.flightAlpha(.8f,0f)==.8f && br.flightAlpha(.8f,.99f)<.001f,"fade to zero");
    for(float density:new float[]{1f,2f,2.625f,3.5f})
     checkPolicy(br.flightY(430f,density,prev)==430f-64f*density,"64dp");
   }
  }
  checkPolicy(ask("kh","kh",model,false).equals(ask("kh","kh",model,false)),"same question is equal");
  var t=s.run(ask("kh","kh",model,false,"tôi"));
  checkPolicy("không".equals(t.getTips().get('o')) && t.getWords().isEmpty(),"suggest kh "+t.getTips());
  checkPolicy("ơn".equals(s.run(ask("","",model,false,"cảm")).getTips().get('o')),"suggest next word");
  var typo=s.run(ask("ddwocj","đươc",model,true));
  checkPolicy("được".equals(typo.getCorrection()) && typo.getWords().get(1).getSecond(),"suggest fix "+typo.getCorrection());
  checkPolicy(new Suggest(lex,english,none).run(new Ask("kh","kh","","",List.of(),new Options(),false,false,false,false,false,"",true,true,true,false,false,model)).getTips().isEmpty(),"no suggestions in closed fields");
  checkPolicy(s.run(ask("kh","kh",null,true)).getTips().isEmpty(),"model still loading");
  // Hỏi từ nhiều luồng phải ra đúng như hỏi lần lượt.
  String[] keys={"kh","ngu","dduowc","vietj","khogn","hel","th","xinchaof","bkr","tooi"};
  var want=new ArrayList<String>();for(String k:keys)want.add(tell(s.run(ask(k,lex.show(k,new Options(),"",true),model,true,"tôi"))));
  var bad=new java.util.concurrent.atomic.AtomicInteger();var all=new ArrayList<Thread>();
  for(int w=0;w<4;w++){int from=w;var h=new Thread(()->{try{for(int i=0;i<60;i++){int j=(i+from*3)%keys.length;if(!want.get(j).equals(tell(s.run(ask(keys[j],lex.show(keys[j],new Options(),"",true),model,true,"tôi")))))bad.incrementAndGet();}}catch(Throwable e){e.printStackTrace();bad.incrementAndGet();}});all.add(h);h.start();}
  for(var h:all)h.join();
  checkPolicy(bad.get()==0,"suggest from several threads: "+bad.get());
  aims(lex,model,s);
  var h=new Habits();h.learn(List.of("đi"),"nhậu","c");h.keep("canva");h.correct("tiegn","tiếng");h.correct("tiegn","tiếng");h.correct("hoom","hôm");
  var copy=h.copy();String was=h.encode();h.learn("đi","chơi");
  checkPolicy(copy.encode().equals(was) && !h.encode().equals(was),"copy is not touched by later words");
  var q=h.quick();
  checkPolicy(q.kept("Canva") && !q.kept("đi") && "tiếng".equals(q.fix("tiegn",true)) && q.fix("hoom",true)==null && "hôm".equals(q.fix("hoom",false)),"quick lookups");
 }
 /** Chạm vào tâm các phím của [keys], riêng phím thứ [at] lệch về phía phím [toward] một đoạn [way] (0 là đúng tâm, 1 là tâm phím kia). */
 static Touches taps(String keys,int at,char toward,float way){
  var t=Touches.Companion.getNONE();
  for(int i=0;i<keys.length();i++){
   float[] p=spot(keys.charAt(i));if(i==at){float[] q=spot(toward);p=new float[]{p[0]+(q[0]-p[0])*way,p[1]+(q[1]-p[1])*way};}
   var fit=new float[26];for(char c='a';c<='z';c++){float[] q=spot(c);fit[c-'a']=Touches.Companion.fit(p[0]-q[0],p[1]-q[1],Touches.SPREAD);}
   t=t.follow(keys.substring(0,i+1),fit);
  }
  return t;
 }
 static float[] spot(char c){String[] rows={"qwertyuiop","asdfghjkl","zxcvbnm"};float[] shift={0,.5f,1.5f};
  for(int r=0;r<3;r++){int i=rows[r].indexOf(c);if(i>=0)return new float[]{(i+shift[r])*39.7f,r*56f};}
  throw new IllegalArgumentException(""+c);}
 static void aims(Lexicon lex,WordModel model,Suggest s){
  var sp=new Speller(model);
  checkPolicy(sp.getTelex().forRaw("khoon")!=null,"Telex prior");
  class Q{String at(String raw,Touches t,String... before){
   var a=ask(raw,lex.show(raw,new Options(),"",true),model,false,before);
   return s.repaired(new Ask(a.getRaw(),a.getShown(),a.getPrevious(),a.getBefore(),a.getContext(),a.getOptions(),false,false,true,false,false,"",true,true,false,false,false,model,t,sp));}}
  var q=new Q();
  for(String pair:"trogn=trong nhuwgn=nhưng nhuwxgn=những xni=xin khoogn=không password=null office=null iphone=null zalo=null".split(" ")){
   var p=pair.split("=");var got=q.at(p[0],taps(p[0],-1,'a',0));
   checkPolicy(String.valueOf(got).equals(p[1]),"center taps "+pair+" got "+got);
  }
  // Chữ v chạm sát b: "vạn" sau "cảm ơn các" là "bạn". Chạm giữa phím v thì giữ nguyên.
  checkPolicy("bạn".equals(q.at("vanj",taps("vanj",0,'b',.48f),"ơn","các")),"touch near b "+q.at("vanj",taps("vanj",0,'b',.48f),"ơn","các"));
  checkPolicy(q.at("vanj",taps("vanj",0,'b',0),"ơn","các")==null,"touch at the middle of v");
  checkPolicy("không".equals(q.at("khoonh",taps("khoonh",5,'g',.45f),"tôi")),"touch khoonh");
  checkPolicy(q.at("khoong",taps("khoong",0,'k',0),"tôi")==null,"right word stays");
  checkPolicy(q.at("ko",taps("ko",0,'k',0),"tôi")==null && q.at("hello",taps("hello",0,'h',0),"tôi")==null,"short forms and English stay");
  var t=taps("khoong",0,'k',0);
  checkPolicy(t.covers("khoong") && t.follow("khoo",null).covers("khoo") && !t.follow("khoongs",null).covers("khoongs") && !t.follow("",null).covers(""),"touches follow the keys");
  checkPolicy(!t.follow("khac",null).follow("khacs",new float[26]).covers("khacs"),"touches give up after a rewrite");
  checkPolicy(t.equals(t.follow("khoong",null)) && !t.equals(taps("khoong",0,'k',0)),"touches compare by tap");
  // Từ gợi ý nằm trên phím Telex phải bấm tiếp.
  var g=new Guess(model,null,"",w->true);
  var to=g.next(List.of(),"to",8,"to");
  checkPolicy("tôi".equals(to.get('o')) && "tới".equals(to.get('w')),"suggest by Telex key "+to);
  checkPolicy(g.next(List.of(),"toi",8,"toi").containsKey('s'),"tone keys carry words "+g.next(List.of(),"toi",8,"toi"));
  checkPolicy("được".equals(g.next(List.of("tôi"),"duo",8,"duo").get('c')),"plain typing still finds được "+g.next(List.of("tôi"),"duo",8,"duo"));
  var v=sp.getPlain().forRaw("khon");
  checkPolicy(v!=null && v.invoke('g')>v.invoke('h'),"VNI key guess");
  aimsMore(lex,model,s,sp);
 }
 /** Gõ [meant] nhưng phím thứ i bị chạm lệch về phía phím [toward].charAt(i) một đoạn [way] (dấu cách là chạm đúng tâm). */
 static Touches slips(String meant,String toward,float way){
  var t=Touches.Companion.getNONE();var raw=new StringBuilder();
  for(int i=0;i<meant.length();i++){
   float[] p=spot(meant.charAt(i));char to=toward.charAt(i);
   if(to!=' '){float[] q=spot(to);p=new float[]{p[0]+(q[0]-p[0])*way,p[1]+(q[1]-p[1])*way};}
   raw.append(way>.5f && to!=' '?to:meant.charAt(i));
   var fit=new float[26];for(char c='a';c<='z';c++){float[] q=spot(c);fit[c-'a']=Touches.Companion.fit(p[0]-q[0],p[1]-q[1],Touches.SPREAD);}
   t=t.follow(raw.toString(),fit);
  }
  return t;
 }
 /** Đọc chỗ chạm khi bấm cách (đo bằng cách gõ lại văn bản để riêng với tay lệch 1,3 và 1,75 mm). */
 static void aimsMore(Lexicon lex,WordModel model,Suggest s,Speller sp){
  class R{String read(String raw,Touches t,String... before){
   var a=ask(raw,lex.show(raw,new Options(),"",true),model,false,before);
   return s.repaired(new Ask(a.getRaw(),a.getShown(),a.getPrevious(),a.getBefore(),a.getContext(),a.getOptions(),false,false,true,false,false,"",true,true,false,false,false,model,t,sp));}}
  var r=new R();
  // Hai phím liền nhau cùng lệch sang phím bên cạnh: "tganhs" sau "mấy" là "tháng".
  String got=r.read("tganhs",slips("thangs"," g  h ",.55f),"mấy");
  checkPolicy("tháng".equals(got),"two slips in a long word "+got);
  got=r.read("ddabh",slips("ddang","   bh",.55f),"tôi");
  checkPolicy("đang".equals(got),"two slips ddabh "+got);
  // Chữ lóng ngắn gõ đúng tâm phím thì giữ nguyên.
  for(String w:new String[]{"haiz","dm","bs","sp","ew"}){got=r.read(w,slips(w,"     ".substring(0,w.length()),0f),"ok");checkPolicy(got==null,"short odd word stays "+w+" "+got);}
  // Chữ có thật, mọi lần chạm gần giữa phím: không đổi dù chữ khác hợp ngữ cảnh hơn.
  got=r.read("vanj",slips("vanj","b   ",.2f),"ơn","các");
  checkPolicy(got==null,"near the middle of v keeps vạn "+got);
 }
 static String tell(Tips t){return t.getTips()+" "+t.getLonger()+" "+t.getCorrection()+" "+t.getWords();}
 static List<String> benchWords(String s){
  s=Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFC);
  s=s.replaceAll("[^\\p{L}\\p{Nd}]+"," ").trim();
  return s.isEmpty()?List.of():List.of(s.split(" "));
 }
 static class BenchCount{
  int n,top1,top3,cn,c1,c3;double mrr,cmrr;
 }
 static void benchAdd(List<String> pred,String want,BenchCount c,boolean complete){
  int at=pred.indexOf(want);
  if(complete){c.cn++;if(at==0)c.c1++;if(at>=0)c.c3++;if(at>=0)c.cmrr+=1.0/(at+1);}
  else{c.n++;if(at==0)c.top1++;if(at>=0)c.top3++;if(at>=0)c.mrr+=1.0/(at+1);}
 }
 static void benchShow(String name,BenchCount c){
 if(c.n==0)return;
  System.out.printf(Locale.ROOT,"  %-8s next: Top1 %5.1f%%  Top3 %5.1f%%  MRR %.3f  (n=%d) | complete: Top1 %5.1f%%  Top3 %5.1f%%  (n=%d)%n",
   name,100.0*c.top1/c.n,100.0*c.top3/c.n,c.mrr/c.n,c.n,100.0*c.c1/Math.max(1,c.cn),100.0*c.c3/Math.max(1,c.cn),c.cn);
 }
 /** Đo gợi ý từ tiếp theo và hoàn thành từ trên tập câu viết tay, không dùng dữ liệu cá nhân. */
 static void bench()throws Exception{
  var model=new WordModel(name->{
   try{return Files.newInputStream(Path.of("src/main/assets",name));}
   catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
  });
  var guess=new Guess(model,null,"",w->true);
  var cats=new LinkedHashMap<String,BenchCount>();var all=new BenchCount();int sentences=0;
  var vocab=new LinkedHashSet<String>();
  for(String line:Files.readAllLines(Path.of("too/bench/du-lieu.txt"))){
   if(line.isBlank()||line.startsWith("#"))continue;
   String[] parts=line.split("\t",2);if(parts.length<2)continue;
   var t=benchWords(parts[1]);if(t.size()<2)continue;sentences++;
   vocab.addAll(t);
   var c=cats.computeIfAbsent(parts[0],k->new BenchCount());
   for(int i=1;i<t.size();i++){
    var ctx=t.subList(Math.max(0,i-3),i);String want=t.get(i);
    var pred=guess.rank(ctx,"",3);
    benchAdd(pred,want,c,false);benchAdd(pred,want,all,false);
    if(want.length()>=2 && want.chars().allMatch(Character::isLetter)){
     String prefix=want.substring(0,Math.max(1,want.length()/2));
     pred=guess.rank(ctx,prefix,3);
     benchAdd(pred,want,c,true);benchAdd(pred,want,all,true);
    }
   }
  }
  System.out.printf(Locale.ROOT,"BENCH-CAU sentences=%d next_words=%d completions=%d%n",sentences,all.n,all.cn);
  benchShow("TOTAL",all);for(var e:cats.entrySet())benchShow(e.getKey(),e.getValue());
  // Mô phỏng đúng thứ tự ưu tiên của Board.fixed(): gõ tắt, bảng lỗi, rồi rà lỗi theo ngữ cảnh.
  var lex=new Lexicon(Files.readAllLines(Path.of("src/main/assets/am-tiet.txt")),Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  var english=new English(Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  Own none=new Own(){
   public String fix(String w,boolean sure){return null;}
   public String expand(String l){return null;}
   public boolean kept(String w){return false;}
   public boolean uses(String a,String b){return false;}
   public <T> T guess(WordModel m,boolean own,String kind,kotlin.jvm.functions.Function1<? super String,Boolean> trust,kotlin.jvm.functions.Function1<? super Guess,? extends T> f){return f.invoke(new Guess(m,null,"",trust));}
  };
  var sug=new Suggest(lex,english,none);
  java.util.function.Function<String,String[]> shortcuts=s->{
   for(String kv:new String[]{"ko=không","dc=được","đc=được","ntn=như thế nào"}){var z=kv.split("=",2);if(s.equals(z[0]))return new String[]{s,z[1]};}
   return null;
  };
  int known=0,falseFix=0;
  for(String w:vocab){
   if(w.length()<2 || !lex.known(w))continue;known++;
   var fixed=simFixed(w,w,lex,sug,model,shortcuts,"");
   if(!fixed.equalsIgnoreCase(w)){falseFix++;if(falseFix<=8)System.out.println("UNWANTED "+w+" => "+fixed);}
  }
  int typos=0,typoOk=0;
  for(var e:Fixes.INSTANCE.getWords().entrySet()){
   String raw=e.getKey(),want=e.getValue();
   String shown=lex.show(raw,new Options(),"",true);
   if(shown.equalsIgnoreCase(want))continue; // Telex đã xử lý, không phải ca tự sửa
   typos++;String fixed=simFixed(raw,shown,lex,sug,model,shortcuts,"");
   if(want.equalsIgnoreCase(fixed))typoOk++;
   else if(typos-typoOk<=6)System.out.println("MISS-FIX "+raw+" shown="+shown+" got="+fixed+" want="+want);
  }
  System.out.printf(Locale.ROOT,"BENCH-FIX dictionary_words=%d changed=%d (%.2f%% clean) remaining_known_typos=%d corrected=%d (%.1f%% recall)%n",
   known,falseFix,known==0?0:100.0*(known-falseFix)/known,typos,typoOk,typos==0?0:100.0*typoOk/typos);
 }
 static String simFixed(String raw,String shown,Lexicon lex,Suggest sug,WordModel model,java.util.function.Function<String,String[]> shortcuts,String prev){
  var hit=shortcuts.apply(raw.toLowerCase());if(hit!=null)return hit[1];
  var fix=Fixes.INSTANCE.getWords().get(shown.toLowerCase());
  if(fix!=null)return Viet.INSTANCE.format(raw,fix);
  if(InputPolicy.INSTANCE.protectedName(raw,prev))return shown;
  var a=ask(raw,shown,model,true,prev.isEmpty()?new String[0]:new String[]{prev});
  var rep=sug.repaired(a);return rep==null?shown:rep;
 }
 /** Nhãn các gợi ý, cách nhau dấu phẩy, "-" là không có. */
 static String tips(String text,Address.Field f,List<String> known,List<String> often){
  var s=new StringBuilder();
  for(var t:Address.INSTANCE.find(text,f,known,often)){if(s.length()>0)s.append(',');s.append(t.getLabel());}
  return s.length()==0?"-":s.toString();
 }
 static void same(String label,Object got,Object want){n++;if(!Objects.equals(got,want)){fail++;System.out.println("address "+label+" -> "+got+" want "+want);}}
 static void addresses()throws Exception{
  var E=Address.Field.EMAIL;var W=Address.Field.WEB;var T=Address.Field.TEXT;var none=List.<String>of();
  String at="@gmail.com,@yahoo.com,@outlook.com,@icloud.com,@hotmail.com,@yahoo.com.vn",all=at.replace("@",""),web=".com,.vn,.com.vn,.net,.org,.edu.vn",office=".com,.vn,.com.vn,.edu.vn";
  for(String[] t:new String[][]{{"z",at},{"demo12",at},{"mau.a+b",at},{"",  "-"},{" ","-"},{"mau@",all},{"mau@g","gmail.com"},{"mau@G","gmail.com"},{"mau@gmail",".com"},{"mau@gmail.",  "com"},{"mau@gmail.com","-"},{"mau@yahoo.com",".vn"},{"mau@yahoo.com.","vn"},
    {"mau@yahoo.com.vn","-"},{"mau@congty",office},{"mau@congty.c",".com,.com.vn"},{"mau@congty.com","-"},{"mau@congty.vn","-"},{"mau@congty.com.","vn"},{"a@b@","-"},{"a@b@gmail","-"},{"@","-"},{"é","-"},{"-","-"},{"mau@ab..c","-"},{"a@x.com, mau@g","gmail.com"},{"zen gmail@y","yahoo.com,yahoo.com.vn"},{"a@x.com ","-"}})
   same("E "+t[0],tips(t[0],E,none,none),t[1]);
  for(String[] t:new String[][]{{"z","-"},{"ze",web},{"zenboard",web},{"abc.c",".com,.com.vn"},{"abc.com.","vn"},{"abc.com",".vn"},{"abc.com.v",".com.vn"},{"abc.com.vn","-"},{"abc.vn","-"},{"abc.e",".edu.vn"},{"http://abc",web},{"https://www.abc",web},{"www.abc",web},{"HTTPS://abc.c",".com,.com.vn"},
    {"www","-"},{"www.","-"},{"http","-"},{"https:","-"},{"https://","-"},{"abc/","-"},{"abc.com/c","-"},{"abc?q","-"},{"abc#c","-"},{"cách nấu phở","-"},{"gia vang","-"},{"abc.c ","-"},{"tiếng","-"},{"192.168.1.1","-"},{"192","-"},{"docs.google.c",".com,.com.vn"},{"abc.com.c","-"},{"-a","-"},{"a..c","-"}})
   same("W "+t[0],tips(t[0],W,none,none),t[1]);
  for(String[] t:new String[][]{{"demo12@",all},{"gửi demo12@g","gmail.com"},{"@ten","-"},{"chào @g","-"},{"@","-"},{"Thúy@g","-"},{"www.abc",web},{"xem www.abc.c",".com,.com.vn"},{"https://abc",web},{"shopee.v",".vn"},{"Shopee.V",".vn"},{"abc.co",".com,.com.vn"},{"abc.com",".vn"},{"vào shopee.v",".vn"},
    {"xong.","-"},{"Xong. ","-"},{"1.500","-"},{"1.5","-"},{"giá 1.500.000","-"},{"xong","-"},{"demo12","-"},{"v.v","-"},{"v.v.","-"},{"abc.com.","-"},{"xong.t","-"},{"đi.v","-"},{"...","-"},{"12.c","-"},{"tôi đi học","-"},{"a@b@g","-"},{"(mau@g","gmail.com"},{"","-"}})
   same("T "+t[0],tips(t[0],T,none,none),t[1]);
  // Chỉ nối phần còn thiếu: chữ đã gõ cộng phần chèn phải ra địa chỉ trọn vẹn.
  for(String[] t:new String[][]{{"mau@g","mau@gmail.com"},{"mau@yahoo.com","mau@yahoo.com.vn"},{"mau","mau@gmail.com"}})same("add "+t[0],t[0]+Address.INSTANCE.find(t[0],E).get(0).getAdd(),t[1]);
  same("add web","abc.com."+Address.INSTANCE.find("abc.com.",W).get(0).getAdd(),"abc.com.vn");
  same("add text","shopee.v"+Address.INSTANCE.find("shopee.v",T).get(0).getAdd(),"shopee.vn");
  // Sửa tên miền gõ nhầm, chỉ mời.
  for(String[] t:new String[][]{{"mau@gmial.con","mau@gmail.com"},{"mau@gmai.com","mau@gmail.com"},{"mau@gmail.con","mau@gmail.com"},{"mau@yaho.com","mau@yahoo.com"},{"mau@hotmial.com","mau@hotmail.com"},{"mau@gmial","mau@gmail.com"},{"mau@gmaill.com","mau@gmail.com"},{"mau@outlok.com","mau@outlook.com"},{"mau@yaho.com.vn","mau@yahoo.com.vn"},{"mau@congty.con","mau@congty.com"}})
   for(var f:List.of(E,T)){var x=Address.INSTANCE.find(t[0],f).stream().filter(a->a.getCut()>0).findFirst();same("fix "+t[0],x.isEmpty()?"-":t[0].substring(0,t[0].length()-x.get().getCut())+x.get().getAdd(),t[1]);}
  for(var f:List.of(W,T)){var x=Address.INSTANCE.find("shopee.con",f);same("fix shopee.con",x.size()==1?x.get(0).getLabel()+x.get(0).getAdd()+x.get(0).getCut():x.toString(),".comcom3");}
  same("fix web",tips("gogle.com",W,none,none),"google.com,.vn");
  for(String s:"mau@ymail.com mau@mail.com mau@email.com mau@gmail.com mau@yahoo.fr mau@congty.com mau@gmail.co mau@icloud.com mau@yahoo.co.jp mau@gmx.com".split(" "))
   same("no fix "+s,Address.INSTANCE.find(s,E).stream().anyMatch(a->a.getCut()>0),false);
  same("gmail.co",tips("mau@gmail.co",E,none,none),"gmail.com");
  same("fix often",tips("a@zenbaord.vn",E,none,List.of("x@zenboard.vn")),"zenboard.vn");
  same("fix not often",tips("a@zenbaord.vn",E,List.of("x@zenboard.vn"),none),"-");
  // Địa chỉ đã học đứng trước, không trùng đuôi có sẵn.
  var known=List.of("thu@example.com","thu@congty.vn","an@gmail.com","shopee.vn","example.org");
  same("own empty",tips("",E,known,none),"thu@example.com,thu@congty.vn,an@gmail.com");
  same("own an",tips("an",E,known,none),"an@gmail.com,@yahoo.com,@outlook.com,@icloud.com,@hotmail.com,@yahoo.com.vn");
  same("own th",tips("th",E,known,none),"thu@example.com,thu@congty.vn,@gmail.com,@yahoo.com,@outlook.com,@icloud.com");
  same("own @",tips("bo@c",E,known,none),"congty.vn");
  same("own text",tips("gửi thu",T,known,none),"thu@example.com,thu@congty.vn");
  same("own text caps",tips("Thu",T,known,none),"thu@example.com,thu@congty.vn");
  same("own text short",tips("gửi th",T,known,none),"-");
  same("own text word",tips("gửi thú",T,known,none),"-");
  same("own web empty",tips("",W,known,none),"shopee.vn,example.org");
  same("own web",tips("sh",W,known,none),"shopee.vn,.com,.vn,.com.vn,.net,.org");
  same("own web only sites",tips("th",W,known,none),web);
  same("own done",tips("thu@example.com",E,known,none),"-");
  // Khi nào thì ghi nhớ. "-" là không.
  for(String[] t:new String[][]{{"E","Thu@Example.com","thu@example.com","thu@example.com"},{"E","thu@example.co","thu@example.co","-"},{"E","thu@example.c","-","-"},{"E","thu@example.","-","-"},{"E","thu@example","-","-"},{"E","thu@","-","-"},{"E","thu","-","-"},{"E","a@b@c.com","-","-"},{"E","abc.com","-","-"},
    {"T","gửi thu@example.com","thu@example.com","thu@example.com"},{"T","gửi thu@example.com.","thu@example.com","thu@example.com"},{"T","shopee.vn","shopee.vn","shopee.vn"},{"T","xong.roi","-","-"},{"T","xong.de","-","-"},{"T","www.abc.me","abc.me","abc.me"},{"T","1.500","-","-"},{"T","@ten.com","-","-"},{"T","https://u:p@abc.vn/x?y=1","abc.vn","abc.vn"},
    {"W","https://user:pass@shop.abc.com:8080/a/b?token=1#x","shop.abc.com","shop.abc.com"},{"W","www.abc.com.vn/tin","abc.com.vn","abc.com.vn"},{"W","abc.com?q=thu@x.com","abc.com","abc.com"},{"W","cách nấu abc.com","-","-"},{"W","node.js","-","-"},{"W","192.168.1.1","-","-"},{"W","abc.co","abc.co","-"},{"W","user:pass@abc.com","-","-"},{"W","abc","-","-"}}){
   var f=t[0].equals("E")?E:t[0].equals("W")?W:T;
   for(int i=0;i<2;i++){String got=Address.INSTANCE.whole(t[1],f,i==0);same("whole "+t[1]+" "+i,got==null?"-":got,t[2+i]);}}
  same("inside",Address.INSTANCE.inside("gửi mau@ya",T)&&Address.INSTANCE.inside("www.a",T)&&!Address.INSTANCE.inside("@ten",T)&&!Address.INSTANCE.inside("xong.",T)&&!Address.INSTANCE.inside("",T)&&Address.INSTANCE.inside("abc.",W)&&!Address.INSTANCE.inside("abc",W),true);
  same("site",Address.INSTANCE.site("shopee.vn",T)&&!Address.INSTANCE.site("xong.roi",T)&&!Address.INSTANCE.site("shopee.vn",W),true);
  // Học, xếp hạng, giới hạn, quên, sao lưu.
  var h=new Habits();h.address("mot@example.com");h.address("hai@example.com");h.address("hai@example.com");h.address("ba@example.com");
  same("rank",h.addresses(),List.of("hai@example.com","ba@example.com","mot@example.com"));
  same("reject",h.address("thu@")||h.address("a b@c.com")||h.address("Thu@x.com")||h.address(""),false);
  var again=new Habits();again.restore(h.encode());same("reload",again.addresses(),h.addresses());
  again.absorb(h.encode());same("absorb twice",again.encode(),h.encode());
  h.dropAddress("hai@example.com");same("forget",h.addresses().contains("hai@example.com"),false);
  h.address("hai@example.com");same("retype",h.addresses().get(0),"hai@example.com");
  h.restore("");same("reset",h.addresses().isEmpty(),true);
  var full=new Habits();full.address("giu@example.com");full.address("giu@example.com");for(int i=0;i<150;i++)full.address("u"+i+"@example.com");
  same("limit",full.addresses().size()+full.addresses().get(0)+full.addresses().get(1),"100giu@example.comu149@example.com");
  same("limit oldest",full.addresses().contains("u0@example.com"),false);
  // Tên miền bị nghi sai: lần hai mới học, và dấu đó còn sau khi đọc lại tệp.
  var odd=new Habits();odd.address("a@gmial.con");same("suspect once",odd.addresses(),List.of());
  var odd2=new Habits();odd2.restore(odd.encode());odd2.address("a@gmial.con");same("suspect twice",odd2.addresses(),List.of("a@gmial.con"));
  same("trusted now",tips("b@gmial.con",E,odd2.addresses(),none),"-");
  var mine=new Habits();for(int i=0;i<3;i++)mine.address("x@zenboard.vn");mine.address("x@zenbaord.vn");same("suspect mine",mine.addresses(),List.of("x@zenboard.vn"));
  // Tệp cũ không có địa chỉ, và tệp mới vẫn giữ nguyên phần từ đã học.
  var old=new Habits();old.restore("đi\t5\nđi nhậu\t4\n=canva\t1");same("old file",old.addresses().isEmpty()&&old.uses("đi","nhậu")&&old.kept("canva"),true);
  old.address("thu@example.com");var back=new Habits();back.restore(Backup.INSTANCE.unpack(Backup.INSTANCE.pack(Map.of("input",1),old.encode())).getHabits());
  same("backup",back.addresses().equals(List.of("thu@example.com"))&&back.uses("đi","nhậu")&&back.kept("canva"),true);
  var bad=new Habits();bad.restore(">\t3\n>khong phai\t2\n>a@b.com\tx\n>a@b.com\t-1\n>ok@example.com\t2");same("bad lines",bad.addresses(),List.of("ok@example.com"));
  // Mọi đầu vào đều không văng, không chậm, và gợi ý luôn hợp lệ.
  var random=new Random(79);String bits="abzEN09@@...-_/:?# \n\tđếwwwhttpcomvn";long began=System.nanoTime();String broke=null;
  for(int i=0;i<60000 && broke==null;i++){var s=new StringBuilder();for(int j=random.nextInt(130);j>0;j--)s.append(bits.charAt(random.nextInt(bits.length())));
   String x=s.toString();
   for(var f:Address.Field.values())try{
    var got=Address.INSTANCE.find(x,f,known,known);Address.INSTANCE.whole(x,f,i%2==0);Address.INSTANCE.inside(x,f);Address.INSTANCE.site(x,f);
    if(got.size()>6)broke=x;for(var t:got)if(t.getAdd().isEmpty() || t.getCut()>x.length())broke=x;
   }catch(Throwable e){broke=x+" "+e;}}
  same("random",broke,null);
  long took=(System.nanoTime()-began)/1000000;n++;if(took>15000){fail++;System.out.println("address slow "+took);}
  same("long","-",tips("a".repeat(200),E,known,none));
 }
 static String quick(String text,Address.Field f,String raw,List<Snip> items,List<String> phones){
  var s=new StringBuilder();
  for(var t:Handy.INSTANCE.find(text,f,items,phones,raw)){if(s.length()>0)s.append('|');s.append(text,0,text.length()-t.getCut()).append(t.getAdd());}
  return s.length()==0?"-":s.toString();
 }
 static void quicks()throws Exception{
  var E=Address.Field.EMAIL;var W=Address.Field.WEB;var T=Address.Field.TEXT;var P=Address.Field.PHONE;var none=List.<String>of();
  String home="12 Nguyễn Trãi, Hà Nội",phone="0900 000 001",bank="0011 2233 44\nNgân hàng Thử";
  var items=List.of(new Snip("",home,"",Handy.HOME),new Snip("",phone,"sdt",Handy.PHONE),new Snip("tk",bank,"stk",""),new Snip("",  "Đường số 5","",Handy.OTHER),new Snip("mẫu","Chào bạn nhé","",""),new Snip("","mot hai","as",""));
  // {chữ trước con trỏ, phím thô, kết quả sau khi chạm}
  for(String[] t:new String[][]{{"stk","stk",bank},{"STK","STK",bank},{"gửi stk","stk","gửi "+bank},{"Stk","",bank},{"stka","stka","-"},{"xstk","xstk","-"},{"stk ","","-"},{"st","st","-"},{"á","as","mot hai"},{"gọi á","as","gọi mot hai"},{"sdt","sdt",phone},{"(stk","stk","("+bank},
    {"12 nguy","nguy",home},{"12 Nguyễn","Nguyeenx",home},{"nhà 12 ng","ng","nhà "+home},{"12 ","","-"},{"12","","-"},{"12 n","n",home},{"112 ng","ng","-"},{"12 tr","tr","-"},{home,"","-"},{"duo","duo","Đường số 5"},{"đườ","dduow","Đường số 5"},{"du","du","-"},{"xduo","xduo","-"},
    {"090","",phone},{"gọi 0900 0","","gọi "+phone},{"09","","-"},{"a090","","-"},{"0901","","-"},{"0900000001","","-"},{"chào","chaof","-"},{"cha","cha","-"},{"","","-"},{"   ","","-"},{"...","","-"}})
   same("quick "+t[0],quick(t[0],T,t[1],items,none),t[2]);
  var lane=List.of(new Snip("","Số 5 Ngõ 1, Làng Thử","",Handy.HOME));for(String x:new String[]{"so 5","Số 5","số 5 ngo","nhà ở số 5 n"})same("quick lane "+x,quick(x,T,"",lane,none).endsWith("Số 5 Ngõ 1, Làng Thử"),true);same("quick lane short",quick("so ",T,"",lane,none),"-");
  same("quick email",quick("stk",E,"",items,none),bank);same("quick email line",quick("12 nguy",E,"",items,none),"-");same("quick web line",quick("duo",W,"",items,none),"-");
  // Ô điện thoại: trống thì mời sẵn số, chèn chữ số liền nhau.
  same("phone empty",quick("",P,"",items,List.of("0900000002","0900000001")),"0900000001|0900000002");
  same("phone typed",quick("09000",P,"",items,List.of("0911111111")),"0900000001");same("phone done",quick("0900000001",P,"",items,none),"-");same("phone other",quick("08",P,"",items,none),"-");
  same("phone no address",Address.INSTANCE.find("zen",P).size()+""+Address.INSTANCE.whole("a@b.com",P,true),"0null");
  for(String[] t:new String[][]{{"0900000001","0900000001"},{"0900 000 001","0900000001"},{"+84900000001","+84900000001"},{"0900","-"},{"123456","-"},{"9704000000000000","-"},{"*101#","-"},{"0900000001,1","-"},{"","-"},{"4111 1111 1111 1111","-"},{"900000001","-"}}){
   String got=Handy.INSTANCE.whole(t[0]);same("phone whole "+t[0],got==null?"-":got,t[1]);}
  var h=new Habits();h.phone("0900000001");same("phone once",h.phones(),List.of());h.phone("0900000001");same("phone twice",h.phones(),List.of("0900000001"));
  same("phone reject",h.phone("123456")||h.phone("9704000000000000")||h.phone(""),false);
  var again=new Habits();again.restore(h.encode());same("phone reload",again.phones(),h.phones());h.dropPhone("0900000001");same("phone forget",h.phones(),List.of());
  for(int i=10;i<60;i++){h.phone("09000000"+i);h.phone("09000000"+i);}same("phone limit",h.phones().size(),Habits.PHONES);
  // Sao lưu: mẫu câu đi cùng, giữ nguyên xuống dòng và ký tự lạ, tệp cũ vẫn đọc được.
  var odd=List.of(new Snip("a\tb","dòng 1\ndòng 2 \\n $1 \\ hết---","k1",""),new Snip("",home,"",Handy.HOME));
  var words=new Habits();words.learn("đi","nhậu");
  var pack=Backup.INSTANCE.pack(Map.of("input",1),words.encode(),odd);var read=Backup.INSTANCE.unpack(pack);
  same("backup snips",read.getSnips(),odd);same("backup rest",read.getHabits().equals(words.encode())&&Objects.equals(read.getPrefs().get("input"),1),true);
  same("backup old",Backup.INSTANCE.unpack("i\tinput\t1\n---\nđi\t5\n").getSnips(),List.of());
  same("backup broken",Backup.INSTANCE.unpack("m\tsnip\nm\tsnip\tx\nm\tsnip\t\t\t\t\t\n---\n").getSnips(),List.of());
  same("join",SnipsKt.joined(odd,odd),odd);same("join key",SnipsKt.joined(odd,List.of(new Snip("","khác","K1",""))).get(2).getKey(),"");
  same("label",Handy.INSTANCE.label("a\n b".repeat(40)).length(),40);
  var random=new Random(710);String bits="stk12 nguyễn090.+-\n áĐ";String broke=null;
  for(int i=0;i<40000 && broke==null;i++){var s=new StringBuilder();for(int j=random.nextInt(130);j>0;j--)s.append(bits.charAt(random.nextInt(bits.length())));
   String x=s.toString();for(var f:Address.Field.values())try{var got=Handy.INSTANCE.find(x,f,items,none,i%2==0?"as":"");Handy.INSTANCE.whole(x);if(got.size()>6)broke=x;for(var t:got)if(t.getCut()>x.length()||t.getAdd().isEmpty())broke=x;}catch(Throwable e){broke=x+" "+e;}}
  same("quick random",broke,null);
 }
 public static void main(String[] args)throws Exception{
  var draft=new TranslationDraft();
  draft.commit(List.of(new DraftPart("Xin chào","Hello",false)));
  draft.mirror("Hello my friend");
  checkPolicy(draft.getText().equals("Xin chào my friend"),"direct English stays literal");
  draft.mirror("Hello my");
  checkPolicy(draft.getText().equals("Xin chào my"),"delete direct suffix");
  draft.mirror("Hell my");
  checkPolicy(draft.getText().equals("Xin chào my"),"partial word still paired");
  draft.mirror("my");
  checkPolicy(draft.getText().equals("my"),"remove entire translated word");
  draft.reset();
  draft.commit(List.of(new DraftPart("Xin chào","Hello",false)));
  draft.mirror("Hi");
  draft.edit(" Việt Nam");
  checkPolicy(draft.getPieces().get(0).getDirect() && draft.getPieces().get(0).getTarget().equals("Hi"),"keep manual correction");
  draft.select(2,3);draft.edit("!");
  checkPolicy(draft.getText().equals("Hi!Việt Nam"),"edit lower selection");
  draft.reset();
  checkPolicy(draft.getText().isEmpty() && draft.getCaret()==0,"clear after send");
  var erase=new TranslationErase();
  draft.edit("xin chào bạn");
  checkPolicy(erase.show(draft,2)==2 && draft.getText().equals("xin chào bạn"),"preview keeps source");
  erase.cancel();
  checkPolicy(erase.getPreview()==null && draft.getText().equals("xin chào bạn"),"cancel source swipe");
  checkPolicy(erase.cut(draft,2,100) && draft.getText().equals("xin "),"delete two words");
  checkPolicy(erase.restore(draft,200) && draft.getText().equals("xin chào bạn"),"restore source words");
  draft.select(4,8);
  checkPolicy(erase.cut(draft,1,300) && draft.getText().equals("xin  bạn"),"delete source selection");
  checkPolicy(!erase.restore(draft,5400),"expire source undo");
  draft.reset();draft.commit(List.of(new DraftPart("xin chào","hello",false),new DraftPart(" dear"," dear",true)));
  draft.select(draft.getText().length(),draft.getText().length());
  checkPolicy(erase.cut(draft,2,6000) && erase.restore(draft,6100) && draft.getPieces().get(1).getDirect(),"restore locked portion");
  draft.commit(List.of(new DraftPart("Xin chào. Bạn khỏe không?", "Xin chào. Bạn khỏe không?",false),new DraftPart(" Alex"," Alex",true)));
  draft.select(5,5);
  var switched=draft.forNewPair();
  checkPolicy(switched.getText().equals(draft.getText()) && switched.getCaret()==5,"keep both sentences and source caret");
  checkPolicy(switched.getPieces().get(0).getTarget().isEmpty() && !draft.getPieces().get(0).getTarget().isEmpty(),"invalidate cached translation only in new pair");
  checkPolicy(switched.getPieces().get(1).getTarget().equals(" Alex"),"pair change preserves typed suffix");
  checkPolicy(OfflineTranslationKt.addedTranslation("", "Hello").equals("Hello"),"first translated word");
  checkPolicy(OfflineTranslationKt.addedTranslation("Hi", "Hello there").equals("there"),"revised prefix");
  checkPolicy(OfflineTranslationKt.addedTranslation("I work", "I still work").equals("still"),"inserted word");
  checkPolicy(OfflineTranslationKt.addedTranslation("Hi, Alex!", "Hello Alex.").isEmpty(),"quiet corrections");
  checkPolicy(OfflineTranslationKt.addedTranslation("Hi Alex", "Hi").isEmpty(),"quiet deletion");
  checkPolicy(OfflineTranslationKt.addedTranslation("Good morning", "Good morning my friend").equals("my friend"),"two words");
  checkPolicy(OfflineTranslationKt.addedTranslation("你好", "你好世界").equals("世界"),"no spaces");
  if(args.length>0 && args[0].equals("bench")){bench();return;}
  test(new Options(),"tieengs=tiếng Vieetj=Việt dduwowngf=đường dduowngf=đường ddawng=đăng Tooi=Tôi tieesng=tiếng nguowif=người muoons=muốn quaans=quấn gif=gì giaos=giáo hoaf=hòa thuys=thúy tuyeets=tuyết quyeens=quyến thuwowng=thương huowngs=hướng nguyeenx=nguyễn quowr=quở buowir=bưởi tuooir=tuổi laaps=lấp eu=eu vieetj=việt windows=windows password=password facebook=facebook as=á is=í of=ò ddoongj=động ddooif=đồi nguwowif=người");
  test(new Options(),"dduowcj=được vieets=viết mucj=mục toans=toán thuaanj=thuận ddaauf=đầu quoocs=quốc nos=nó dduwa=đưa cos=có nhuwngx=những ddieenj=điện suwar=sửa nghieeng=nghiêng ngoaif=ngoài thuaanx=thuẫn huowng=hương tieengs=tiếng");
  test(new Options(0,true,true,true,true,false),"was=quá arh=ảnh ccuung=chương ccao=chao ttuys=thuý ja=gia i=i");
  test(new Options(0,true,false,false,false,false),"gg=gi kk=kh nn=ng qq=qu pp=ph tt=th uu=ươ");
  test(new Options(1,false,false,false,false,false),"w=w uw=ư");
  test(new Options(),"a81=a81 d9=d9 toi6=toi6 tieng61=tieng61 abc123=abc123");
  test(new Options(),"guiwr=gửi DDUOWNGF=ĐƯỜNG quowr=quở");
  test(new Options(),"thuowr=thuở thuor=thủo huow=huơ thuowng=thương thuow=thuơ nguowif=người muowjn=mượn quow=quơ");
  test(new Options(),"this=thí has=há how=hơ");
  for(String[] x:new String[][]{{"this","is","this"},{"this","là","thí"},{"how","know","hơ"},{"has","file","has"}}){
   n++;
   String got=Viet.INSTANCE.render(x[0],new Options(),x[1]);
   if(!got.equals(x[2])){fail++;System.out.println(x[1]+" "+x[0]+" got "+got);}
  }
  var l=new Lexicon(Files.readAllLines(Path.of("src/main/assets/am-tiet.txt")));
  for(String x:"khôgn=không tiếgn=tiếng khôg=không nghiênn=nghiên hômm=hôm chàoo=chào".split(" ")){
   String[] a=x.split("=");
   n++;
   if(!l.suggest(a[0]).contains(a[1])){fail++;System.out.println(x+" "+l.suggest(a[0]));}
  }
  var model=new WordModel(name->{
   try{return Files.newInputStream(Path.of("src/main/assets",name));}
   catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
  });
  // Bảng nén phải trả lại đúng từng hàng của bảng chữ gốc.
  for(String line:Files.readAllLines(Path.of("too/du-lieu/next-vi.txt"))){
   if(line.isEmpty())continue;
   int tab=line.indexOf('\t');
   n++;
   if(!line.substring(tab+1).equals(model.dump(line.substring(0,tab)))){fail++;System.out.println("bảng nén sai hàng "+line.substring(0,tab));}
  }
  for(String none:new String[]{"qwzx","được qwzx","qwzx được"}){n++;if(model.dump(none)!=null){fail++;System.out.println("bảng nén có hàng lạ "+none);}}
  var plain=new Guess(model,null,"",w->true);
  for(String sample:"khong=không tieng=tiếng khogn=không toi=tôi".split(" ")){
   var a=sample.split("=");
   var result=l.suggest(a[0],model,"");
   n++;
   if(result.isEmpty() || !result.get(0).equals(a[1])){fail++;System.out.println(sample+" "+result);}
  }
  n++;
  if(!all(plain.next(List.of("việt"),"",5)).contains("Nam")){fail++;System.out.println(plain.next(List.of("việt"),"",5));}
  n++;
  if(!l.suggest("loi",model,"xin").get(0).equals("lỗi")){fail++;System.out.println(l.suggest("loi",model,"xin"));}
  for(String sample:new String[]{"tie","tiế","khô","đư","TIE"}){
   var predictions=plain.next(List.of(),sample,3);
   n++;
   if(predictions.isEmpty() || predictions.size()>3){fail++;System.out.println(sample+" "+predictions);}
  }
  n++;
  if(!"lỗi".equals(plain.next(List.of("xin"),"l",3).get('o')))fail++;
  n++;
  if(!"Nam".equals(plain.next(List.of("việt"),"",5).get('n')))fail++;
  // Mọi âm tiết trong từ điển phải hiển thị được khi gõ xong.
  for(String w:Files.readAllLines(Path.of("src/main/assets/am-tiet.txt"))){
   n++;
   if(!l.plausible(w)&&w.chars().allMatch(Character::isLetter)){fail++;System.out.println("plausible "+w);}
  }
  for(String w:"yẻa twô houé less wòking".split(" ")){n++;if(l.plausible(w)){fail++;System.out.println("not plausible "+w);}}
  for(String w:"đc đt tiế ngườ quyể nghiê".split(" ")){n++;if(!l.plausible(w)){fail++;System.out.println("plausible "+w);}}
  var habits=new Habits();
  habits.learn("xin","Fold");
  n++;if(new Guess(model,habits,"",w->false).next(List.of(),"fo",3).containsValue("fold"))fail++;
  n++;if(!new Guess(model,habits,"",w->true).next(List.of(),"fo",3).containsValue("fold"))fail++;
  habits.learn("xin","Fold");
  n++;if(!new Guess(model,habits,"",w->false).next(List.of("xin"),"",5).containsValue("fold"))fail++;
  n++;if(habits.learn("","a1b2c3d4")||habits.learn("","123456"))fail++;
  var copy=new Habits();copy.restore(habits.encode());
  n++;if(!copy.encode().equals(habits.encode()))fail++;
  habits.keep("canva");n++;if(!habits.kept("Canva")||habits.count("canva")>0)fail++;
  copy.restore(habits.encode());n++;if(!copy.kept("canva")||Math.abs(copy.count("fold")-habits.count("fold"))>.02){fail++;System.out.println("habit restore");}
  // Một lần gõ là đủ để cặp từ của người dùng lên gợi ý.
  var mine=new Habits();mine.learn("đi","nhậu");n++;if(!"nhậu".equals(new Guess(model,mine,"",w->true).next(List.of("đi"),"",5).get('n'))){fail++;System.out.println("habit first use");}
  com.viettelex.keyboard.KeyboardData.INSTANCE.install(name->{
   try{return java.nio.ByteBuffer.wrap(Files.readAllBytes(Path.of("src/main/assets",name)));}
   catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
  });
  // Chạm lệch: giữa phím không đổi, sát mép thì theo ngữ cảnh ("khon" + g/h).
  var prior=new Speller(model);
  var boxes=List.of(new com.viettelex.keyboard.KRect(0,0,34,42),new com.viettelex.keyboard.KRect(40,0,74,42));
  char[] gh={'g','h'};
  for(float x:new float[]{57f,41f}){
   n++;int got=com.viettelex.keyboard.TouchTarget.INSTANCE.choose(new com.viettelex.keyboard.KPoint(x,21f),boxes,gh,1,prior.prior("khon"),com.viettelex.keyboard.TouchTarget.INSTANCE.getDEFAULT());
   if(got!=(x>50?1:0)){fail++;System.out.println("aim "+x+" "+got);}
  }
  // Hiển thị khi gõ: đ đứng một mình, móc gõ sau cùng, VNI.
  test(new Options(),"cuaw=cưa huuw=hưu muwoons=muốn thuaw=thưa tuaanf=tuần khuya=khuya");
  var full=new Lexicon(Files.readAllLines(Path.of("src/main/assets/am-tiet.txt")),Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  for(String x:"lawms<nf=lằn ngu7o7i2<c5=ngược tru7o7c1<ng2=trường".split(" ")){
   var a=x.split("=");String got=typed(full,a[0],a[0].matches(".*[0-9].*"));n++;
   if(!got.equals(a[1])){fail++;System.out.println("resume "+x+" got "+got);}
  }
  for(String x:"the:last my:last in:this to:this".split(" ")){
   var a=x.split(":");n++;if(!a[1].equals(full.show(a[1],new Options(),a[0]))){fail++;System.out.println(x);}
  }
  n++;if(!"được".equals(Fixes.INSTANCE.getWords().get("đwuọc")))fail++;
  var speed=new TypingCadence();
  n++;if(speed.factor(100)!=1f || speed.factor(160)<=1f || speed.factor(1200)!=1f || speed.factor(1700)<.95f)fail++;
  for(boolean split:new boolean[]{false,true})for(boolean second:new boolean[]{false,true}){
   var rows=InputPolicy.INSTANCE.symbolRows(second,split);
   checkPolicy(rows.size()==4,"symbol row count");
   for(int i=0;i<4;i++){
    var keys=new ArrayList<String>();float width=0;
    for(String t:rows.get(i).split(" ")){
     if(t.equals("|")){if(split)checkPolicy(width==5f || width==5.5f,"symbol split");continue;}
     var parts=t.split(":=");width+=parts.length==1?1:Float.parseFloat(parts[1]);
     keys.add(parts[0].replace("key",""));
    }
    checkPolicy(width==10f,"symbol width");
    checkPolicy(i==3?keys.containsAll(List.of("ABC","grid","0","Space","↵")):
     String.join("",keys.subList(5,8)).equals("123456789".substring(i*3,i*3+3)),"number block");
   }
  }
  checkPolicy(Fixes.INSTANCE.batch("Homnay, khongbiet! @homnay https://x/khongbiet homnay1").getFirst().equals("Hôm nay, không biết! @homnay https://x/khongbiet homnay1"),"batch fixes");
  checkPolicy(InputPolicy.INSTANCE.order("bad").equals("qwertyuiopasdfghjklzxcvbnm"),"invalid custom order");
  checkPolicy(Objects.equals(InputPolicy.INSTANCE.correctedLetter("dung","đúng"),null),"ignore tone");
  checkPolicy(Objects.equals(InputPolicy.INSTANCE.correctedLetter("xib","xin"),'n'),"key adaptation");
  for(boolean half:new boolean[]{false,true})for(boolean page:new boolean[]{false,true}){
   var pad=InputPolicy.INSTANCE.leftRows(page,half);
   checkPolicy(pad.size()==4 && pad.get(0).contains("1 2 3") && pad.get(1).contains("4 5 6") && pad.get(2).contains("7 8 9") && pad.get(3).contains("0 Space"),"left pad");
  }
  checkPolicy("hoặc".equals(Fixes.INSTANCE.getWords().get("haowcj")) && "thương".equals(Fixes.INSTANCE.getWords().get("thươgn")),"mixed typos");
  n++;if(!InputPolicy.INSTANCE.liveCode(100,60099,0) || InputPolicy.INSTANCE.liveCode(100,60100,0) ||
    InputPolicy.INSTANCE.liveCode(100,100,100) || InputPolicy.INSTANCE.liveCode(100,99,0))fail++;
  n++;if(!InputPolicy.INSTANCE.tools(List.of("edit","snip","▣","⚙"),false,false,true).equals(List.of("size","float","⋯")))fail++;
  sizes();
  n++;if(!InputPolicy.INSTANCE.pinned("✓,mic,flag,edit").equals(List.of("edit")))fail++;
  n++;if(InputPolicy.INSTANCE.offset(.3f,12)!=0f || InputPolicy.INSTANCE.offset(.3f,30)!=.12f)fail++;
  n++;if(!InputPolicy.INSTANCE.protectedName("Laanh","anh") || !InputPolicy.INSTANCE.protectedName("iPhone",""))fail++;
  checkPolicy(InputPolicy.INSTANCE.eraseWordsIn("đẹp  ")==1,"one highlighted word");
  checkPolicy(InputPolicy.INSTANCE.eraseWordsIn("đang đi ")==2,"two highlighted words");
  checkPolicy(InputPolicy.INSTANCE.eraseWordsIn("")==0,"no selection");
  // Bụi phải rời chỗ ngay: sau 50 ms của hiệu ứng 1,5 giây, phần lớn hạt ở mép phải đã đi được hơn nửa dp.
  int away=0;
  for(int i=0;i<100;i++){
   float q=(.05f/1.5f-MeltCurve.INSTANCE.delay(0f,i/100f,MeltCurve.INSTANCE.sweep(60f)))/.62f;
   if(q>0 && 43*MeltCurve.INSTANCE.drift(q)>.5f)away++;
  }
  checkPolicy(away>=50,"dust starts at once "+away);
  checkPolicy(MeltCurve.INSTANCE.delay(0f,0f,MeltCurve.SWEEP)==0f && MeltCurve.INSTANCE.sweep(60f)<.11f && MeltCurve.INSTANCE.sweep(400f)==MeltCurve.SWEEP,"first grain waits");
  var plan=CoachPlan.INSTANCE;
  checkPolicy(plan.steps(true,true,false,true).size()==12 && plan.steps(false,false,false,false).stream().noneMatch(z->z.getAct()==Act.ERASE || z.getAct()==Act.RESTORE || z.getAct()==Act.HINT || z.getAct()==Act.SYMBOLS),"coach only teaches enabled gestures");
  checkPolicy(plan.steps(true,true,true,true).stream().anyMatch(z->z.getNote().contains("dấu chấm")),"coach emoji without digits");
  boolean run=true;
  for(int i=0;i<100;i++)run&=RevealCurve.INSTANCE.shown(.6f-i*.005f,.045f,.6f)<=RevealCurve.INSTANCE.shown(.6f-(i+1)*.005f,.045f,.6f);
  checkPolicy(run && RevealCurve.INSTANCE.shown(.6f,.045f,.6f)==0f && RevealCurve.INSTANCE.shown(.045f,.045f,.6f)==1f && RevealCurve.INSTANCE.soft(0)<.1f && RevealCurve.INSTANCE.soft(RevealCurve.STEPS-1)>.9f,"caret reveals the word in order");
  boolean ease=RevealCurve.INSTANCE.glide(0f)==0f && RevealCurve.INSTANCE.glide(1f)==1f && RevealCurve.INSTANCE.time(1f)<.7f;
  for(int i=0;i<100;i++)ease&=RevealCurve.INSTANCE.glide((i+1)/100f)>RevealCurve.INSTANCE.glide(i/100f);
  checkPolicy(ease,"caret run fits before the late paste");
  checkPolicy(RevealCurve.INSTANCE.clear("quá ","") && RevealCurve.INSTANCE.clear("quá ","\nmai") && !RevealCurve.INSTANCE.clear("quá ","mai") && !RevealCurve.INSTANCE.clear("a\nb",""),"no layer over other text");
  checkPolicy(RevealCurve.INSTANCE.leave(0f)==1f && RevealCurve.INSTANCE.leave(.02f)==1f && RevealCurve.INSTANCE.leave(.1f)==0f,"drawn word leaves after the real one shows");
  var one=PasteSpot.INSTANCE.middle(100,50,40,List.of(200f),20,1000,900,true);
  var far=PasteSpot.INSTANCE.middle(900,50,40,List.of(1080f),20,1000,900,true);
  var many=PasteSpot.INSTANCE.middle(100,50,40,List.of(50f,300f,100f),20,1000,900,true);
  var flat=PasteSpot.INSTANCE.middle(900,50,40,List.of(1080f),20,1000,900,false);
  var low=PasteSpot.INSTANCE.middle(20,50,40,List.of(9800f),20,1000,90,true);
  checkPolicy(one.getFirst()==200f && one.getSecond()==70f,"paste centre on one line");
  checkPolicy(far.getFirst()==510f && far.getSecond()==90f,"paste centre when wrapped "+far);
  checkPolicy(many.getFirst()==170f && many.getSecond()==110f,"paste centre of three lines "+many);
  checkPolicy(flat.getFirst()==510f && flat.getSecond()==70f,"paste centre in a single line field");
  checkPolicy(low.getSecond()==70f,"paste centre stays inside the field");
  for(String x:"0901234567|090 123 4567|+84 901 234 567|028.3822.1234|1900 1234|19001234|1800 585885|1900.6868|+1 415 555 0100".split("\\|"))
   checkPolicy(ClipRules.INSTANCE.clip(x,1L,true,true).getKind()==Clip.Kind.PHONE,"phone "+x);
  for(String x:"an@zen.vn|an123.le@gmail.com|mailto:a.b+c@mail.co.uk".split("\\|"))
   checkPolicy(ClipRules.INSTANCE.clip(x,1L,true,true).getKind()==Clip.Kind.EMAIL,"email "+x);
  for(String x:"123 456|https://zen.vn/a@b|an@zen|gọi 0901234567 nhé|12.500.000|2026-12-30|18000000|19000000|1900-1950|1800-1900".split("\\|")){
   var z=ClipRules.INSTANCE.clip(x,1L,true,true);checkPolicy(z==null || !z.getActs(),"no button "+x);
  }
  boolean genie=true;
  for(int i=0;i<=100;i++)for(int j=0;j<=10;j++){
   float now=GenieCurve.INSTANCE.row(i/100f,j/10f);
   genie&=now>=0 && now<=1 && now<=GenieCurve.INSTANCE.row(i/100f,0f) && (i==100 || now<=GenieCurve.INSTANCE.row((i+1)/100f,j/10f));
  }
  checkPolicy(genie && GenieCurve.INSTANCE.row(0f,0f)==0f && GenieCurve.INSTANCE.row(1f,1f)==1f && GenieCurve.INSTANCE.row(.03f,0f)>.01f && GenieCurve.INSTANCE.row(GenieCurve.LAND,0f)>.999f,"genie curve");
  checkPolicy(Math.abs(MeltCurve.INSTANCE.rise(1f)-1f)<1e-5 && Math.abs(MeltCurve.INSTANCE.drift(1f)-1f)<1e-5,"dust full path");
  n++;if(InputPolicy.INSTANCE.eraseLength("Tôi đang đi a",1)!=1 || InputPolicy.INSTANCE.eraseLength("đi a",0)!=0)fail++;
  n++;if(!InputPolicy.INSTANCE.pinned("edit,mic,edit,▣,bad").equals(List.of("edit","▣")))fail++;
  n++;if(!ClipRules.INSTANCE.sensitive("123 456") || !"123456".equals(ClipRules.INSTANCE.otp("OTP 123 456")))fail++;
  for(String x:"dd=đ Dd=Đ ddc=đc house=house reason=reason less=less tieengs=tiếng".split(" ")){
   var a=x.split("=");n++;var got=full.show(a[0],new Options());
   if(!got.equals(a[1])){fail++;System.out.println("show "+x+" "+got);}
  }
  for(String x:"ddwuoocj=được nghieenng=nghiêng ddwuocj=được khoogn=không vieettj=việt bkr=bỏ hojcc=học trogn=trong nhuwgn=nhưng nhuwxgn=những khoong=null zalo=null iphone=null kkk=null sdt=null hihi=null house=null tphcm=null".split(" ")){
   var a=x.split("=");n++;var got=full.repair(a[0],full.show(a[0],new Options()),new Options(),model,"","",false);
   if(!String.valueOf(got).equals(a[1])){fail++;System.out.println("repair "+x+" "+got);}
  }
  for(String pair:"trogn=trong nhuwgn=nhưng nhuwxgn=những xni=xin khoogn=không password=null office=null iphone=null zalo=null".split(" ")){
   var p=pair.split("=");
   var got=full.repair(p[0],full.show(p[0],new Options()),new Options(),model,"","",false,true);
   checkPolicy(String.valueOf(got).equals(p[1]),"touch swap "+pair+" got "+got);
  }
  {
   var h=new Habits();
   h.learn(List.of("tôi","đang"),"học","chat");h.learn(List.of("học"),"bài","chat");h.keep("học");
   h.correct("hocj","học");h.correct("hocj","học");h.correct("bai","bài");
   checkPolicy(h.vocabulary().contains("học"),"word list");
   h.forgetEverywhere("HỌC");
   var restoredWords=new Habits();restoredWords.restore(h.encode());
   checkPolicy(!restoredWords.vocabulary().contains("học") && !restoredWords.kept("học") && restoredWords.fix("hocj",false)==null && restoredWords.node("học")==null && restoredWords.node("@chat học")==null && restoredWords.count("bài")>0,"forget all contexts");
   checkPolicy(Viet.INSTANCE.escaped("ass","as",new Options()),"tone undo");
   checkPolicy(Viet.INSTANCE.escaped("aaa","aa",new Options()),"vowel undo");
   checkPolicy(!Viet.INSTANCE.escaped("khoong","không",new Options()),"normal vowel");
   checkPolicy(!Viet.INSTANCE.escaped("book","book",new Options()),"english");
   checkPolicy(InputPolicy.INSTANCE.update(0f,24,.4f)<=.0081f,"limit edge outlier");
   var ranked=new Habits();ranked.correct("xn","xịn");ranked.correct("xn","xin");ranked.learn("","xin");
   checkPolicy("xin".equals(ranked.fix("xn",false)) && ranked.fix("xn",true)==null,"history breaks tie only for suggestions");
   checkPolicy(Trail.Companion.alike("nhuwgn","nhưng"),"manual swap + telex");
  }
  n++;if(full.repair("Trogn",full.show("Trogn",new Options()),new Options(),model,"anh","",false)!=null){fail++;System.out.println("proper name changed");}
  for(var e:Fixes.INSTANCE.phraseEntries())for(String w:e.getSecond().split(" ")){n++;if(!full.known(w)){fail++;System.out.println("phrase "+e);}}
  n++;if(!"ngưỡng".equals(full.repair("nguowrng","ngưởng",new Options(),model,"tín","",false))||!"đối".equals(Fixes.INSTANCE.phrase("đới","với").getFirst()))fail++;
  n++;if(!"bổ sung".equals(Fixes.INSTANCE.phrase("Bổ","xung").getFirst().toLowerCase()+" "+Fixes.INSTANCE.phrase("Bổ","xung").getSecond()))fail++;
  for(String x:"xinchaof=(xin, chào) camrown=(cảm, ơn) xinbchaof=(xin, chào) khoongbieets=(không, biết) facebook=null samsung=null tieengs=null".replace(", ",",").split(" ")){
   var a=x.split("=");n++;var got=String.valueOf(full.split(a[0],full.show(a[0],new Options()),new Options(),model,"","")).replace(", ",",");
   if(!got.equals(a[1])){fail++;System.out.println("split "+x+" "+got);}
  }
  for(String x:"tín|ngưởng|null có|thẻ|null tôi|muốn|null xin|chào|null chiến|dịch|null".split(" ")){
   var a=x.split("\\|");n++;var got=full.context(a[1],model,a[0],"",600.0);
   if(!String.valueOf(got).equals(a[2])){fail++;System.out.println("context "+x+" "+got);}
  }
  for(String x:"củng|không|cũng tôi|là|null nghĩ|gì|null nghỉ|học|null".split(" ")){
   var a=x.split("\\|");n++;var got=full.review(a[0],a[1],model,"",600.0);
   if(!String.valueOf(got).equals(a[2])){fail++;System.out.println("review "+x+" "+got);}
  }
  n++;if(!"không".equals(Fixes.INSTANCE.teen("ko"))||Fixes.INSTANCE.teen("không")!=null)fail++;
  n++;habits.learn("a","sẻ");habits.learn("a","sẻ");if(!habits.uses("a","sẻ")||habits.uses("a","sẽ"))fail++;
  n++;if(!all(plain.next(List.of("tôi","không"),"",5)).contains("thể")){fail++;System.out.println(plain.next(List.of("tôi","không"),"",5));}
  for(String w:List.of("phím","vuốt","ơn")){n++;if(plain.next(List.of(w),"",5).size()<4){fail++;System.out.println("next "+w+plain.next(List.of(w),"",5));}}
  for(var e:plain.next(List.of(),"tiế",3).entrySet()){n++;if(!e.getValue().startsWith("tiế")){fail++;System.out.println(e);}}
  ClipRules rules=ClipRules.INSTANCE;
  for(String[] sample:new String[][]{
   {"012345","012345"},{"Mã xác nhận 682941","682941"},{"OTP: 0999","0999"},
   {"OTP 123456 hoặc 567890",null},{"Mật khẩu abc12345",null},{"Năm 2026",null},
   {"123456789",null},{"Xin chào",null}
  }){
   n++;
   if(!Objects.equals(rules.otp(sample[0]),sample[1])){fail++;System.out.println("OTP case "+n);}
  }
  for(String value:new String[]{"123456","OTP 123456","mật khẩu cá nhân","Năm 2026","api_key=test","verification code: 000000"}){
   n++;
   if(!rules.sensitive(value)){fail++;System.out.println("Clipboard filter case "+n);}
  }
  n++;
  if(rules.sensitive("Xin chào Việt Nam"))fail++;
  for(String url:List.of("https://example.org/?token=demo","https://example.org/#id_token=demo","https://user:demo@example.org","https://example.org/reset-password/demo","https://example.org/?code=demo"))
   checkPolicy(rules.sensitive(url)&&rules.clip(url,1L,true,true)==null,"private link");
  checkPolicy(!Fixes.INSTANCE.getWords().containsKey("củng") && Fixes.INSTANCE.phrase("củng","cố")==null,"củng cố");
  for(String pair:List.of("Củng không=Cũng không","Hổ trợ=Hỗ trợ","trã lời=trả lời","chuyễn khoản=chuyển khoản","gữi lại=gửi lại")){
   var part=pair.split("[ =]");var answer=Fixes.INSTANCE.phrase(part[0],part[1]);
   checkPolicy(answer!=null && (answer.getFirst()+" "+answer.getSecond()).equals(pair.split("=")[1]),pair);
  }
  // Dấu gõ ở bất kỳ chỗ nào trong từ, và tự thêm dấu mũ khi vần bắt buộc có.
  test(new Options(),"doio=dôi dieue=diêu dieueds=điếu loixo=lỗi thaysa=thấy quayaf=quầy khoio=khôi downgd=đơng vietj=việt nguyenx=nguyễn benhj=bệnh luanj=luận hieuer=hiểu dduocjw=được duowcjd=được dduocwj=được dduowcj=được");
  for(String x:"last|người|lát there|có|thể last|first|last there|is|there".split(" ")){
   var a=x.split("\\|");n++;var got=Viet.INSTANCE.render(a[0],new Options(),a[1]);
   if(!got.equals(a[2])){fail++;System.out.println("english "+x+" "+got);}
  }
  // Mọi âm tiết trong từ điển đều lấy lại được phím gõ, để sửa tiếp chữ đã viết và xóa từng chữ cái.
  int lost=0;
  for(String w:full.words())if(w.chars().allMatch(Character::isLetter)){n++;if(Viet.INSTANCE.keys(w,new Options())==null){lost++;if(lost<30)System.out.println("keys "+w);}}
  if(lost>40)fail++;
  for(String w:"Tiếng ĐƯỜNG Đ tiế ngườ quyể".split(" ")){n++;if(Viet.INSTANCE.keys(w,new Options())==null){fail++;System.out.println("keys "+w);}}
  for(String x:"482915|CODE|482 915;Mã xác thực của bạn là 482915|CODE|482 915;https://www.example.com/a?b=1|LINK|example.com;0900000123|PHONE|0900 000 123;0900 000 123|PHONE|0900 000 123;Họp lúc 8 giờ năm 2026|TEXT|Họp lúc 8 giờ năm 2026;a\n b|TEXT|a b;250000|CODE|250 000;1500|TEXT|1500;mật khẩu abc12345|null|;abc12345|null|;4111 1111 1111 1111|null|".split(";")){
   var a=x.split("\\|",-1);n++;var got=rules.clip(a[0],1L,true,true);
   String kind=got==null?"null":got.getKind().toString();
   if(!kind.equals(a[1])||got!=null&&!got.getLabel().equals(a[2])){fail++;System.out.println("clip "+x+" "+kind+(got==null?"":" "+got.getLabel()));}
  }
  n++;if(!rules.clip("Mã xác thực của bạn là 482915",1L,true,true).getText().equals("482915")||rules.clip("482915",1L,false,true)!=null||rules.clip("xin chào",1L,true,false)!=null)fail++;
  // VNI.
  var vni=new Options(0,false,false,false,false,true,true);
  test(vni,"tie6ng1=tiếng tieng61=tiếng Viet65=Việt viet5=việt D9uong72=Đường duong972=đường nguoi72=người nguo7i2=người VIET65=VIỆT hoa2=hòa hoa8c5=hoặc mua7=mưa thuo73=thuở d9i=đi an8=ăn goo2ng=goòng a11=a1 a12=à a10=a was=was tooi=tooi tu7o7ng2=tường soo1c=soóc mp3=mp3 huong71=hướng quyet61=quyết d99=d9");
  test(new Options(0,false,false,false,true,true,true),"hoa2=hoà");
  int bad=0;
  for(String w:full.words())if(w.chars().allMatch(Character::isLetter)){n++;if(Viet.INSTANCE.keys(w,vni)==null){bad++;if(bad<20)System.out.println("vni "+w);}}
  if(bad>25)fail++;
  for(String x:"covid19=covid19 a11=a1 viet65=việt nam=nam mp3=mp3".split(" ")){var a=x.split("=");n++;var got=full.show(a[0],vni);if(!got.equals(a[1])){fail++;System.out.println("vni show "+x+" "+got);}}
  n++;if(!"tieengs".equals(Viet.INSTANCE.keys("tiếng",new Options()))||!"tie6ng1".equals(Viet.INSTANCE.keys("tiếng",vni)))fail++;
  var english=new English(Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  n++;if(!english.predictions("hel",3).containsValue("help")||!english.predictions("Mee",3).containsValue("Meet")){fail++;System.out.println(english.predictions("hel",3)+" "+english.predictions("Mee",3));}
  for(String x:"becuase=because meetting=meeting tomorow=tomorrow hello=null".split(" ")){var a=x.split("=");n++;var got=String.valueOf(english.fix(a[0]));if(!got.equals(a[1])){fail++;System.out.println("en "+x+" "+got);}}
  for(String w:"hel wor meet prog down".split(" ")){n++;if(!full.sounds(w,full.show(w,new Options()),"")){fail++;System.out.println("not english "+w+" "+full.show(w,new Options()));}}
  for(String w:"tien nguo thuong kh com xin ngh".split(" ")){n++;if(full.sounds(w,full.show(w,new Options()),"")){fail++;System.out.println("english "+w);}}
  for(String[] x:new String[][]{{"cảm",""},{"việt",""},{"không","tôi"},{"chúng",""},{"bây",""},{"thành","" },{"học",""},{"tại","" },{"là","tôi"},{"có","tôi"},{"xin",""},{"bao",""},{"làm","đang"},{"hôm",""},{"ngày","mỗi"},{"thế",""},{"gia",""},{"điện",""},{"chào","xin"},{"biết","không"},{"yêu","anh"},{"đi","tôi"},{"ăn",""}}){
   String got=x[0]+join(plain.more(x[1].isEmpty()?List.of(x[0]):List.of(x[1],x[0]),.3));n++;
   if(got.split(" ").length>3||!got.startsWith(x[0])){fail++;}
   System.out.println("cụm: "+x[1]+" | "+got);
  }
  n++;if(!"ơn".equals(plain.more(List.of("cảm"),.3).get(0))||!"giờ".equals(plain.more(List.of("bây"),.3).get(0))){fail++;System.out.println("extend");}
  // Gõ ba lần là cụm riêng của người dùng thắng dữ liệu chung.
  var own=new Habits();
  for(int i=0;i<3;i++){own.learn(List.of(),"tối");own.learn(List.of("tối"),"nay");own.learn(List.of("tối","nay"),"đá");own.learn(List.of("tối","nay","đá"),"phủi");}
  n++;var said=new Guess(model,own,"",w->true).more(List.of("tối","nay"),.3);if(!List.of("đá","phủi").equals(said)){fail++;System.out.println("own phrase "+said);}
  // Xóa đi thì quên.
  own.forget(List.of("tối","nay"),"đá","");own.forget(List.of("tối","nay"),"đá","");own.forget(List.of("tối","nay"),"đá","");
  n++;said=new Guess(model,own,"",w->true).more(List.of("tối","nay"),.3);if(said!=null&&said.contains("đá")){fail++;System.out.println("forget "+said);}
  // Sửa cùng một lỗi hai lần thì tự đổi, bấm xóa để giữ thì thôi.
  own.correct("tiegn","tiếng");n++;if(own.fix("tiegn",true)!=null||!"tiếng".equals(own.fix("tiegn",false)))fail++;
  own.correct("tiegn","tiếng");own.correct("cmnr","con mẹ nó");n++;if(!"tiếng".equals(own.fix("tiegn",true)))fail++;
  var again=new Habits();again.restore(own.encode());n++;if(!"tiếng".equals(again.fix("tiegn",true))){fail++;System.out.println("fix restore");}
  own.keep("tiegn");n++;if(own.fix("tiegn",false)!=null||own.correct("tiegn","tiếng"))fail++;
  for(int i=0;i<3;i++){own.learn(List.of(),"đi");own.learn(List.of("đi"),"làm");own.learn(List.of("đi","làm"),"về");}
  n++;if(!"đi làm về".equals(own.expand("dlv"))){fail++;System.out.println("expand "+own.expand("dlv"));}
  // Mỗi loại ứng dụng một giọng.
  var two=new Habits();for(int i=0;i<8;i++){two.learn(List.of("cảm","ơn"),"mày","c");two.learn(List.of("cảm","ơn"),"quý","m");}
  n++;if(!new Guess(model,two,"c",w->true).next(List.of("cảm","ơn"),"",1).containsValue("mày")||!new Guess(model,two,"m",w->true).next(List.of("cảm","ơn"),"",1).containsValue("quý")){fail++;System.out.println("kinds");}
  // Tệp học của bản cũ vẫn đọc được, bảng đầy thì tự bớt.
  var old=new Habits();old.restore("đi\t5\nđi nhậu\t4\n=canva\t1");n++;if(!old.uses("đi","nhậu")||!old.kept("canva"))fail++;
  var full2=new Habits();var some=Files.readAllLines(Path.of("src/main/assets/am-tiet.txt"));var dice=new java.util.Random(1);
  long t0=System.nanoTime();for(int i=0;i<30000;i++)full2.learn(List.of(some.get(dice.nextInt(900)),some.get(dice.nextInt(900))),some.get(dice.nextInt(900)));
  int lines=full2.encode().split("\n").length;n++;if(lines>24100){fail++;System.out.println("limit "+lines);}
  System.out.println("học 30000 từ: "+(System.nanoTime()-t0)/1000000+" ms, "+lines+" dòng, "+full2.encode().length()/1024+" KB");
  // Dấu vết để rút lại từ đã xóa.
  var trail=new Trail();trail.add(List.of(),"tôi");trail.add(List.of("tôi"),"dang");
  n++;if(!trail.removed(List.of("tôi")).isEmpty())fail++;
  trail.setErased(true);var gone=trail.removed(List.of("tôi"));n++;if(gone.size()!=1||!gone.get(0).getWord().equals("dang")){fail++;System.out.println("trail");}
  for(String x:"tiegn=tiếng=true khogn=không=true đẹp=xấu=false kho=khi=true nhà=trường=false".split(" ")){var a=x.split("=");n++;if(Trail.Companion.alike(a[0],a[1])!=Boolean.parseBoolean(a[2])){fail++;System.out.println("alike "+x);}}
  // Sao lưu.
  var pack=Backup.INSTANCE.pack(Map.of("input",1,"kinds",true,"pairs","ko=không\na\\n=b","photo",true),own.encode());
  var sealed=Backup.INSTANCE.seal(pack,"thử123");var opened=Backup.INSTANCE.unpack(Backup.INSTANCE.open(sealed,"thử123"));
  n++;if(!opened.getHabits().equals(own.encode())||!"ko=không\na\\n=b".equals(opened.getPrefs().get("pairs"))||opened.getPrefs().containsKey("photo")){fail++;System.out.println("backup "+opened.getPrefs());}
  n++;try{Backup.INSTANCE.open(sealed,"sai");fail++;System.out.println("backup password");}catch(Exception e){if(!(e instanceof javax.crypto.AEADBadTagException))fail++;}
  n++;if(Backup.INSTANCE.open("không phải tệp sao lưu, chỉ là một đoạn chữ dài hơn mức tối thiểu".getBytes(),"x")!=null)fail++;
  var typing=new Lexicon(Files.readAllLines(Path.of("src/main/assets/am-tiet.txt")),Files.readAllLines(Path.of("src/main/assets/en-common.txt")));
  // Gõ xong chữ trơn rồi mới bỏ dấu, theo mọi thứ tự. Dấu < là phím xóa.
  for(String x:("duocdwj duocdjw duocwdj duocwjd duocjdw duocjwd dduocwj dduocjw dduowcwj duowwcdj duocwwjd dduwowcj uwowcs=ước uocwws=ước thuongwwf=thường nguoiwf=người muonwj=mượn vietej=việt tiengse=tiếng "+
    "ooooo=oooo eeeee<<=ee duocwjk=dượck duocwjk<=dược google<<<=goo boook=book khoongooo<<<=khong xooong=xoong mooocs=moóc vinfast=vinfast").split(" ")){
   String[] a=x.split("=");n++;var got=typed(typing,a[0],false);if(!got.equals(a.length>1?a[1]:"được")){fail++;System.out.println(x+" typed "+got);}}
  for(String x:"duoc795 duoc579 d9uoc75 duoc7795 d9uoc577 uoc71=ước thuong772=thường doong29=đoòng".split(" ")){
   String[] a=x.split("=");n++;var got=typed(typing,a[0],true);if(!got.equals(a.length>1?a[1]:"được")){fail++;System.out.println(x+" typed "+got);}}
  typed(typing,"ooooooo<<<<<<",false);typed(typing,"uwwww<<<<",false);typed(typing,"aasssx<<<<",false);
  for(String x:new String[]{"chào anh dấu phẩy em khỏe không dấu chấm hỏi|Chào anh, em khỏe không?","tám giờ dấu chấm mai gặp|Tám giờ. Mai gặp","một xuống dòng hai|Một\nHai","chấm điểm|Chấm điểm"}){
   var a=x.split("\\|");n++;var got=Spoken.INSTANCE.clean(a[0],true);if(!got.equals(a[1])){fail++;System.out.println("spoken "+got);}}
  for(String x:new String[]{"Hôm nay trời đẹp...|Hôm nay trời đẹp","Chào anh, dấu phẩy, em khỏe không? Dấu chấm hỏi.|Chào anh, em khỏe không?","Một. Xuống dòng. Hai.|Một\nHai.","Dấu vết còn đó.|Dấu vết còn đó."}){
   var a=x.split("\\|");n++;var got=Spoken.INSTANCE.clean(Heard.INSTANCE.tidy(a[0]),true);if(!got.equals(a[1])){fail++;System.out.println("heard "+got);}}
  for(String x:"Đi ăn cơm=đi ăn cơm|Hà Nội mưa=Hà Nội mưa|TP này=TP này|Ừ=ừ".split("\\|")){var a=x.split("=");n++;var got=Heard.INSTANCE.midway(a[0]);if(!got.equals(a[1])){fail++;System.out.println("midway "+got);}}
  n++;if(!Heard.INSTANCE.open("xin chào ")||Heard.INSTANCE.open("Xong. ")||Heard.INSTANCE.open("")||Heard.INSTANCE.open("a\n")){fail++;System.out.println("open");}
  n++;if(!FlowCurve.INSTANCE.fresh("Xin chào","Xin chào các bạn").toString().equals("[các, bạn]")||!FlowCurve.INSTANCE.fresh("lục địa tươi","lục địa tương").isEmpty()||!FlowCurve.INSTANCE.fresh("","").isEmpty()||FlowCurve.INSTANCE.fresh("","Ừ").size()!=1){fail++;System.out.println("flow fresh");}
  n++;if(GleamCurve.INSTANCE.x(0f)!=-20f||GleamCurve.INSTANCE.x(1f)!=20f||GleamCurve.INSTANCE.gap(0f)!=5000L||GleamCurve.INSTANCE.gap(1f)!=9000L){fail++;System.out.println("gleam");}
  n++;if(!FlowCurve.INSTANCE.after("Một hai. Ba bốn","Một hai.").equals("Ba bốn")||!FlowCurve.INSTANCE.after("Một hai","Một hai ba.").isEmpty()||FlowCurve.INSTANCE.from("Thông thường việc đi","Thông thường, việc đi qua")!=21){fail++;System.out.println("flow after");}
  n++;if(FlowCurve.INSTANCE.from("Xin","Xin chào")!=3||FlowCurve.INSTANCE.from("Châu,","Châu Âu là")!=4||FlowCurve.INSTANCE.from("lục địa đ","lục đại")!=7||FlowCurve.INSTANCE.from("","Xin")!=0){fail++;System.out.println("flow from");}
  n++;if(FlowCurve.INSTANCE.fit(.72f,75f,100f)!=.75f||FlowCurve.INSTANCE.fit(.72f,-40f,100f)!=.72f||FlowCurve.INSTANCE.fit(.72f,9f,0f)!=.72f){fail++;System.out.println("flow fit");}
  n++;var spots=FlowCurve.INSTANCE.spots(java.util.List.of(30f,30f,30f),10f,0f,20f,5f,0f,80f,true,true);
  if(spots.get(0).getFirst()!=15f||spots.get(1).getFirst()!=50f||spots.get(2).getFirst()!=0f||spots.get(2).getSecond()!=20f){fail++;System.out.println("flow spots "+spots);}
  n++;spots=FlowCurve.INSTANCE.spots(java.util.List.of(200f,30f),0f,0f,20f,5f,0f,80f,true,false);if(spots.get(0).getSecond()!=0f||spots.get(1).getSecond()!=20f){fail++;System.out.println("flow long "+spots);}
  for(String x:"con đĩ|cái lồn|con cặc|thằng chó".split("\\|")){var a=x.split(" ");n++;var got=typing.context(a[1],model,a[0],"",50.0);if(got!=null){fail++;System.out.println(x+" context "+got);}}
  n++;if(!FixMorph.INSTANCE.keep("tiegn","tiếng").toString().equals("[(0, 0), (1, 1), (4, 3)]")){fail++;System.out.println(FixMorph.INSTANCE.keep("tiegn","tiếng"));}
  var policy=InputPolicy.INSTANCE;
  // Mặt cười ở cuối chữ, và những chỗ không phải mặt cười.
  for(String[] t:new String[][]{{"haha:))",":))","😂"},{"vui quá :)))))",":)))))","😂"},{"ok :)",":)","🙂"},{":)",":)","🙂"},{"haha:)))))",":)))))","😂"},{"TT_TT","TT_TT","😭"},{"=))","=))","😂"},{"buồn :(",":(","🙁"},{":((",":((","😭"},{":'(",":'(","😭"},{"ghê :v",":v","😆"},{":D",":D","😃"},{"yêu <3","<3","❤️"},{"^^","^^","😊"},{"T_T","T_T","😭"},{"-_-","-_-","😑"},{";)",";)","😉"},{":3",":3","😺"}}){
   n++;var f=Faces.INSTANCE.find(t[0]);if(f==null || !f.getFirst().equals(t[1]) || !f.getSecond().get(0).equals(t[2])){fail++;System.out.println("face "+t[0]+" "+f);}
  }
  for(String t:new String[]{"","http://","12:30",":(( ","10:D","(a)","10:3","f(x)","ví dụ:","a-b-","số 3","Dv","1)",":)) "}){n++;if(Faces.INSTANCE.find(t)!=null){fail++;System.out.println("not face "+t);}}
  // Tính nhanh: {chữ trước con trỏ, kết quả}. "-" là không được hiện gì.
  for(String x:("250*4=|1.000;250k x 3 =|750k;1.500.000/3=|500.000;15% của 200k=|30k;15% x 200=|30;10/4=|2,5;10/3=|3,3333;1,5*2=|3;1.5*2=|3;(2+3)*4=|20;2+3*4=|14;-5+3=|-2;2*-3=|-6;3-10=|-7;"
   +"1tr+500k=|1,5tr;1 triệu + 500k=|1,5 triệu;250k/50k=|5;250k:2=|125k;100÷8=|12,5;100×3=|300;Tổng: 250*4=|1.000;tiền là 250k*4 =|1.000k;mua 3 250*4=|-;- 250*4=|1.000;0,1+0,2=|0,3;"
   +"999999999999999*999=|998.999.999.999.999.001;5-5=|0;1.000.000-1=|999.999;12:30=|0,4;25/12=|2,0833;0.125*8=|1;250K x 2=|500K;Xin chào 2x3=|6;"
   +"250*4|-;5=|-;=|-;|-;5/0=|-;5/(3-3)=|-;250k+50=|-;1,500*2=|-;0987654321+1=|-;abc=|-;a=|-;f(x)=|-;x=|-;2+=|-;(2+3=|-;2+3)=|-;5k*3k=|-;2+3=5+4=|-;y-5+3=|-;a - 5+3=|-;25/12|-;12:30|-;"
   +"0912 345 678=|-;1..2+3=|-;1.50.0+1=|-;((((((((((=|-;250km*2=|-;3 x 4x=|-;==|-;a*b=|-;100-10%=|-;50%=|-").split(";")){
   String[] t=x.split("\\|",-1);n++;String got=Calc.INSTANCE.find(t[0],false);if(!(got==null?"-":got).equals(t[1])){fail++;System.out.println("calc "+t[0]+" "+got);}}
  // Hiện kết quả ngay khi gõ xong số cuối, chưa cần dấu bằng.
  for(String x:"25*4|100;25 x 4|100;250k x 3|750k;12+30|42;Tổng 5*6|30;100 - 30|70;100 / 4|25;15% của 200|30;(2+3)*4|20;2026-12-30|-;30/12/2026|-;1/2|-;090-123-4567|-;8-17|-;12:30|-;24/7|-;25*|-;25|-;+84901234567|-;25*4=|-;8 - 10|-;tầng 2 - 3|-;7:30 - 9|-;10/12 - 15|-;lúc 7 : 3|-;10 / 12|-;30 / 12 / 2026|-;500 - 120 - 80|300;abc*4|-;5/0|-;xin 3|-".split(";")){
   String[] t=x.split("\\|",-1);var got=Calc.INSTANCE.early(t[0],false);checkPolicy((got==null?"-":got.getSecond()).equals(t[1]),"early "+t[0]+" "+got);}
  addresses();quicks();
  {
   // Chuỗi ngẫu nhiên: không văng, không chậm.
   var random=new Random(75);String bits="0123456789.,+-*x×/÷:()%k tr=củatriệu\n";long began=System.nanoTime();
   for(int i=0;i<60000;i++){var s=new StringBuilder();for(int j=random.nextInt(80);j>0;j--)s.append(bits.charAt(random.nextInt(bits.length())));s.append('=');
    try{Calc.INSTANCE.find(s.toString(),i%2==0);}catch(Throwable e){fail++;System.out.println("calc crash "+s+" "+e);break;}}
   n++;long took=(System.nanoTime()-began)/1000000;if(took>8000){fail++;System.out.println("calc slow "+took);}
   n++;if(Calc.INSTANCE.find("1+".repeat(40)+"1=",false)!=null){fail++;System.out.println("calc long");}
   n++;if(Calc.INSTANCE.find("5+3=",true)!=null){fail++;System.out.println("calc cut");}
  }
  // Emoji theo từ: {các từ cuối câu, đã gõ xong chữ cuối chưa, emoji đầu}.
  for(String x:"sinh nhật|0|🎂;chúc mừng sinh nhật|0|🎂;cà phê|0|☕;uống cà phê|1|☕;buồn|0|😢;cảm ơn|1|🙏;Sinh Nhật|1|🎂;hoa|0|-;hoa|1|🌹;hòa|1|-;mua|1|-;mưa|0|🌧️;ma|0|-;ma|1|-;mà|1|-;sinh|1|-;nhật|1|-;tau hoa|0|-;tàu hoả|1|🚆;gia đình|1|👨‍👩‍👧;việt nam|1|🇻🇳;không đồng ý|1|👎;anh em buồn ngủ|1|🥱;xe|1|-".split(";")){
   String[] t=x.split("\\|");n++;var got=WordIcons.INSTANCE.find(Arrays.asList(t[0].split(" ")),t[1].equals("1"));if(!(got.isEmpty()?"-":got.get(0)).equals(t[2])){fail++;System.out.println("icon "+x+" "+got);}}
  n++;if(WordIcons.INSTANCE.getSize()<120 || WordIcons.INSTANCE.getSize()>600){fail++;System.out.println("icon count "+WordIcons.INSTANCE.getSize());}
  for(var e:WordIcons.INSTANCE.all().entrySet()){n++;if(e.getValue().size()!=2){fail++;System.out.println("icon pair "+e);}}
  // Câu đang gõ và lúc nên mời thêm dấu.
  for(String[] t:new String[][]{{"Chào em. toi nay di ","toi nay di "},{"toi nay di","toi nay di"},{"gia 1.500 dong","gia 1.500 dong"},{"di khong?","di khong?"},{"di khong? ",""},{"a\nmai di hoc","mai di hoc"},{"  mai di","mai di"},{"thôi... mai di","mai di"}}){
   n++;var got=Phrase.INSTANCE.last(t[0],false);if(!got.equals(t[1])){fail++;System.out.println("phrase "+t[0]+" ["+got+"]");}}
  n++;if(!Phrase.INSTANCE.last("bcd mai di hoc",true).equals("mai di hoc")){fail++;System.out.println("phrase cut");}
  kotlin.jvm.functions.Function1<String,Boolean> viet=w->!model.same(w).isEmpty() || w.length()==1;
  checkPolicy("không".equals(Fixes.INSTANCE.getWords().get("khônh")) && "bàn phím".equals(Fixes.INSTANCE.getWords().get("bànphím")),"new corrections");
  var versions=ReleaseVersion.INSTANCE;
  checkPolicy(versions.compare("v0.10.0","0.9.9")>0 && versions.compare("v0.9.0","0.9.0")==0 && versions.compare("v0.7.10","0.9.0")<0,"release order");
  try{versions.compare("v0.9.1-beta","0.9.0");checkPolicy(false,"reject beta");}catch(IllegalArgumentException ok){}
  var restore=new Restore(model);
  checkPolicy("tôi đang làm việc".equals(restore.mixed("toi ddang lam viec")),"mixed sentence "+restore.mixed("toi ddang lam viec"));
  checkPolicy(restore.mixed("a@homnay.com https://ddang.net")==null,"preserve contacts");
  for(String x:"toi nay di|1;toi nay|0;tối nay đi ăn|0;toi nay di an không|1;let us meet tomorrow please|0;the quick brown fox|0;chieu nay hop luc 3 gio|1".split(";")){
   String[] t=x.split("\\|");n++;if((restore.bare(t[0],3) && Phrase.INSTANCE.viet(t[0],viet))!=t[1].equals("1")){fail++;System.out.println("bare "+x);}}
  for(String[] t:new String[][]{{"toi nay di an khong","tối nay đi ăn không"},{"MAI DI LAM","MAI ĐI LÀM"},{"mai 8h gap o quan ca phe www.abc.vn nhe ban@gmail.com","mai 8h gặp ở quán cà phê www.abc.vn nhé ban@gmail.com"},
    {"ok shop oi con hang ko","ok shop ơi còn hàng ko"},{"hôm nay troi dep qua","hôm nay trời đẹp quá"},{"xin chào","-"},{"","-"},{"   ","-"},{"me oi con ve toi noi roi a","mẹ ơi con về tôi nói rồi à"},{"🙂 vui qua di","🙂 vui quá đi"}}){
   n++;String got=restore.line(t[0]);if(!(got==null?"-":got).equals(t[1])){fail++;System.out.println("restore "+t[0]+" -> "+got);}}
  // Dù chọn từ nào cũng chỉ được đổi dấu: bỏ dấu đi phải ra đúng bản gốc.
  for(String s:new String[]{"Hom nay TROI dep qua, minh di choi nhe! @an_nguyen http://a.vn/hoc 3kg","mai  gap\tnhau o quan ca phe Nguyen Du\nroi ve"}){
   n++;String got=restore.line(s);if(got==null || !Marks.INSTANCE.plain(got).equals(s)){fail++;System.out.println("restore keep "+s+" -> "+got);}}
  // {màn rộng, nổi, bố cục, một tay, phần trăm mong đợi}: 2 lệch trái, 3 lệch phải.
  for(int[] t:new int[][]{{0,0,0,0,0},{0,0,1,0,0},{0,0,2,0,-20},{0,0,3,0,20},{0,0,0,1,-22},{0,0,0,2,22},{0,0,2,1,-22},{0,0,3,1,-22},{0,0,2,2,22},
    {1,0,0,0,0},{1,0,2,0,-20},{1,0,3,0,20},{1,0,0,1,0},{1,0,3,1,20},{0,1,1,1,0},{0,1,1,2,0},{0,1,2,0,0}}){
   n++;if(policy.lean(t[0]==1,t[1]==1,t[2],t[3])!=t[4]){fail++;System.out.println("lean "+Arrays.toString(t));}
  }
  checkPolicy(policy.noDigits(true,false)&&!policy.noDigits(true,true)&&!policy.noDigits(false,false),"digit row");
  checkPolicy("1".equals(policy.digit('q'))&&"9".equals(policy.digit('o'))&&"0".equals(policy.digit('p'))&&policy.digit('a').isEmpty(),"held digits");
  checkPolicy(policy.editable(0x220000)&&policy.editable(0x1)&&!policy.editable(0x2)&&!policy.editable(0),"editable classes");
  checkPolicy(policy.picker(0,false)&&!policy.picker(0,true)&&policy.picker(1,true)&&!policy.picker(2,false),"picker");
  var idA=policy.appId("c","test.one");var idB=policy.appId("c","test.two");
  checkPolicy(!idA.equals(idB)&&!idA.contains("test.one"),"app ids");
  var profiles=new Habits();
  for(int i=0;i<8;i++){profiles.learn(List.of("cảm","ơn"),"mày",idA);profiles.learn(List.of("cảm","ơn"),"quý",idB);}
  var restored=new Habits();restored.restore(profiles.encode());
  checkPolicy(new Guess(model,restored,idA,w->true).next(List.of("cảm","ơn"),"",1).containsValue("mày"),"app one");
  checkPolicy(new Guess(model,restored,idB,w->true).next(List.of("cảm","ơn"),"",1).containsValue("quý"),"app two");
  checkPolicy(!policy.touchZone(true,true,true,"g").equals(policy.touchZone(true,true,false,"g")),"hands");
  checkPolicy(full.keepEnglish("iPhone",List.of(),false)&&!full.keepEnglish("last",List.of("tôi"),false),"mixed");
  if("1".equals(System.getenv("ZEN_BENCH"))){
   var timings=new ArrayList<Long>();
   var options=new Options();
   int checksum=0;
   for(int round=0;round<36;round++){
    for(String word:"tieengs ddwuoocj nghieenng khoogn vieettj hello truowngf thuowng laanh xnnchao".split(" ")){
     for(int end=1;end<=word.length();end++){
      var part=word.substring(0,end);
      long t=System.nanoTime();
      var value=full.show(part,options,"xin",true);
      checksum+=plain.next(List.of("xin"),value,4).size();
      if(value.length()>=2){
       var fix=full.repair(part,value,options,model,"xin","",false);
       if(fix==null)checksum+=full.suggest(value,model,"xin","").size();
      }
      if(round>=6)timings.add(System.nanoTime()-t);
     }
    }
   }
   Collections.sort(timings);
   System.out.printf(Locale.ROOT,"BENCH samples=%d median=%.3fms p95=%.3fms p99=%.3fms checksum=%d%n",
     timings.size(),timings.get(timings.size()/2)/1e6,timings.get(timings.size()*95/100)/1e6,timings.get(timings.size()*99/100)/1e6,checksum);
  }
  flicks();
  suggests(full,model);
  System.out.println(n+" tests, "+fail+" failures");
  if(fail>0)System.exit(1);
 }
}
