# BlackBerry Keyboard 4.1904.3.16701 và Zenboard

> Cập nhật 0.9.18: Berry chỉ còn là vẻ ngoài theo ảnh BlackBerry 10. Bố cục, cử chỉ, bảng ký hiệu và thanh công cụ giống các giao diện khác, nên cột Zenboard trong các bảng dưới đây chỉ còn giá trị tham khảo.

> Cập nhật 0.9.6: đã gỡ bỏ bộ dự đoán XT9/ALM3 của Nuance (file .so và mô hình lấy từ APK BlackBerry). Giao diện Berry (bố cục bốn hàng, thanh công cụ và thao tác vuốt) vẫn giữ nguyên; chỉ bỏ máy dự đoán của Nuance, bộ gõ và tự sửa dùng engine riêng của Zenboard. Phần "Phạm vi XT9" bên dưới chỉ còn để tham khảo lịch sử.


Nguồn đối chiếu là APK offline do người dùng gửi, gói com.blackberry.keyboard.mod. Máy ảo Android API 37, 1080 × 2400, 420 dpi, chế độ máy bay. Dùng ô tìm kiếm Settings để đối chiếu bàn phím cảm ứng. Tên tính năng tìm thấy trong tài nguyên không bảo đảm mọi ngôn ngữ hoặc máy đều bật được.

## Đã quan sát trên BlackBerry

| Thao tác hoặc giao diện | BlackBerry | Zenboard bản gộp |
|---|---|---|
| Gõ chữ | Bốn hàng, chữ thường khi tắt Shift, phím chức năng sẫm, hàng giữa 9 phím | Berry mặc định 4 hàng. VNI giữ hàng số. Có tùy chọn hàng số riêng |
| Vuốt ngang sang trái | Xóa từ trước con trỏ | Vuốt từ phím chữ để xóa một từ. Giữ thao tác kéo từ Backspace để xóa nhiều từ |
| Vuốt ngang sang phải ngay sau khi xóa | Khôi phục từ đã xóa | Khôi phục trong 5 giây khi chữ xung quanh vẫn khớp, không lưu vào đĩa. Tắt ở trường nhạy cảm hoặc không cho học |
| Vuốt xuống | Mở bảng ký hiệu có chữ nhỏ, vuốt lần nữa để đổi bảng | Vuốt xuống, chạm một ký hiệu rồi trở về chữ. Trang thứ ba trở lại chữ. Bố cục riêng khác khi chia đôi hoặc dùng cụm số bên cạnh |
| Chạm ?123 | Trang số và dấu, phím hai chấm dọc đổi trang | Tách trang cố định khỏi thao tác vuốt nhanh, giữ ABC để gọi mic |
| Thanh trên | Giọng nói, emoji, bàn phím, chọn văn bản và clipboard | Mẫu câu, emoji, cài đặt, chỉnh văn bản và clipboard. Tôn trọng yêu cầu trước về mic nằm ở phím chuyển chế độ |

## Có trong tài nguyên, hướng dẫn hoặc mã APK

| Chức năng | Trạng thái và giá trị sử dụng |
|---|---|
| Gợi ý trên chữ, vuốt lên nhận từ, dự đoán trên thanh | Zenboard có ba vị trí hiển thị. Hiệu ứng bay 64dp trong 340ms trên cả ba giao diện khi bật chuyển động |
| Kéo chậm sang hai phía để gọi cụm từ nhanh và bảng số | Tùy chọn Trượt chậm để mở bảng trong Berry, mặc định tắt để tránh xóa nhầm. Sang phải mở mẫu câu, trái mở số |
| Tùy biến từng ô bảng số với dấu hoặc emoji | Chưa chuyển. Hữu ích cho nhập liệu một tay |
| Nhấn đúp rồi trượt để điều khiển con trỏ | Chưa chuyển nguyên thao tác. Zenboard có kéo Space theo bốn hướng, giữ và kéo để chọn |
| Vuốt ngang trên Space chuyển bàn phím trước | Chưa chuyển vì đụng thao tác con trỏ. Có thể làm lựa chọn riêng |
| Lướt liên tục qua các chữ để viết từ | Có mô tả giới hạn ngôn ngữ. Chưa xác minh hỗ trợ tiếng Việt và chưa chuyển |
| Phím tắt, từ thay thế và macro | Ngày ngdd, giờ thgdd, phiên bản phbanr hoặc phbản, chốt bằng dấu cách. Ưu tiên từ tắt cá nhân |
| Dự đoán theo thói quen, tự sửa khi bấm cách, gợi ý emoji | Zenboard có học cá nhân, từ chối sửa bằng Backspace, dự đoán và emoji. XT9 chỉ dùng phần danh sách từ |
| Từ điển cá nhân, tải từ điển bổ sung, kết hợp ngôn ngữ tương thích | Có từ cá nhân và chế độ Việt/Anh. Chưa tích hợp dịch vụ tải gói BlackBerry |
| Chọn, cắt, sao chép, dán, chọn tất cả và lịch sử clipboard | Có bảng chỉnh sửa và bộ nhớ tạm của Zenboard |
| Chủ đề, tự viết hoa, âm lượng, thời lượng rung | Zenboard có cài đặt riêng |
| Bàn phím vật lý, vuốt và gán phím phần cứng | Dành cho thiết bị phù hợp, không ưu tiên Fold7 |

## Phạm vi XT9

Danh sách XT9 đã có trong nguồn 0.9.3. Đối chiếu tệp berry-vi.txt với bản trích Nuance trong bàn giao. Từ 7.822 mục giải mã ban đầu, còn 6.572 mục sau lọc, 1.177 mục ngoài từ điển chính. Từ mới này phục vụ gợi ý và bảo vệ từ ít gặp. Trong đường sửa nội bộ tăng 4% điểm cho ứng viên vốn thuộc từ điển chính, có trong XT9 và được mô hình nội bộ xác nhận theo từ phía trước. Bản 0.9.5 còn có đường dự đoán độc lập dùng toàn bộ tệp ALM3 tiếng Việt và libnative-lib.so ARM64 của Nuance trong dịch vụ Android riêng cùng quyền ứng dụng. Kết quả được trộn với ứng viên của Zenboard. Tệp mô hình và bộ chạy lấy từ APK người dùng cung cấp. Xem GIAY-PHEP.md về phạm vi giấy phép.

## Cách kiểm tra lại

Chọn Cài đặt Zenboard → Giao diện → Berry. Tắt ảnh nền, dùng hình dạng mặc định, chế độ Telex, một bàn phím liền và gợi ý trên phím để so với ảnh. Các thông số gốc được đo ở màn hình dọc. Không khẳng định giống từng pixel, đặc biệt với biểu tượng, phông hệ thống và thanh công cụ. Máy gập thật cần thử riêng.

Trong nguon, dùng PowerShell 7 và chạy các lệnh sau trên máy đã có khóa ký.

~~~powershell
. ./toolchain.ps1
& $gradle --offline testViet benchViet
pwsh -NoProfile -File ./build-signed.ps1
~~~
