# Zenboard 0.9.6 · mã 45

- Vuốt xuống trên bất kỳ phím chữ, số hoặc dấu nào cũng mở bảng ký hiệu, và luôn mở trang thứ nhất. Vuốt lần nữa sang trang hai, lần ba về chữ. Phím số và dấu chỉ nhận vuốt xuống để vuốt ngang trên hàng số vẫn mở emoji.
- Hiệu ứng tan biến làm lại: chữ vỡ thành hàng nghìn hạt mịn, quét từ phải sang trái, hạt bay lên, dạt theo gió, lắc nhẹ, nhỏ dần, ngả màu rồi mờ hẳn, có hạt sáng lấp lánh. Kéo dài khoảng 1,5 giây (trước đây 0,3 đến 0,4 giây). Áp dụng cho xóa bằng kéo ⌫, nút × của thanh dán và hiệu ứng đóng.
- Đưa lại mục Mời Zen một ly cà phê trong Cài đặt → Giới thiệu.
- Bảng từ được nén lại: tệp giảm từ 7,0 xuống 2,2 MB, nạp nhanh hơn khoảng hai lần rưỡi và tốn khoảng một nửa bộ nhớ khi đo trên máy tính. Gợi ý và sửa lỗi cho kết quả như trước khi nén.
- Gỡ bỏ hoàn toàn bộ XT9/ALM3 của Nuance, gồm thư viện, mô hình, danh sách từ, dịch vụ :alm và các công tắc liên quan. Sửa lỗi và gợi ý nay chỉ dùng phần của Zenboard. Các từ do XT9 tự học không còn được dùng; từ do Zenboard học vẫn giữ nguyên.
- APK còn khoảng 6,3 MB, bằng một nửa bản 0.9.5.

# Zenboard 0.9.5 · mã 44

- Nhãn xóa đếm từ trong vùng chọn đã xác nhận. Thả tay chỉ xóa đúng vùng đó. Hiệu ứng dùng hình chữ của dòng cuối tại con trỏ.

- Kéo phím ⌫ sang trái để chọn tối đa tám từ. Kéo về điểm đầu để hủy. Thả để xóa và vuốt phải trong 5 giây để khôi phục ở ô nhập thông thường. Nếu ứng dụng không hỗ trợ vùng chọn hoặc vị trí con trỏ, phần xem trước và hiệu ứng có thể bị giới hạn.
- XT9 tham gia sửa lỗi khi có kết quả trước lúc chốt từ. Giữ ưu tiên cho từ gõ tắt, lựa chọn cá nhân và bảng sửa cố định. Khi hai mô hình bất đồng, giữ chữ gốc và cho chọn gợi ý. XT9 có thể tự sửa đảo hai chữ liền kề hoặc lặp một chữ nếu từ đích có trong từ điển.
- Sửa lỗi và gợi ý có hai công tắc riêng cho tự sửa XT9 và học XT9. Học cần bật ALM3 và học cá nhân. Hai tệp học dành cho bố cục rộng từ 600 dp và bố cục hẹp hoặc nổi. Xóa các từ đã học đặt lại cả hai.
- Dịch vụ nội bộ :alm chạy cùng quyền ứng dụng, gồm quyền Internet. Phần tích hợp XT9 xử lý cục bộ. Dữ liệu DLM nằm trong no_backup/nuance, không mã hóa riêng và không nằm trong bản sao lưu Zenboard.

# Zenboard 0.9.4 · mã 42

- Vuốt trái xóa một từ, phải khôi phục trong 5 giây, xuống nhập ký hiệu nhanh trên Samsung, Berry và Kính lỏng. Khi ẩn hàng số, vuốt trái từ dấu chấm để mở emoji.
- Vuốt chọn từ dùng chuyển động 340 ms, 64dp. Bỏ nảy ở ngưỡng nhận, tránh chạy hai hiệu ứng cùng lúc trên Space.
- ALM3 tiếng Việt chạy ngoại tuyến trên ARM64. Gợi ý mới dùng tối đa ba từ ngữ cảnh, kết hợp bộ đoán hiện tại. Có thể tắt trong Sửa lỗi và gợi ý.

# Zenboard 0.9.3

- Khi vuốt lên chọn từ, chữ tiếp tục bay theo tốc độ thả tay, chậm dần và mờ hẳn trước khi biến mất.
- Chữ thu nhẹ khi bay, giữ nét viền và bóng lúc vừa rời phím. Vẫn bay thẳng 80dp trong một giây trên Samsung, Berry và Kính lỏng.
- Đồng bộ chuyển động minh họa trong hướng dẫn.
## Bản gộp Berry, mã 41

- Chọn Giao diện → Berry để dùng bố cục bốn hàng, thanh công cụ và thao tác vuốt của Berry. Vuốt trái xóa từ, vuốt phải ngay sau đó khôi phục và vuốt xuống để nhập nhanh ký hiệu.
- Chữ trên phím cách cho biết kết quả chốt từ. XT9 hỗ trợ xếp hạng theo ngữ cảnh. Màn hình chia đôi giới hạn nhãn ở từng nửa.
- Xem BLACKBERRY.md để biết cách thử, giới hạn của dữ liệu trích và khác biệt còn lại.
