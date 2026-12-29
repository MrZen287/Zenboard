package vn.labansung

/** Lỗi hay gặp, đã biết chắc cách viết đúng. */
object Fixes {
 val words=mapOf("đưco" to "được","đượv" to "được","đưọc" to "được","khônh" to "không","khôbg" to "không","khômg" to "không","ngườu" to "người","tiếnh" to "tiếng","bànbphím" to "bàn phím","bànphím" to "bàn phím","cảmơn" to "cảm ơn","bâygiờ" to "bây giờ","hômnay" to "hôm nay","khôngbiết" to "không biết","haowcj" to "hoặc","thươgn" to "thương","homnay" to "hôm nay","khongbiet" to "không biết","đwuọc" to "được","khôgn" to "không","khongg" to "không","khogn" to "không","khoongg" to "không","ngừoi" to "người","ngườii" to "người","đựoc" to "được","dcọ" to "đọc","đươc" to "được","đượcc" to "được","tiếgn" to "tiếng","viêt" to "việt","chàoò" to "chào","thnaks" to "thanks","teh" to "the","adn" to "and",
  "nghành" to "ngành","ngiệp" to "nghiệp","ngĩ" to "nghĩ","ngỉ" to "nghỉ","sẳn" to "sẵn","nhửng" to "những")
 // Cụm sai = cụm đúng. Chỉ gồm cụm mà cách viết sai không có nghĩa khác.
 private val phrases="""
nghiem cuu=nghiên cứu
củng không=cũng không;củng vậy=cũng vậy;củng được=cũng được;củng có=cũng có;củng muốn=cũng muốn;củng như=cũng như
hổ trợ=hỗ trợ;trã lời=trả lời;gữi lại=gửi lại;chuyễn khoản=chuyển khoản;đăng kýy=đăng ký;ngày maii=ngày mai
đới với=đối với;bổ xung=bổ sung;bổ xum=bổ sung;chia sẽ=chia sẻ;sữ dụng=sử dụng;xử dụng=sử dụng;xữ lý=xử lý;sử lý=xử lý;xữ lí=xử lí;sử lí=xử lí
suất sắc=xuất sắc;xuất xắc=xuất sắc;suất xắc=xuất sắc;năng xuất=năng suất;sơ xuất=sơ suất;xác xuất=xác suất;sản suất=sản xuất;đề suất=đề xuất
suất hiện=xuất hiện;suất phát=xuất phát;lãi xuất=lãi suất;công xuất=công suất;hiệu xuất=hiệu suất;tần xuất=tần suất;áp xuất=áp suất
sáng lạng=xán lạn;sáng lạn=xán lạn;sắp sếp=sắp xếp;xắp xếp=sắp xếp;xắp sếp=sắp xếp;xúc tích=súc tích;sữa chữa=sửa chữa;sữa lỗi=sửa lỗi;chỉnh sữa=chỉnh sửa
giúp đở=giúp đỡ;giúp dỡ=giúp đỡ;vui vẽ=vui vẻ;mạnh mẻ=mạnh mẽ;sạch sẻ=sạch sẽ;lặng lẻ=lặng lẽ;suy nghỉ=suy nghĩ;nghĩ ngơi=nghỉ ngơi;nghĩ phép=nghỉ phép;nghĩ hưu=nghỉ hưu
cãm ơn=cảm ơn;dể dàng=dễ dàng;dể thương=dễ thương;kỹ niệm=kỷ niệm;kĩ niệm=kỉ niệm;kỷ thuật=kỹ thuật;kỉ thuật=kĩ thuật;kỷ năng=kỹ năng;kỷ sư=kỹ sư;lý lẻ=lý lẽ;có lẻ=có lẽ
chẳng hạng=chẳng hạn;bắt buột=bắt buộc;mổi ngày=mỗi ngày;mổi người=mỗi người;mổi lần=mỗi lần;mổi khi=mỗi khi;nổi buồn=nỗi buồn;nổi đau=nỗi đau;nổi nhớ=nỗi nhớ;nổi sợ=nỗi sợ
nỗi tiếng=nổi tiếng;nỗi bật=nổi bật;hướng dẩn=hướng dẫn;dữ gìn=giữ gìn;giữ dội=dữ dội;giành cho=dành cho;dành giật=giành giật;tranh dành=tranh giành
dấu diếm=giấu giếm;che dấu=che giấu;vô hình chung=vô hình trung;chuẩn đoán=chẩn đoán;tựu chung=tựu trung;cọ sát=cọ xát;phố sá=phố xá;xem sét=xem xét;sót xa=xót xa
thiếu xót=thiếu sót;sai xót=sai sót;sa sỉ=xa xỉ;xa sút=sa sút;chau chuốt=trau chuốt;trao dồi=trau dồi;trau giồi=trau dồi;câu truyện=câu chuyện;nói truyện=nói chuyện;trò truyện=trò chuyện
thăm quan=tham quan;bất trấp=bất chấp;chín mùi=chín muồi;quyển rũ=quyến rũ;lãng mạng=lãng mạn;mãi mê=mải mê;mãi miết=mải miết;rãnh rỗi=rảnh rỗi;rỏ ràng=rõ ràng
giãi quyết=giải quyết;giãi thích=giải thích;giãi pháp=giải pháp;thư giản=thư giãn;đơn giãn=đơn giản;hổ trợ=hỗ trợ;đảm bão=đảm bảo;bão vệ=bảo vệ;trãi nghiệm=trải nghiệm;trãi qua=trải qua
cởi mỡ=cởi mở;mỡ cửa=mở cửa;mỡ rộng=mở rộng;bửa ăn=bữa ăn;bửa sáng=bữa sáng;bửa trưa=bữa trưa;bửa tối=bữa tối;lần nửa=lần nữa;mủi tên=mũi tên;nhân nghỉa=nhân nghĩa
cũ hành=củ hành;củ kỹ=cũ kỹ;bạn củ=bạn cũ;ngày củ=ngày cũ;kết qủa=kết quả;trể giờ=trễ giờ;trể hẹn=trễ hẹn;đi trể=đi trễ;nghỉ gì=nghĩ gì;nghỉ rằng=nghĩ rằng
vổ tay=vỗ tay;lổi lầm=lỗi lầm;xin lổi=xin lỗi;bị lổi=bị lỗi;ngôn ngử=ngôn ngữ;chử viết=chữ viết;đầy đũ=đầy đủ;cẫn thận=cẩn thận;ngưởng mộ=ngưỡng mộ;vỉ đại=vĩ đại;sỉ quan=sĩ quan;bác sỉ=bác sĩ;ca sỉ=ca sĩ
""".split(';','\n').map{it.trim()}.filter{it.count{c->c==' '}==2}.associate{it.substringBefore('=') to it.substringAfter('=')}
 // Viết tắt khi nhắn tin: chỉ gợi ý trên phím cách, không tự thay.
 private val teen="ko=không;k=không;kh=không;hok=không;hong=không;khum=không;dc=được;đc=được;đx=được;r=rồi;rùi=rồi;ròi=rồi;v=vậy;z=vậy;zậy=vậy;j=gì;gj=gì;m=mày;t=tao;mk=mình;mik=mình;mjk=mình;mh=mình;bn=bạn;pn=bạn;ng=người;ngta=người ta;mn=mọi người;mng=mọi người;cx=cũng;cg=cũng;vs=với;ms=mới;lm=làm;bt=biết;bik=biết;pjt=biết;bjt=biết;bh=bây giờ;h=giờ;nc=nói chuyện;nt=nhắn tin;tl=trả lời;ntn=như thế nào;nhma=nhưng mà;nma=nhưng mà;nhg=nhưng;nhưg=nhưng;nhg=nhưng;nh=nhiều;nhìu=nhiều;hnay=hôm nay;hqua=hôm qua;tgian=thời gian;tg=thời gian;đt=điện thoại;sdt=số điện thoại;sđt=số điện thoại;stk=số tài khoản;ck=chuyển khoản;kt=kiểm tra;ktra=kiểm tra;cv=công việc;cty=công ty;gđ=gia đình;gd=gia đình;trc=trước;trg=trong;thik=thích;thjk=thích;iu=yêu;yk=ý kiến;nek=nè;ngủ=ngủ;đag=đang;đg=đang;dag=đang;nhìu=nhiều;wa=quá;qá=quá;wá=quá;oy=rồi;thui=thôi;thoy=thôi;thg=thằng;ny=người yêu;ch=chưa;chx=chưa;cs=có;hs=học sinh;sv=sinh viên;gv=giáo viên;bb=tạm biệt;tks=cảm ơn;thks=cảm ơn;camon=cảm ơn;đki=đăng ký;dky=đăng ký;kqua=kết quả;qtrong=quan trọng;bthg=bình thường;bthuong=bình thường;bth=bình thường".split(';').filter{it.substringBefore('=')!=it.substringAfter('=')}.associate{it.substringBefore('=') to it.substringAfter('=')}
 /** Chỉ thay cả từ, tránh đường dẫn, tài khoản, số hiệu và chữ hoa giữa từ. */
 fun batch(text:String):Pair<String,Int>{
  var changes=0
  val output=Regex("""\S+""").replace(text){m->
   val token=m.value
   val w=token.trim('!',',','.',':',';','?','(',')','“','”','"')
   if(w.isEmpty() || !w.all(Char::isLetter) || w.drop(1).any(Char::isUpperCase))return@replace token
   val fixed=words[w.lowercase()]?:return@replace token
   changes++
   token.replaceFirst(w,Viet.format(w,fixed))
  }
  return output to changes
 }
 fun teen(word:String)=teen[word.lowercase()]?.let{Viet.format(word,it)}
 val phraseCount get()=phrases.size
 fun phraseEntries()=phrases.entries.map{it.key to it.value}
 /** Hai âm tiết đúng thay cho "[previous] [word]", hoặc null. */
 fun phrase(previous:String,word:String):Pair<String,String>?{
  if(previous.isEmpty())return null
  val fixed=phrases[previous.lowercase()+" "+word.lowercase()]?:return null
  return Viet.format(previous,fixed.substringBefore(' ')) to Viet.format(word,fixed.substringAfter(' '))
 }
}
