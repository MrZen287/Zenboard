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
    String resume=literal?Viet.INSTANCE.continuePartial(shown,c,o):null;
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
  class Q{String at(String raw,Touches t,String... before){
   var a=ask(raw,lex.show(raw,new Options(),"",true),model,false,before);
   return s.repaired(new Ask(a.getRaw(),a.getShown(),a.getPrevious(),a.getBefore(),a.getContext(),a.getOptions(),false,false,true,false,false,"",true,true,false,false,false,model,t,sp));}}
  var q=new Q();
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
 public static void main(String[] args)throws Exception{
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
  var prior=com.viettelex.keyboard.TelexKeyPrior.Companion.warmUp();
  var boxes=List.of(new com.viettelex.keyboard.KRect(0,0,34,42),new com.viettelex.keyboard.KRect(40,0,74,42));
  char[] gh={'g','h'};
  for(float x:new float[]{57f,41f}){
   n++;int got=com.viettelex.keyboard.TouchTarget.INSTANCE.choose(new com.viettelex.keyboard.KPoint(x,21f),boxes,gh,1,prior.forRaw("khon"),com.viettelex.keyboard.TouchTarget.INSTANCE.getDEFAULT());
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
  n++;if(InputPolicy.INSTANCE.offset(.3f,12)!=0f || InputPolicy.INSTANCE.offset(.3f,30)!=.12f)fail++;
  n++;if(!InputPolicy.INSTANCE.protectedName("Laanh","anh") || !InputPolicy.INSTANCE.protectedName("iPhone",""))fail++;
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
  for(String x:"con đĩ|cái lồn|con cặc|thằng chó".split("\\|")){var a=x.split(" ");n++;var got=typing.context(a[1],model,a[0],"",50.0);if(got!=null){fail++;System.out.println(x+" context "+got);}}
  n++;if(!FixMorph.INSTANCE.keep("tiegn","tiếng").toString().equals("[(0, 0), (1, 1), (4, 3)]")){fail++;System.out.println(FixMorph.INSTANCE.keep("tiegn","tiếng"));}
  var policy=InputPolicy.INSTANCE;
  // Mặt cười ở cuối chữ, và những chỗ không phải mặt cười.
  for(String[] t:new String[][]{{"haha:))",":))","😂"},{"vui quá :)))))",":)))))","😂"},{"ok :)",":)","🙂"},{":)",":)","🙂"},{"haha:)))))",":)))))","😂"},{"TT_TT","TT_TT","😭"},{"=))","=))","😂"},{"buồn :(",":(","🙁"},{":((",":((","😭"},{":'(",":'(","😭"},{"ghê :v",":v","😆"},{":D",":D","😃"},{"yêu <3","<3","❤️"},{"^^","^^","😊"},{"T_T","T_T","😭"},{"-_-","-_-","😑"},{";)",";)","😉"},{":3",":3","😺"}}){
   n++;var f=Faces.INSTANCE.find(t[0]);if(f==null || !f.getFirst().equals(t[1]) || !f.getSecond().get(0).equals(t[2])){fail++;System.out.println("face "+t[0]+" "+f);}
  }
  for(String t:new String[]{"","http://","12:30",":(( ","10:D","(a)","10:3","f(x)","ví dụ:","a-b-","số 3","Dv","1)",":)) "}){n++;if(Faces.INSTANCE.find(t)!=null){fail++;System.out.println("not face "+t);}}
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
