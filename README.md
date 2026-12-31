# Zenboard 0.9.24

Chạm biểu tượng Dịch bên trái thanh dán để tải gói Việt – Anh lần đầu. Trong Dịch trên bàn phím, chọn ngôn ngữ nhập và đích, tải hoặc xóa gói. Chạm VI–EN để đảo chiều và dịch lại toàn bộ câu gốc. Chữ đã sửa trực tiếp ở trên được giữ nguyên. Giữ VI–EN để chọn các gói đã tải. Chạm dòng dưới để sửa câu gốc. Chữ gõ trực tiếp ở ô trên được giữ nguyên và hiện màu xanh ở dưới. Giữ trên thanh để chọn, sao chép hoặc dán và dịch. Kéo phím xóa sang trái để chọn số từ cần xóa, kéo về để hủy. Khi bật cử chỉ, vuốt trái trên phím chữ để xóa một từ, vuốt phải trong 5 giây để khôi phục. Nội dung được dịch trên máy bằng Google ML Kit.

Trong Giới thiệu, nhấn Kiểm tra cập nhật để so sánh với bản phát hành ổn định trên GitHub. Chỉ khi bấm nút, Zenboard mới truy vấn API công khai. GitHub nhận địa chỉ IP và thông tin yêu cầu mạng, không nhận văn bản đã gõ. Nếu có bản mới, nút tải mở trình duyệt. Kiểm tra và cài đặt là hai thao tác riêng.


Mở Âm thanh và rung để bật âm thanh, chọn một trong 14 bộ âm (có cạch cạch kiểu iPhone, đàn piano, vịt, tiếng rắm) và chỉnh âm lượng. Nguồn âm ghi trong GIAY-PHEP.md. Âm phím mặc định tắt.

Giao diện → Kính lỏng có Crystal, Frosted, Obsidian. Điều chỉnh độ mờ, khúc xạ, ánh viền, độ đàn hồi và độ trong. Dynamic dùng màu biểu tượng ứng dụng. Tự giảm hiệu ứng khi tiết kiệm pin.

Trong Bố cục, kéo thả chữ, nới phím hay gõ nhầm, hoặc bật bố cục riêng từng ứng dụng. Trong Chỉnh cỡ, bấm Kiểu để chuyển bố cục của ứng dụng. Trong Mẫu câu, nhấn giữ một mẫu để ghim lên đầu khi mở lại ở ứng dụng đó.

Chỉnh văn bản → Rà lỗi cho phép sửa nhiều lỗi đã biết. Dùng Thêm dấu để sửa câu trộn chữ Telex và không dấu. Nhấn xóa ngay để hoàn tác.

Bật Bố cục → Cụm số 3 × 4 rồi chạm 1#. Phím 1234 chuyển qua lại giữa hai bố cục. ABC trở về chữ.

Ghi phím báo lỗi mặc định tắt. Chỉ theo dõi bộ nhớ tạm khi bàn phím hiện ở ô thông thường.

Bàn phím Android viết bằng Kotlin. Không thay thế gói hệ thống của Samsung.

## Dynamic

Vào Giao diện → Samsung, tắt ảnh nền và bật Dynamic. Màu được lấy từ biểu tượng của ứng dụng đang nhập, dự phòng bằng màu hệ thống trên Android 12 trở lên. Bản xem trước dùng màu hệ thống. Chế độ sáng tối vẫn theo thiết bị. Không chụp màn hình.

## Thao tác nhanh

- Chạm 1# để mở số và ký hiệu, giữ 420 ms để nói. Ở trang ký hiệu, chạm ABC để về chữ, giữ ABC để nói. Trong ô mật khẩu, chạm 1# mở luôn ký hiệu. Lần đầu cần cấp quyền mic. Zenboard nghe và chép tiếng Việt ngay trên máy, không cần mạng; chạm nút phía trên micro để đổi sang bộ nghe của điện thoại.
- Giữ dấu phẩy để mở tiện ích. Chỉnh thứ tự tối đa bốn nút trong trang Thanh công cụ. Rà lỗi nằm trong Chỉnh văn bản và Báo lỗi gõ nằm trong Cài đặt.
- Vuốt lên phím có từ gợi ý để chọn: từ dính theo ngón tay, rung nhẹ và sáng lên khi đủ ngưỡng, nhấc tay thì chữ bay thẳng lên và mờ dần trong 340 ms. Kéo xuống lại để hủy.
- Gõ mặt cười như :)), :v, :(, <3 thì thanh công cụ hiện vài emoji. Chạm lần đầu để thay mặt cười, chạm tiếp để thêm. Gõ phím khác thì thanh tự ẩn. Tắt trong Thanh công cụ.
- Gõ xong từ như sinh nhật, cà phê, cảm ơn thì dải từ gợi ý có thêm emoji hợp nghĩa (khi từ gợi ý hiện trên thanh). Chạm để chèn sau chữ.
- Gõ phép tính rồi dấu bằng, như 250k x 3 =, thì hiện kết quả để chạm chèn vào. Số viết kiểu Việt Nam: chấm ngăn nghìn, phẩy thập phân.
- Gõ không dấu từ ba từ trở lên thì hiện nút Thêm dấu cho cả câu, cũng có trong thanh công cụ. Bấm xóa ngay sau đó để trả lại.
- Nút Chỉnh cỡ bàn phím trên thanh công cụ: kéo mép trên để cao hay thấp, kéo giữa phím để nâng hạ, khi mở máy thì kéo các mép dọc để dời hai bên phím. Màn gập, màn mở, màn ngang và bàn phím nổi nhớ cỡ riêng. Mã nằm trong Sizes.kt (giới hạn) và Resizer.kt (lớp phủ).
- Trong ô email, gõ tên thì hiện @gmail.com, @yahoo.com… Trong ô địa chỉ web, gõ tên trang thì hiện .com, .vn, .com.vn. Gõ nhầm như gmial.con thì mời gmail.com. Chạm mới chèn, bấm xóa ngay sau đó để trả lại.
- Email và trang web bạn gõ trọn được nhớ trên máy, lần sau gõ vài chữ đầu là hiện lại. Giữ gợi ý để quên.
- Nhập số điện thoại, địa chỉ nhà và dòng hay dùng trong Cài đặt, trang Mẫu câu. Gõ ba ký tự đầu, không cần dấu, thì hiện nguyên dòng. Ô điện thoại còn trống thì mời sẵn số.
- Đặt chữ tắt cho số tài khoản hay đoạn dài trong trang Gõ tắt, mục Chữ tắt chỉ gợi ý. Gõ đúng chữ tắt thì nội dung hiện ra, chạm mới thay.
- Ẩn hàng số trong Bố cục, mục Hàng số. Khi ẩn: giữ phím q đến p để gõ 1 đến 0, khi bật cử chỉ thì vuốt trái từ dấu chấm để mở emoji, trang 1# vẫn có hàng số. Gõ VNI thì hàng số luôn hiện.
- Trong Bố cục, mục Một tay, có thể dồn bàn phím về bên trái hoặc bên phải khi dùng màn hẹp. Màn rộng vẫn dùng bố cục đầy đủ hoặc chia đôi như trước.
- Trong bảng emoji, nút 🔍 mở các từ khóa tiếng Việt như cười, buồn, cảm ơn, đồng ý, cà phê, hoa, quà… Chạm từ khóa để lọc emoji, không cần gõ.
- Vuốt phím xóa sang trái rồi nhấc tay để xóa theo từ, viên chữ trên phím cho biết sẽ xóa mấy từ. Kéo về điểm bắt đầu để hủy.
- Khi bật học cá nhân, ứng dụng tính độ lệch chạm trung bình riêng cho màn hình rộng và hẹp cùng xu hướng dùng tiếng Anh theo nhóm ứng dụng. Các thống kê tổng hợp này nằm trong tùy chọn nội bộ, có thể xóa cùng từ đã học.

## Dùng thử

Lần đầu cài đặt, sau khi chọn Zenboard làm bàn phím, trang cài đặt hiện hướng dẫn 5 bước có hình động: vuốt phím, emoji, giọng nói, bộ nhớ tạm, ẩn hiện thanh công cụ. Xem lại tại mục Hướng dẫn sử dụng. Máy cập nhật từ bản cũ không tự hiện. Mã nằm trong Guide.kt.

Cài bản 0.7.10. Vuốt hàng số sang trái để mở icon, vuốt phải ở bất kỳ đâu để quay lại. Mở Zenboard, chọn Bật bàn phím, bật Zenboard, quay lại chọn bàn phím và thử trong ô nhập. Giữ dấu phẩy 420 ms để mở hoặc đóng tiện ích. Thanh Dịch và bộ nhớ tạm mặc định ẩn. Vuốt lên từ hàng số hoặc hàng Q–P khi ẩn số để giữ thanh cho tới khi vuốt xuống, kể cả sau khi đổi ứng dụng. Mỗi nội dung một viên, chạm để dán, giữ để xem thêm chữ, kéo ngang để xem thêm nội dung, vuốt lên để bỏ, vuốt xuống để ẩn thanh (lịch sử không đổi). Nút ⌨ mở bộ chọn để chuyển về Samsung Keyboard. Nút ▣ dán nội dung, Chỉnh văn bản → Rà lỗi kiểm tra tối đa 512 ký tự trước con trỏ, giới hạn 40 từ lạ. Bấm gợi ý để sửa từng từ. Tránh dùng rà lỗi trên văn bản có định dạng vì đoạn từ vị trí sửa đến con trỏ có thể mất định dạng. Phím xóa ngay sau khi sửa tự động sẽ hoàn tác. Không lưu câu đã gõ. Khi bật “Học từ và cặp từ thường gõ” (mặc định bật), chỉ số lần dùng của từ và cặp từ được lưu, mã hóa trên thiết bị; ô mật khẩu và ô yêu cầu không cá nhân hóa không được học. Có nút xóa trong cài đặt. Email, trang web và số điện thoại đã học, cùng mẫu câu và thông tin hay dùng, cũng được mã hóa trên thiết bị. Số điện thoại chỉ được học trong ô điện thoại, từ lần gõ thứ hai. Bảng gõ tắt được lưu cục bộ. Lịch sử sao chép trên thiết bị mặc định tắt.

## Kiểu gõ và sửa lỗi

Chạm từng dòng trong cài đặt để chuyển kiểu gõ và mức sửa. Telex đầy đủ dùng w độc lập cho ư. Telex đơn giản dùng uw. Chọn VNI thì hàng số thêm dấu (1 đến 5 thanh, 6 mũ, 7 móc, 8 trăng, 9 đ, 0 bỏ thanh), gõ trùng số để lấy lại chữ số. Khi nhận ra tiếng Anh thì gợi ý từ tiếng Anh. Có tùy chọn cc/ch, gg/gi, kk/kh, nn/ng, qq/qu, pp/ph, tt/th, uu/ươ, phụ âm nhanh đầu và cuối, vị trí dấu cũ hoặc mới. Kiểm tra dạng âm tiết, gợi ý dấu, phím lân cận, thiếu, thừa, đảo chữ và một số cặp phụ âm. Tự sửa mặc định dùng danh sách lỗi phổ biến. Mở rộng lấy thêm ứng viên từ điển và có thể sửa sai tên riêng. Gõ tắt bật riêng với tự sửa. Tắt hoặc bật chuyển động tại “Hiệu ứng phím và từ bay khi vuốt”. Vuốt lên phím chữ có gợi ý để hoàn thành từ hoặc vuốt lên phím cách để nhận gợi ý sửa. Tắt trackpad để giữ phím cách chuyển Telex, VNI và English.

## Màn hình gập

Chế độ tự động dùng chiều rộng từ 600 dp để chia đôi. Chỉnh riêng chiều cao cho màn rộng và hẹp. Bật hoặc tắt phím B bên trái. Vuốt ngang Space để di chuyển theo từ, giữ 420 ms rồi kéo theo hai chiều để di chuyển con trỏ. Giữ xóa để lặp hoặc vuốt xóa sang trái. Giao diện theo chế độ sáng/tối hệ thống.

## Giao diện

Ba bộ: Samsung, Berry (luôn tối, giữ phím chữ để gõ ký hiệu phụ) và Kính lỏng. Có thể đặt ảnh nền, ảnh được chép vào vùng riêng của ứng dụng, và chỉnh độ trong, hình dáng, khoảng cách của nút, chín kiểu hiệu ứng khi bấm. Từ gợi ý nằm trên phím, trên thanh hoặc cả hai; thêm tối đa bốn chữ khi đủ chắc chắn. Banner Ứng dụng nhà Zen (Zalo Zen, Zép Lào, ZenBook) mở trang tải bằng trình duyệt, bấm × để thu gọn. Tên gói vẫn là vn.labansung để cài đè được.

## Kiểm chứng và giới hạn

Kiểm tra JVM hiện có 19.152 ca gõ, sửa, gợi ý, chỗ chạm và lượt rà toàn bộ từ điển. Đã thử trên emulator Android 15 và máy thật Galaxy Z Fold7 (Android 17, bản 0.7.3): gõ Telex/VNI, sửa lỗi, hoàn tác, gập/mở, Chrome, Shopee, ẩn hàng số và dải điều hướng. Chưa xác nhận trên mọi ứng dụng soạn thảo; với ứng dụng không nhận composing text, bàn phím chốt phần đã gõ rồi chuyển sang nhập thẳng để không mất chữ. Bộ đo `benchViet` trên 85 câu viết tay (682 lượt đoán từ kế, 678 lượt hoàn thành từ) là phép đo mô phỏng trên máy tính, chưa đo trên điện thoại thật. Tự sửa xét phím chạm nhầm, quên dấu cách, cụm hay viết sai và hai từ đứng trước; bấm xóa ngay để hoàn tác. Gợi ý xét hai từ đứng trước.

## Build

Mở thư mục dự án trong Android Studio. Dùng Gradle 9.6.0, Android Gradle Plugin 9.1.0, SDK 36 và JBR của Android Studio. Tạo bản thử cài song song (gói `vn.labansung.trial`): `. ./toolchain.ps1; & $gradle testViet assembleDebug -PsideTest` (cần khóa ký, xem mục Ký bản cài; chỉ kiểm biên dịch thì thêm `-Punsigned`). Chạy `& $gradle testViet` cho bộ kiểm thử JVM và `& $gradle benchViet` để đo gợi ý theo tập câu `too/bench/du-lieu.txt`. Mã nguồn trong src/main/java, cấu hình IME trong src/main/res/xml.

## Dự đoán và tự sửa tiếng Việt

- Kéo phím ⌫ sang trái để chọn tối đa tám từ. Kéo về điểm đầu để hủy. Thả để xóa và vuốt phải trong 5 giây để khôi phục ở ô nhập thông thường. Nếu ứng dụng không hỗ trợ vùng chọn hoặc vị trí con trỏ, phần xem trước và hiệu ứng có thể bị giới hạn.
- Bộ gõ, gợi ý và tự sửa của Zenboard tự xử lý lỗi gõ thường gặp ngay trên máy: chạm nhầm phím kề, đảo hai chữ, lặp chữ, thiếu chữ, sai phụ âm đầu và đặt dấu, dựa trên từ điển và tần suất của chính Zenboard. Có học theo thói quen (bật trong Cài đặt), lưu trong vùng riêng được mã hóa của ứng dụng.
- Từ 0.9.6 đã gỡ bỏ bộ XT9/ALM3 của Nuance (file .so và mô hình lấy từ APK BlackBerry). Giao diện Berry (bố cục bốn hàng, thao tác vuốt) vẫn còn, chỉ bỏ phần máy dự đoán của Nuance.

## Dữ liệu tiếng Việt

am-tiet.txt, next-vi.txt (ở too/du-lieu) và open-vi.txt do too/du-lieu/tao-bang.py tạo từ: Wikipedia tiếng Việt (undertheseanlp/corpus.viwiki, CC BY-SA), lin-says/everyday-english-conversations (CC BY 4.0), TALPCo (CC BY 4.0), câu của Common Voice (CC0), hermitdave/FrequencyWords (CC BY-SA 4.0), YODAS2 (espnet/yodas2, CC BY 4.0, phụ đề tiếng Việt của các video YouTube do người đăng phát hành theo CC BY 3.0), Tatoeba (CC BY 2.0 FR) và cau-thuong.txt viết riêng cho Zenboard. en-common.txt lấy từ wordfreq (CC BY-SA 4.0). Ba bảng này phát hành theo CC BY-SA 4.0. Xem src/main/assets/LICENSES-data.txt. too/nen-bang.cjs nén next-vi.txt thành next-vi.bin để đóng vào APK: mỗi từ là một số thứ tự, số đếm ghi theo mức giảm, đọc hàng nào mới giải nén hàng đó (WordTable.kt). TestViet so từng hàng của bảng nén với bảng chữ gốc.

Từ 0.5.0 không còn dùng bảng của LabanKey, vi_VN.dic, phụ đề TED và bộ hội thoại không rõ giấy phép. Kho này không chứa các dữ liệu đó.

## Đoán phím và sửa theo chỗ chạm

Touches.kt giữ chỗ ngón tay chạm của từng phím trong từ đang gõ, chỉ trong bộ nhớ, và mất khi xong từ. Khi bấm dấu cách (Telex), Speller tìm từ hợp nhất với các chỗ chạm và hai từ đứng trước. Từ có thật đang hiện chỉ bị đổi khi từ kia hơn hẳn; viết tắt, từ đã giữ và cặp từ người dùng hay gõ được để yên. Chữ gõ tiếp từ phần cũ thì không có chỗ chạm nên dùng cách sửa trước đây. VNI đoán phím bằng bảng chữ không dấu dựng từ next-vi.txt. Từ gợi ý khi gõ Telex nằm trên phím phải bấm tiếp, kể cả phím dấu ("to": "tôi" ở o, "tới" ở w). Các hằng số chọn bằng giả lập, chưa đo trên điện thoại.

## Tự học

Suggest.kt tính gợi ý ở luồng nền từ một ảnh chụp phần đang gõ (Ask), Board.kt chỉ đặt kết quả lên phím nếu người dùng chưa gõ tiếp. Tệp học được chép nhanh rồi mới mã hóa và ghi, bàn phím không phải chờ.

Habits.kt đếm số lần một từ đứng sau tối đa ba từ trước nó, lần gần đây nặng hơn. Guess.kt trộn số đếm đó với dữ liệu chung, ngữ cảnh càng dài và càng gặp nhiều thì người dùng càng lấn át. Ngưỡng hiện cụm tự chỉnh theo tỉ lệ đoán đúng. Trail.kt rút lại từ đã bị xóa và nhận ra lúc người dùng sửa lỗi. Dữ liệu nằm trong một tệp mã hóa trên máy, tối đa 24.000 dòng, không có giờ giấc hay tên ứng dụng.


## Phần lấy từ VietTelex

Thư mục src/main/java/viettelex lấy từ [VietTelex](https://github.com/ptrinh/VietTelex) (MIT, © 2026 Phil Trinh), một số tệp đã lược bớt: bộ xử lý Telex (thư mục core), chọn phím khi chạm lệch, dữ liệu emoji. Giấy phép nằm trong src/main/assets/LICENSE-VietTelex.txt. Cách bỏ dấu được so với ba bộ gõ khác là [bamboo-core](https://github.com/BambooEngine/bamboo-core), [Gõ Nhanh](https://github.com/khaphanspace/gonhanh.org) và [vi-rs](https://github.com/ZeroX-DG/vi-rs); không chép mã của ba bộ này. Thói quen: mỗi từ và cặp từ có trong từ điển được tính ngay từ lần gõ đầu, từ lạ từ lần thứ hai; từ bấm xóa để lấy lại sau khi máy sửa sẽ không bị sửa nữa.

## Ký bản cài

Bản thử nghiệm cài song song dùng `testViet assembleDebug -PsideTest` (gói `vn.labansung.trial`). Bản chính thức dùng `assembleRelease`. Từ 0.7.10 cả hai ký bằng cùng một khóa phát hành, qua bốn biến `ZEN_STORE`, `ZEN_STORE_PASSWORD`, `ZEN_ALIAS`, `ZEN_KEY_PASSWORD`. Không đưa khóa lên kho. Thiếu khóa hoặc sai vân tay chứng chỉ thì build báo lỗi, không ký bằng khóa debug. Bản chính thức có gói `vn.labansung`, không cài đè lên bản thử `vn.labansung.trial` hay bản xem trước `vn.labansung.preview`. Hãy sao lưu khóa ký và mật khẩu ở nơi an toàn; mất khóa thì không thể cập nhật đè cho người dùng đã cài.

## GitHub Actions

Mỗi lần đẩy lên main hoặc chạy tay, Actions chạy `testViet`, `benchViet`, rồi biên dịch bản thử không ký. Khi đẩy tag `v*`, Actions ký bản chính thức bằng khóa trong Secrets của kho rồi đưa vào mục Releases.

## Giấy phép

Mã do tác giả Zenboard viết theo giấy phép MIT, xem [LICENSE](LICENSE). Phần lấy từ VietTelex, dữ liệu từ vựng và dữ liệu emoji không thuộc giấy phép này mà có giấy phép riêng, xem [GIAY-PHEP.md](GIAY-PHEP.md).
