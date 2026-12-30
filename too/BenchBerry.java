import java.util.*;
import java.nio.file.*;
import vn.labansung.*;
class BenchBerry {
 static List<String> read(String f)throws Exception{return Files.readAllLines(Path.of("src/main/assets/"+f+".txt"));}
 public static void main(String[] args)throws Exception{
  var m=new WordModel(n->{try{return Files.newInputStream(Path.of("src/main/assets",n));}catch(Exception e){throw new RuntimeException(e);}});
  var data=List.of("tooi","tiegn","nghieng","khong","vieet","nhuwgn","dc","truong","xuyt","ddwuocj","ngay","tieng");
  long[][] init=new long[2][15],latency=new long[2][15];int sum=0;
  for(int i=-8;i<15;i++)for(int k=0;k<2;k++){
   int j=(i+k)&1;long start=System.nanoTime();
   var lex=new Lexicon(read("am-tiet"),read("en-common"),j==0?List.of():read("berry-vi"));
   long t=System.nanoTime();
   for(int z=0;z<20;z++)for(var w:data)sum+=lex.suggest(w,m,"tôi","").size();
   if(i>=0){init[j][i]=t-start;latency[j][i]=(System.nanoTime()-t)/(20*data.size());}
  }
  for(int j=0;j<2;j++){Arrays.sort(init[j]);Arrays.sort(latency[j]);System.out.println("XT9="+j+" median_init_ms="+init[j][7]/1e6+" median_suggest_us="+latency[j][7]/1e3);}
  System.out.println(sum);
 }
}
