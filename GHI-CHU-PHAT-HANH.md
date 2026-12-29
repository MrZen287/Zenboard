# Zenboard 0.9.2

- Vuốt lên để nhận từ trên Samsung, Berry và Kính lỏng. Chữ bay thẳng 80dp trong một giây, mờ đến nửa độ đậm rồi biến mất.
- Berry có ký hiệu phụ trong phần xem trước, cho phép chỉnh hình dạng và khoảng cách phím.
- Bổ sung gợi ý tiếng Việt từ XT9. Từ bổ sung không tự trở thành từ đúng trong từ điển chính.
- Gõ ngdd, thgdd hoặc phbanr rồi nhấn cách để chèn ngày, giờ hoặc phiên bản. Gõ tắt cá nhân được ưu tiên.


- Nút Kiểm tra cập nhật trong Giới thiệu hỏi GitHub khi bấm và báo kết quả ngay trong ứng dụng.
- Mười âm phím tùy chọn, hiệu ứng chạm ngắn hơn và màu hạt sáng dịu hơn.
- Bổ sung lỗi gõ thường gặp và giảm số lần sắp xếp khi dự đoán cụm từ.

Bàn phím tiếng Việt cho Android 11 trở lên. Bản này gộp mọi thay đổi từ 0.7.4.

**Gõ email, trang web nhanh hơn**
- Trong ô email, gõ tên là hiện @gmail.com, @yahoo.com… Trong ô địa chỉ web, gõ tên trang là hiện .com, .vn, .com.vn. Chạm để chèn.
- Bàn phím nhớ email và trang web bạn đã gõ, lần sau gõ vài chữ đầu là hiện nguyên địa chỉ.
- Gõ nhầm như gmial.con thì mời gmail.com.
- Giữ một gợi ý để quên nó.

**Thông tin hay dùng và chữ tắt**
- Cài đặt > Mẫu câu: nhập số điện thoại, địa chỉ nhà hoặc dòng khác. Gõ ba ký tự đầu, không cần dấu, là hiện nguyên dòng. Ô điện thoại còn trống thì mời sẵn số.
- Cài đặt > Gõ tắt > Chữ tắt chỉ gợi ý: ví dụ đặt stk ra số tài khoản. Chạm mới thay, bấm xóa ngay sau đó để trả lại.

**Gõ và gợi ý**
- Gõ không dấu từ ba từ trở lên thì có nút Thêm dấu cho cả câu.
- Gõ phép tính rồi dấu bằng, như 250k x 3 =, thì hiện kết quả.
- Gợi ý emoji theo từ như sinh nhật, cà phê (khi từ gợi ý hiện trên thanh).

**Giao diện**
- Dynamic: lấy màu theo biểu tượng ứng dụng đang dùng. Mặc định tắt, bật trong Giao diện, mục Samsung.
- Biểu tượng ứng dụng mới, ít vẽ lại gợi ý hơn khi gõ.

**Sửa lỗi**
- Sao lưu ngay sau khi mở Cài đặt không còn ra tệp thiếu từ đã học. Khôi phục chỉ báo xong khi đã lưu thật.

**Riêng tư**
- Từ, email và số điện thoại đã học, mẫu câu và thông tin hay dùng được mã hóa trên máy. Bảng gõ tắt tự thay chỉ lưu trong máy, không mã hóa. Bản 0.9.2 có quyền Internet để kiểm tra cập nhật khi bạn yêu cầu. Không học trong ô mật khẩu, ô số thường và chế độ ẩn danh. Số điện thoại chỉ được học trong ô điện thoại, từ lần gõ thứ hai.
- Tệp sao lưu nay có thêm mẫu câu và thông tin hay dùng. Tệp cũ vẫn khôi phục được. Lịch sử sao chép và ảnh nền không nằm trong tệp.

**Cài đặt**
- Đang dùng Zenboard 0.7.4 chính thức: tải Zenboard-0.7.10.apk và cài đè, dữ liệu giữ nguyên.
- Đang dùng bản Test hay Dynamic: đó là ứng dụng riêng, bản này cài song song. Trong bản cũ mở Cài đặt > Sao lưu > Sao lưu những gì đã học, rồi trong bản này chọn Khôi phục từ tệp sao lưu. Trước khi sao lưu, hãy mở trang Gõ tắt của bản cũ một lần: bản cũ có lỗi, sao lưu ngay khi vừa mở có thể ra tệp thiếu từ đã học. Kiểm tra xong hãy gỡ bản cũ. Mẫu câu trong bản cũ không nằm trong tệp, cần nhập lại.
- Từ bản này mọi bản đều ký bằng một khóa, nên các bản sau cài đè được.

**Đã kiểm**: 19.152 ca kiểm tự động và gõ thử trên máy ảo Android. Bản 0.7.10 chưa thử trên điện thoại thật, chưa thử trong Zalo và Messenger.

**Dữ liệu và ghi công**: bộ xử lý Telex và dữ liệu emoji lấy từ [VietTelex](https://github.com/ptrinh/VietTelex). Bảng từ dựng từ Wikipedia tiếng Việt, FrequencyWords, YODAS2, Tatoeba, TALPCo, Everyday English Conversations, Common Voice và wordfreq. Số đếm của FrequencyWords tính từ phụ đề [OpenSubtitles](http://www.opensubtitles.org/). Bản này không còn kèm bảng keyprior.bin và hai bảng tần suất của VietTelex, thay bằng bảng Zenboard tự tính. Giấy phép từng phần nằm trong `src/main/assets/LICENSES-data.txt`. Nếu bạn giữ quyền với dữ liệu nào ở đây và muốn gỡ, hãy mở Issue.

Vân tay SHA-256 của chứng chỉ ký: `4cfda84881c3dd017d2a1beef7a725dd7c845258cc5b824e2d19225257fa9103`
