# Giấy phép

Giấy phép MIT trong [LICENSE](LICENSE) chỉ áp dụng cho phần mã do tác giả Zenboard viết. Các phần dưới đây có giấy phép riêng.

| Phần | Nguồn và giấy phép | Chi tiết |
|---|---|---|
| `src/main/java/viettelex` (trừ các bảng tần suất nêu ở dòng dưới) | [VietTelex](https://github.com/ptrinh/VietTelex), MIT, © 2026 Phil Trinh. Một số tệp đã lược bớt | [LICENSE-VietTelex.txt](src/main/assets/LICENSE-VietTelex.txt) |
| CommonSyllables và EnglishFrequency | Zenboard, tạo lại từ next-vi.txt và en-common.txt theo CC BY-SA 4.0 | [Trình tạo](too/tables.cjs) và [SHA-256](too/tables.json) |
| EnglishFreezePrefixes | VietTelex từ dữ liệu Google Books Ngram CC BY 3.0 và wikipedia-word-frequency MIT | [Ghi công](src/main/assets/LICENSES-data.txt) |
| `src/main/assets/emoji.bin` | Lấy từ VietTelex (MIT), dựng từ dữ liệu Unicode emoji-test và CLDR (Unicode License v3) | [LICENSE-Unicode.txt](src/main/assets/LICENSE-Unicode.txt), [LICENSE-VietTelex.txt](src/main/assets/LICENSE-VietTelex.txt) |
| `src/main/assets/am-tiet.txt`, `next-vi.bin` (nén từ `too/du-lieu/next-vi.txt`), `open-vi.txt` | CC BY-SA 4.0, đếm lại từ nhiều nguồn | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `src/main/assets/en-common.txt` | Rút từ wordfreq, CC BY-SA 4.0 | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `src/main/jniLibs/arm64-v8a/libzengiong.so` (mã ở `too/giong`) và mô hình `vi.tzf` tải lúc dựng | [tinyasr](https://github.com/dkaraush/tinyasr), Apache 2.0; mô hình huấn luyện chủ yếu từ YODAS v3 (CC BY 3.0) | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `silero_vad.onnx` tải lúc dựng | [Silero VAD](https://github.com/snakers4/silero-vad), MIT | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `src/main/res/raw/key_dan_*.ogg` | [Salamander Grand Piano V2](https://github.com/Tonejs/audio/tree/master/salamander), Alexander Holm, CC BY 3.0, đã cắt ngắn và chỉnh độ to | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `src/main/res/raw/key_vit_*.wav`, `key_ram_*.wav` | Freesound, CC0 1.0 | [LICENSES-data.txt](src/main/assets/LICENSES-data.txt) |
| `too/giong/thu.wav` | Một câu trong bộ [FLEURS](https://huggingface.co/datasets/google/fleurs), Google, CC BY 4.0, chỉ dùng để thử | |

Từ 0.7.6 không đóng gói keyprior.bin. Bảng phím Telex được dựng trong RAM từ tần suất của Zenboard và TelexSpell.

Ai dùng lại Zenboard phải giữ các ghi công trên và tuân theo giấy phép riêng của từng phần.

Từ 0.9.6 Zenboard không còn đóng gói bất kỳ thành phần nào của Nuance: đã gỡ bỏ libnative-lib.so, mô hình ALM3 (assets/ldb), assets/kdb và danh sách berry-vi.txt. Bộ gõ và tự sửa dùng hoàn toàn mã và dữ liệu có giấy phép của Zenboard.
