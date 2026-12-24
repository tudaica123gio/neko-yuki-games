# APK cài được trên mọi máy Android

Chuẩn cho APK của mọi game Neko Yuki. Trước khi phát hành, chạy:

```
python3 tools/check_apk.py <file.apk>
```

Kết quả phải là "CAI DUOC". Sau đó chạy `python3 tools/verify_sig.py <file.apk>` (phải "DAT") để chắc bản
chính chủ không tự hiện "game đã bị sửa đổi". Công cụ tìm các nguyên nhân gây lỗi "Đã xảy ra sự cố khi phân tích cú pháp gói" và
"Chưa cài đặt ứng dụng". Nó chỉ kiểm tra cấu trúc, không kiểm tra chữ ký có hợp lệ về mặt mã hoá hay không.
Muốn kiểm tra chữ ký thì dùng `apksigner verify`.

## Chuẩn

| Mục | Giá trị | Vì sao |
| --- | --- | --- |
| minSdk | 21 (Android 5.0) | phủ gần như mọi máy còn dùng; dưới 21 cần sửa và thử thêm phần chạy MIDP |
| targetSdk | 36 (Android 16) | chuẩn Google Play; lên 36 phải xử lý nút Back kiểu mới (OnBackInvokedCallback) |
| Chữ ký | v1 + v2 + v3 | v1 cho Android 5-6; v2/v3 bắt buộc từ Android 11 khi targetSdk ≥ 30 |
| resources.arsc | lưu không nén, căn lề 4 byte (`zipalign -p 4`) | Android 11+ từ chối cài nếu sai |
| classes.dex | dịch với `--min-api 21` (dex 035) | dex mới hơn không chạy trên máy cũ |
| Thư viện native | không dùng, hoặc đủ armeabi-v7a + arm64-v8a (+ x86 / x86_64) | thiếu chip nào thì máy đó không cài được |
| `android:exported` | ghi rõ cho Activity có intent-filter | thiếu là lỗi phân tích gói từ Android 12 |
| testOnly / debuggable | không bật ở bản người chơi | testOnly không cài tay được; debuggable bị Play Protect cảnh báo |
| Khoá ký | một khoá cố định cho mọi phiên bản | đổi khoá thì bản mới không cài đè lên bản cũ được |

## Máy thử chính

| Máy | Màn | Chip / RAM | Android | Cần kiểm |
| --- | --- | --- | --- | --- |
| **Samsung Galaxy A54 5G** (máy chính) | 6.4" 1080x2340, 19.5:9, 120 Hz, lỗ camera | Exynos 1380, Mali-G68 MP5 / 6–8 GB | 13 → 16 (One UI 8.5) | vùng an toàn, nút Quay lại kiểu Android 16, bản chất lượng cao nhất |
| **Xiaomi Redmi 12** | 6.79" 1080x2460, 20.5:9, 90 Hz, lỗ camera | Helio G88, Mali-G52 MC2 / 2–8 GB, eMMC | 13 → 14–15 (HyperOS) | màn dài nhất, GPU yếu: giảm hiệu ứng nặng, nạp tài nguyên trước |

Chi tiết: [`shared/device/models/test_devices.csv`](../device/models/test_devices.csv). Mỗi bản APK trước khi phát hành phải chạy thử trên **cả hai máy**.

## Lỗ camera và vẽ tràn viền (Android 15–16)

Game bật toàn màn hình và vẽ cả vào vùng tai thỏ. Từ Android 15 (targetSdk 35+), app bị vẽ tràn viền; với targetSdk 36 trên máy
Android 16 thì không tắt được nữa. Khi xoay ngang, lỗ camera của A54 / Redmi 12 nằm ở mép trái hoặc phải, giữa chiều cao màn:
đè lên nút menu DDLC, nút cửa / đèn FNaF.

**Quy tắc: nền phủ kín màn, chỉ nút và chữ lùi vào vùng an toàn. Không để viền đen quanh game.**

- Game vẽ riêng được nền: vẽ nền ra cả màn, chỉ dời nút và chữ vào trong lề.
- Game chạy trong WebView: không gọi `setPadding` theo lề. Báo lề cho trang web, trang tự lùi nút vào.
- Nền và nút nằm chung một khung hình (FNaF, DDLC): dùng `NekoSafeArea.drawFrame`, phần lề được lấp bằng mép hình.

Lớp dùng chung: [`nekoyuki/android/NekoSafeArea.java`](nekoyuki/android/NekoSafeArea.java) (đọc lề của lỗ camera, cân hai bên). Bản vá có sẵn (áp bằng `patch -p1` ở thư mục mã nguồn game):

- FNaF: [`integration/fnaf_MidpView_safearea.diff`](integration/fnaf_MidpView_safearea.diff) + chép `NekoSafeArea.java` vào `android/java/nekoyuki/android/`
- DDLC: [`integration/ddlc_Host_safearea.diff`](integration/ddlc_Host_safearea.diff), [`integration/ddlc_MainActivity_safearea.diff`](integration/ddlc_MainActivity_safearea.diff) + chép vào `android/src/nekoyuki/android/`

Kiểm: `bash tests/run_safearea.sh <mã nguồn FNaF> <mã nguồn DDLC>` (áp bản vá + biên dịch với Android 16).
Cập nhật 2026-12-24: bản vá không còn tô đen phần lề. Đã biên dịch và vẽ thử trên máy tính, chưa chạy trên máy thật.
Đã thử 2026-12-14 (bản vá cũ): APK FNaF 4.7 có vùng an toàn build được, ký đúng khoá, `check_apk.py` báo cài được Android 5.0 → 16.

## Nút Quay lại trên Android 16

App đặt targetSdk 36 chạy trên Android 16: `onBackPressed` không còn được gọi và phím `KEYCODE_BACK` không còn được gửi,
vuốt Quay lại có thể thoát thẳng game. FNaF đã xử lý đúng: manifest `android:enableOnBackInvokedCallback="false"` **và**
đăng ký `OnBackInvokedCallback` (`BackCb.java`) để dự phòng. DDLC (v2.5 đặt targetSdk 35) chưa có `BackCb`:
**trước khi nâng DDLC lên targetSdk 36 phải thêm cách xử lý như FNaF**, rồi thử vuốt Quay lại trên Galaxy A54.

## Phát hành

- **Gửi APK thành file riêng**, không chỉ để trong file ZIP. Bấm vào APK nằm trong ZIP (xem trong trình quản lý file)
  sẽ báo lỗi phân tích gói. Bắt buộc phải giải nén ra trước khi cài.
- **Ghi dung lượng và mã SHA-256 của APK** cạnh link tải, để người chơi biết file tải về có đủ không. Gửi qua
  Zalo / Messenger hoặc tải bị ngắt có thể làm file thiếu.
- **Máy Xiaomi / Redmi (HyperOS):** cho phép "Cài ứng dụng không rõ nguồn gốc" cho app quản lý file đang dùng.

## Đã kiểm

DDLC v2.6 bản người chơi (90,3 MB, nhánh apk-smoke) đạt:
- minSdk 21, targetSdk 35, dex 035;
- không có thư viện native;
- chữ ký v1 + v2 + v3;
- resources.arsc lưu không nén và căn lề đúng.

Công cụ cũng bắt đúng 4 kiểu file hỏng: bị cắt ngắn, đóng gói lại sai, APK nằm trong ZIP, file khác đổi đuôi.
