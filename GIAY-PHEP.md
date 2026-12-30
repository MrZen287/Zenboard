# Giấy phép

Giấy phép MIT trong [LICENSE](LICENSE) chỉ áp dụng cho phần mã do tác giả Zenboard viết. Các phần dưới đây có giấy phép riêng.

| Phần | Nguồn và giấy phép | Chi tiết |
|---|---|---|
| `src/main/java/viettelex` (trừ các bảng tần suất nêu ở dòng dưới) | [VietTelex](https://github.com/ptrinh/VietTelex), MIT, © 2026 Phil Trinh. Một số tệp đã lược bớt | [LICENSE-VietTelex.txt](src/main/assets/LICENSE-VietTelex.txt) |
| CommonSyllables và EnglishFrequency | Zenboard, tạo lại từ next-vi.txt và en-common.txt theo CC BY-SA 4.0 | [Trình tạo](too/tables.cjs) và [SHA-256](too/tables.json) |
| EnglishFreezePrefixes | VietTelex từ dữ liệu Google Books Ngram CC BY 3.0 và wikipedia-word-frequency MIT | [Ghi công](src/main/assets/LICENSES-data.txt) |
| `src/main/assets/emoji.bin` | Lấy từ VietTelex (MIT), dựng từ dữ liệu Unicode emoji-test và CLDR (Unicode License v3) | [LICENSE-Unicode.txt](src/main/assets/LICENSE-Unicode.txt), [LICENSE-VietTelex.txt](src/main/assets/LICENSE-VietTelex.txt) |
| `src/main/assets/am-tiet.txt`, `next-vi.txt`, `open-vi.txt` | CC BY-SA 4.0, đếm lại từ nhiều nguồn | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `src/main/assets/en-common.txt` | Rút từ wordfreq, CC BY-SA 4.0 | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |

Từ 0.7.6 không đóng gói keyprior.bin. Bảng phím Telex được dựng trong RAM từ tần suất của Zenboard và TelexSpell.

Ai dùng lại Zenboard phải giữ các ghi công trên và tuân theo giấy phép riêng của từng phần.

Danh sách berry-vi.txt có nguồn từ XT9/ALM3 của Nuance. Giấy phép MIT của mã Zenboard không cấp quyền phân phối lại danh sách này cho bên thứ ba.

## Thành phần Nuance của bản 0.9.5

Bộ chạy ARM64 libnative-lib.so, assets/ldb/Blackberry_1305_r1-8_VIlsUN_xt9_ALM3.ldb, assets/kdb/qwerty_vkb.xml và danh sách berry-vi.txt bắt nguồn từ APK BlackBerry Keyboard 4.1904.3.16701 bản offline người dùng cung cấp. Đầu tệp LDB ghi ©2001-2017 Nuance Communications. Chủ dự án xác nhận có quyền phân phối bản đầy đủ. Các thành phần Nuance không thuộc giấy phép MIT của Zenboard.
