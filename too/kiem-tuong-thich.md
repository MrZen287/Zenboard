# Kiểm thử tương thích ô nhập

## Quy tắc nhận dạng

- `TYPE_CLASS_TEXT`: bàn phím soạn Telex/VNI bình thường, có gợi ý.
- `TYPE_NULL` kèm cờ văn bản (`InputPolicy.editable`, ví dụ `0x220000` của Shopee): coi là ô văn bản, vẫn soạn và gợi ý.
- Mật khẩu, email, URL, số, điện thoại: nhập thẳng hoặc không tự sửa theo quy tắc cũ.
- Nếu `InputConnection.setComposingText()` trả về `false`, bàn phím chốt phần đã gõ, bật nhập thẳng cho phần còn lại của ô để không mất chữ.

## Đã kiểm chứng

| Ô nhập | Cách kiểm | Kết quả |
|---|---|---|
| Ô văn bản thường trong Cài đặt (đa dòng) | JVM + emulator `hoc`, `gap-mo`, `an-so`, `go.py 4–7` | Đạt |
| Ô tìm kiếm Shopee `inputType=0x220000` | Máy thật Galaxy Z Fold7, Android 17, Shopee 3.88.15 | Gõ `tieengs` ra `tiếng`; gợi ý `tối`, `tồi tệ`, `tội`, `tới` hiện |
| Ô văn bản và ô mật khẩu trên trang web Chrome | Emulator Android 15, `emu.py` luồng chính | Đạt; ô mật khẩu nhập trực tiếp |
| Ô có `TYPE_TEXT_FLAG_NO_SUGGESTIONS` | Luồng Google Chrome/thanh địa chỉ trước đây, `InputPolicy.editable` | Có dấu nhưng không tự sửa |
| Màn hình hẹp/rộng, gập/mở khi đang gõ | Emulator `gap-mo`, `an-so` | Đạt |
| Giao diện tối/sáng, dải điều hướng | Máy thật, BlackBerry tối trên hệ thống sáng | Khớp nền và biểu tượng |

## Chưa thể tự động hoá trong môi trường này

Zalo, Messenger, Facebook, TikTok, ứng dụng ngân hàng và các ô email/số điện thoại thật cần tài khoản/ứng dụng riêng; chưa đăng nhập và chưa gửi dữ liệu thử. Khi gặp ô lỗi, ghi lại tên ứng dụng, `inputType` trong `dumpsys input_method` và ảnh chụp; thêm vào bảng trên rồi chạy lại `benchViet`/`testViet`.

## Lệnh kiểm tra

```powershell
# JVM (18.507 ca)
. .\toolchain.ps1; & $gradle testViet
# Độ chính xác gợi ý, câu viết tay trong too/bench/du-lieu.txt
& $gradle benchViet
# Build bản Test cài song song (vn.labansung.trial)
& $gradle assembleDebug -PsideTest
```
