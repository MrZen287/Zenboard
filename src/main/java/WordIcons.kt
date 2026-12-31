package vn.labansung

/** Emoji hợp với từ hay cụm vừa gõ. Phải đúng dấu: "mua" không ra emoji của "mưa". */
object WordIcons{
 private const val TABLE="""
sinh nhật=🎂🎉|chúc mừng sinh nhật=🎂🥳|chúc mừng=🎉👏|chúc mừng năm mới=🎆🧧|năm mới=🎆🎉|giao thừa=🎆🎇|tết=🧧🌸|lì xì=🧧💰|giáng sinh=🎄🎅|noel=🎄🎅|trung thu=🏮🥮
quốc khánh=🇻🇳🎆|việt nam=🇻🇳❤️|đám cưới=💒💍|kỷ niệm=💞🥂|tiệc=🥳🎉|liên hoan=🥂🎉|quà=🎁🎀|hoa=🌹💐|bó hoa=💐🌹|hoa hồng=🌹🥀|bóng bay=🎈🎉
cười=😄😂|haha=😂🤣|hihi=😊😁|vui=😄🥳|vui quá=🥳😄|vui vẻ=😊😄|hạnh phúc=🥰😊|yêu=❤️😍|yêu em=❤️😘|yêu anh=❤️😘|nhớ em=🥺💕|nhớ anh=🥺💕|hôn=😘💋|ôm=🤗🫂|trái tim=❤️💖|dễ thương=🥰😍|đáng yêu=🥰😍|xinh=😍🌸|đẹp=😍✨|đẹp trai=😎😍|tuyệt vời=🤩👏|xuất sắc=🏆👏
buồn=😢😞|buồn quá=😭😢|khóc=😭😢|cô đơn=😔🥀|thất vọng=😞😔|bực mình=😤😠|sợ=😱😨|sợ quá=😱😰|ngạc nhiên=😮😲|bất ngờ=😲🤯|xấu hổ=😳🙈|lo lắng=😟😰|mệt=😩🥱|mệt quá=😫😩|đau=🤕😣|đau đầu=🤕🤯|căng thẳng=😰😖|bó tay=🤷😅
cảm ơn=🙏❤️|cám ơn=🙏❤️|xin lỗi=🙏😔|xin chào=👋😊|chào=👋😊|tạm biệt=👋🥲|chào buổi sáng=☀️👋|chúc ngủ ngon=😴🌙|ngủ ngon=😴🌙|ngủ=😴💤|đi ngủ=😴🛌|buồn ngủ=🥱😴|đồng ý=👍👌|nhất trí=👍🤝|không đồng ý=👎🙅|cố lên=💪🔥|cố gắng=💪✨|may mắn=🍀🤞|chúc may mắn=🍀🤞|hợp tác=🤝💼|giỏi quá=👏🏆|hoan hô=👏🎉
ăn cơm=🍚🍽️|cơm=🍚🍛|ăn sáng=🍳🥐|ăn trưa=🍱🍚|ăn tối=🍽️🍲|đói=🤤🍽️|đói quá=🤤😩|phở=🍜🥢|bún=🍜🥢|bánh mì=🥖🥪|bánh kem=🎂🍰|bánh trung thu=🥮🏮|pizza=🍕🧀|gà rán=🍗🍟|lẩu=🍲🔥|thịt nướng=🍖🔥|hải sản=🦐🦀|tôm=🦐🍤|kẹo=🍬🍭|sô cô la=🍫🍬
cà phê=☕🥤|trà=🍵🫖|trà sữa=🧋🥤|bia=🍺🍻|uống bia=🍻🍺|rượu=🍷🥃|nhậu=🍻🥂|đi nhậu=🍻🥂|nước cam=🍊🥤|trái cây=🍎🍇|chuối=🍌🐒|dưa hấu=🍉😋|xoài=🥭😋|dâu tây=🍓🍰|ngon=😋🤤|ngon quá=😋🤤
nắng=☀️😎|trời nắng=☀️😎|nóng=🥵🔥|nóng quá=🥵🔥|mưa=🌧️☔|trời mưa=🌧️☔|lạnh=🥶❄️|lạnh quá=🥶❄️|tuyết=❄️⛄|cầu vồng=🌈✨|mặt trời=☀️🌞|mặt trăng=🌙🌕|ngôi sao=⭐🌟|biển=🌊🏖️|đi biển=🏖️🌊
chó=🐶🐕|mèo=🐱🐈|vịt=🦆🐥|lợn=🐷🐖|heo=🐷🐖|ngựa=🐴🐎|thỏ=🐰🐇|chuột=🐭🐁|bướm=🦋🌸
nhà=🏠🏡|về nhà=🏠🏃|xe máy=🛵🏍️|ô tô=🚗🚙|xe buýt=🚌🚏|xe đạp=🚲🚴|tàu hỏa=🚆🚂|máy bay=✈️🛫|du lịch=✈️🧳|đi chơi=🎡🥳|đi học=🎒📚|học bài=📚✏️|đọc sách=📖🤓|tốt nghiệp=🎓🎉|đi làm=💼🏃|làm việc=💻💼|tiền=💰💵|lương=💸🤑|ngân hàng=🏦💳|mua sắm=🛍️🛒|giao hàng=🛵📦|đơn hàng=📦🧾|điện thoại=📱📞|gọi điện=📞📱|máy tính=💻🖥️|chụp ảnh=📸🤳|bệnh viện=🏥🚑|bác sĩ=👨‍⚕️🩺|thuốc=💊🩹|ốm=🤒💊
bóng đá=⚽🥅|đá bóng=⚽🏃|cầu lông=🏸🏆|bơi=🏊🌊|chạy bộ=🏃👟|tập gym=🏋️💪|âm nhạc=🎵🎧|nghe nhạc=🎧🎶|bài hát=🎤🎵|karaoke=🎤🎶|xem phim=🎬🍿|phim=🎬🍿|chơi game=🎮🕹️|vô địch=🏆🥇|chiến thắng=🏆🎉|em bé=👶🍼|gia đình=👨‍👩‍👧❤️
ok=👌👍|oke=👌👍|okie=👌😄|ừ=👌🙂|vâng=😊🙏|dạ=😊🙏|đúng rồi=✅👍|chính xác=🎯✅|chuẩn=👌💯|sai rồi=❌🙅|chưa biết=🤔🤷|không biết=🤷🤔|suy nghĩ=🤔💭|ý tưởng=💡🤩|hay quá=👏🤩|đỉnh=🔥🤩|đỉnh quá=🔥🤩|xịn=🔥😎|xịn quá=🔥😎|ngầu=😎🔥|tốt=👍😊|tốt lắm=👍👏|giỏi=👏💪|giỏi lắm=👏🏆|siêu=🚀🤩|kinh quá=😱😳
thương=🥰❤️|thương em=🥰❤️|thương anh=🥰❤️|nhớ=🥺💭|nhớ quá=🥺💕|iu=🥰❤️|yêu quá=😍❤️|vợ=👰❤️|chồng=🤵❤️|vợ yêu=😘❤️|chồng yêu=😘❤️|em yêu=😘❤️|anh yêu=😘❤️|cưới=💒💍|cầu hôn=💍🥰|hẹn hò=💑🌹|chia tay=💔😢|đau lòng=💔😢|cô ấy=👩💁|bạn thân=👭🤗|con trai=👦💙|con gái=👧💖|bố=👨❤️|mẹ=👩❤️|bé=👶🍼|em gái=👧🎀|em trai=👦😄
hehe=😁😆|kaka=🤣😆|hic=😢🥺|huhu=😭😢|hài quá=🤣😂|buồn cười=🤣😂|đùa=😜😝|trêu=😜😏|bí mật=🤫🤐|im lặng=🤫🤐|tức=😡😤|tức quá=😡🤬|giận=😠😤|ghét=😒👿|chán=😑🥱|chán quá=😮‍💨😑|ngại=😳🙈|ngại quá=😳🙈|hết hồn=😱😨|trời ơi=😱🤦|khổ quá=😩😭|bận=🏃⏰|bận quá=😵🏃|vội=🏃💨|tiếc=😔🥲|tiếc quá=😭🥲|thèm=🤤😋|thèm quá=🤤😋|no quá=😌😋|say=🥴🍻|điên=🤪🤯|hư=😈😝|ma quỷ=👻😈|chúc=🎉💐
thứ hai=📅😩|thứ sáu=📅🥳|cuối tuần=🥳🏖️|buổi sáng=🌅☀️|buổi tối=🌙✨|đêm=🌙🌃|khuya=🌙🦉|lịch=📅🗓️|hẹn=📅🤝|họp=👥📅|cuộc họp=👥📊|báo cáo=📊📝|deadline=⏰😱|hợp đồng=📝🤝|ký=✍️📝|email=📧📩|tin nhắn=💬📩|đã gửi=📤✅|xong=✅👏|xong rồi=✅🎉|hoàn thành=✅🎯|chú ý=⚠️❗|cảnh báo=⚠️🚨|khẩn cấp=🚨❗|quan trọng=❗📌|ghi chú=📝📌|mật khẩu=🔐🔑|khóa=🔒🔑|chìa khóa=🔑🗝️|địa chỉ=📍🏠|bản đồ=🗺️📍|kẹt xe=🚗😤|tắc đường=🚗😤|taxi=🚕🚖|xăng=⛽💸|đang đến=🏃🛵|đến rồi=📍🙋
nấu ăn=👨‍🍳🍳|bếp=🍳👨‍🍳|trứng=🥚🍳|cá=🐟🎣|gà=🐔🍗|thịt bò=🥩🐮|bò=🐮🥩|cua=🦀🦞|mực=🦑🍢|rau=🥬🥗|salad=🥗🥬|cơm tấm=🍚🍖|xôi=🍚😋|cháo=🥣🍚|mì=🍜🥢|mì tôm=🍜🔥|sushi=🍣🍱|hamburger=🍔🍟|khoai tây=🥔🍟|ngô=🌽🍿|bỏng ngô=🍿🎬|kem=🍦🍨|bánh=🍰🧁|bánh quy=🍪🥛|sữa=🥛🍼|sinh tố=🥤🍓|nước=💧🥤|uống nước=💧🥤|táo=🍎🍏|cam=🍊🍹|chanh=🍋🍹|nho=🍇🍷|dừa=🥥🌴|dứa=🍍😋|ớt=🌶️🥵|cay=🌶️🥵|cay quá=🌶️🥵|ăn vặt=🍿🍡|đi ăn=🍽️😋|nhà hàng=🍽️🍷|quán=🏪☕
gấu=🐻🧸|hổ=🐯🐅|sư tử=🦁👑|khỉ=🐵🙈|voi=🐘🌿|rồng=🐉🐲|rắn=🐍🌿|trâu=🐃🌾|chim=🐦🕊️|ong=🐝🍯|kiến=🐜🍃|gián=🪳😱|muỗi=🦟😤|cá heo=🐬🌊|cá mập=🦈🌊|rùa=🐢🌿|ếch=🐸🌿|cây=🌳🌱|lá=🍃🍂|rừng=🌲🌳|núi=⛰️🏔️|leo núi=🧗⛰️|cắm trại=🏕️🔥|gió=💨🍃|bão=🌀🌧️|sấm sét=⛈️⚡|lửa=🔥🚒|cháy=🔥🚒|hoa đào=🌸🧧|hoa mai=🌼🧧|hoa sen=🪷🌸|hướng dương=🌻☀️
trường=🏫📚|thầy=👨‍🏫📚|cô giáo=👩‍🏫📚|thi=📝🤞|bài tập=📝📚|sách=📚📖|bút=🖊️✏️|điểm=💯📝|văn phòng=🏢💼|công ty=🏢💼|sếp=👔😎|nghỉ=🛌😌|nghỉ ngơi=🛌😌|nghỉ phép=🏖️😎|tan làm=🏃🏠|tăng ca=😩💻|chuyển khoản=💸🏦|tiền về=💰🤑|hết tiền=💸😭|giảm giá=🏷️🔥|khuyến mãi=🏷️🎁|chốt đơn=🛒✅|đầu tư=📈💰|vàng=🥇💰|xổ số=🎟️🤞|khách sạn=🏨🛎️|vé=🎫✈️|sân bay=🛫🧳|bãi biển=🏖️🌴|đà lạt=🌲🌸|hà nội=🇻🇳🍜|sài gòn=🌆🛵|hồ gươm=🐢🌳
đẹp quá=😍✨|xinh quá=😍🌸|mặc đẹp=👗✨|áo dài=👘🌸|quần áo=👕👖|váy=👗💃|giày=👟👠|mũ=🧢👒|đồng hồ=⌚⏰|son=💄💋|cắt tóc=💇✂️|gội đầu=🧴💆|tắm=🛁🚿|đi tắm=🛁🚿|rửa bát=🍽️🧼|dọn nhà=🧹🏠|giặt đồ=🧺🧼|sửa=🔧🛠️|sửa xe=🔧🛵|hỏng=🔧😩|pin=🔋⚡|hết pin=🪫😱|sạc=🔌🔋|mạng=📶🌐|wifi=📶💻|ảnh=📸🖼️|video=🎥📹|livestream=🎥🔴|tivi=📺🍿|loa=🔊🎵|đàn=🎹🎸|piano=🎹🎶|guitar=🎸🎶|hát=🎤🎶|nhảy=💃🕺|múa=💃🌸|vẽ=🎨🖌️|cờ=♟️🏁
tập=🏋️💪|yoga=🧘🌿|bóng chuyền=🏐🏆|bóng rổ=🏀🏆|bóng bàn=🏓🏆|tennis=🎾🏆|bơi lội=🏊🌊|đạp xe=🚴🚲|câu cá=🎣🐟|thua=😭🏳️|thắng=🏆🎉|thắng rồi=🏆🎉|đau bụng=🤢💊|đau răng=🦷😣|sốt=🤒🌡️|ho=🤧💊|cảm cúm=🤧🤒|tiêm=💉🏥|khỏe=💪😊|mang thai=🤰👶|cầu nguyện=🙏🕯️|chùa=🛕🙏|nhà thờ=⛪🙏|chia buồn=🙏🕯️|halloween=🎃👻|valentine=💝🌹|pháo hoa=🎆🎇|trung thu vui vẻ=🏮🥮|robot=🤖💡|vũ trụ=🚀🌌|trái đất=🌍🌏|tên lửa=🚀🔥|rác=🗑️♻️|vịt quay=🦆🍗
"""
 private val icons:Map<String,List<String>> by lazy{
  TABLE.trim().split('\n','|').associate{val (k,v)=it.split('=');even(k) to glyphs(v)}
 }
 val size get()=icons.size
 fun all():Map<String,List<String>> =icons
 /** Tách chuỗi emoji viết liền, giữ nguyên các emoji ghép bằng ký tự nối và cờ nước. */
 private fun glyphs(s:String):List<String>{
  val out=mutableListOf<String>()
  var joined=false;var flag=false
  for(c in s.codePoints().toArray()){
   val part=String(Character.toChars(c))
   val region=c in 0x1F1E6..0x1F1FF
   if(out.isNotEmpty() && (joined || c==0x200D || c==0xFE0F || c in 0x1F3FB..0x1F3FF || region && flag))out[out.size-1]+=part
   else out+=part
   flag=region && !flag
   joined=c==0x200D
  }
  return out
 }
 /** Kiểu đặt dấu mới (hoà) quy về kiểu cũ (hòa), chữ thường. */
 private val pairs="oà òa oá óa oả ỏa oã õa oạ ọa oè òe oé óe oẻ ỏe oẽ õe oẹ ọe uỳ ùy uý úy uỷ ủy uỹ ũy uỵ ụy".split(' ').chunked(2)
 private fun even(s:String):String{
  var t=s.lowercase()
  for((new,old) in pairs)if(t.endsWith(new) || "$new " in t)t=t.replace(Regex(new+"(?!\\p{L})"),old)
  return t
 }
 /**
  * Emoji cho các [words] cuối câu, cụm dài xét trước. [done] là chữ cuối đã gõ xong; chưa xong thì từ đơn không dấu
  * như "hoa" còn có thể thành "hòa" nên chưa hiện.
  */
 fun find(words:List<String>,done:Boolean):List<String>{
  for(n in minOf(4,words.size) downTo 1){
   val key=even(words.takeLast(n).joinToString(" "))
   val got=icons[key]?:continue
   if(n==1 && !done && key.all{it in 'a'..'z'})return emptyList()
   return got
  }
  return emptyList()
 }
}
