# Kho tài nguyên game của Neko Yuki

Kho này giúp game **nhẹ khi cài** và **chỉ tải tài nguyên của phần người chơi đang vào**.
Mọi việc đóng gói và phát hành đều chạy tự động.

- Bạn bỏ file tài nguyên vào đúng thư mục.
- GitHub tự nén thành gói, tính mã kiểm tra SHA-256 và đưa lên mục Releases.
- Game tải gói khi cần, đối chiếu mã kiểm tra, rồi lưu lại để lần sau không tải nữa.

## Thêm hoặc sửa tài nguyên

**Cách dễ nhất:** gửi file cho Claude và nói rõ game nào, gói nào. Claude sẽ đưa lên giúp.

**Tự làm trên web GitHub:**

1. Mở thư mục `games/<tên-game>/packs/<tên-gói>/` trong kho này.
2. Bấm **Add file → Upload files**, kéo file vào, bấm **Commit changes**.
3. Chờ khoảng một phút. Tab **Actions** hiện dấu tích xanh là gói mới đã được phát hành.

Muốn tạo gói mới thì tạo thư mục mới trong `packs/`. Tên game và tên gói chỉ dùng
chữ thường, số, dấu `-` và `_` (ví dụ `fnaf`, `night-1`, `music_hd`).

## Cấu hình thiết bị dùng chung

Mọi game có màn **Cấu hình thiết bị** theo một chuẩn chung: nút Tự động tối ưu, chọn hệ điều hành (có Android),
nút Tự tối ưu cho hệ điều hành đang chọn, độ phân giải, hiệu năng, đồ hoạ, điều khiển, bố cục, cỡ chữ.
Phần nhận diện máy và chọn cấu hình nằm trong `shared/device/NekoDevice.java`, cài vào game bằng
`python3 tools/install_device.py <thư mục src của game> [package]`. Chi tiết: [shared/device/README.md](shared/device/README.md).

## Khoá chống sửa dùng chung

Game bị sửa (xoá credits Neko Yuki, đổi dữ liệu hoặc tài nguyên) thì hiện phòng khoá "Just Neko Yuki" và không cho chơi.
Mỗi tài nguyên của Neko Yuki mang dấu bản quyền. Chi tiết và cách gắn vào game: [shared/guard/README.md](shared/guard/README.md).

## Sao lưu mã nguồn (bắt buộc sau mỗi bản build)

Mã nguồn mọi game phải được sao lưu lên kho Dev riêng tư `neko-yuki-dev` sau **mỗi** bản build, để không bao giờ phải làm lại từ đầu:

```bash
python3 tools/backup_source.py --dev-repo ../neko-yuki-dev --game ddlc --version 3.0 <thư mục hoặc .zip mã nguồn>
```

Mỗi game nằm ở `source/<game>/` trên nhánh main, mỗi lần sao lưu là một commit (giữ đủ lịch sử, lấy lại được mọi phiên bản),
kèm một dòng trong `source/INDEX.md`. Bỏ file sinh ra khi build; khoá ký APK chỉ lưu khi thêm `--include-keys`.

## Phát hành bản chơi lên GitHub

File nặng không gửi qua chat: dùng `tools/publish_build.py` để đẩy APK / JAR lên trang Phát hành (Releases) của kho game.
File trên 95 MB tự được cắt thành phần, GitHub Actions ghép lại, kiểm SHA-256 và tạo bản phát hành với đường tải cố định
`https://github.com/<chủ>/<kho>/releases/latest/download/<tên file>`. Mỗi game một kho Player công khai; mã nguồn và bản Dev
để trong kho Dev riêng tư. Chi tiết trong đầu file `tools/publish_build.py`; mẫu workflow ở `shared/release/`.

## Mã hoá tài nguyên

Tài nguyên trong JAR/APK được gộp thành một file mã hoá `res.nbx` (không còn `.wav`, `.png`, `.mp3` nằm trần
để chép/sửa), giải mã lúc chạy, sửa một byte là bị phát hiện. Chi tiết: [shared/crypt/README.md](shared/crypt/README.md).

## Cấu trúc thư mục

```
games/
  demo/                     một game
    packs/
      chapter1/             một gói = một phần của game
        img/title.png
        script.txt
      chapter2/
shared/credits/             ảnh đại diện và link dùng cho màn hình credits
shared/device/              module nhận diện máy + tự tối ưu dùng chung (NekoDevice) + bảng model máy
shared/guard/               khoá chống sửa + phòng khoá + ảnh Neko Yuki (NekoGuard)
shared/crypt/               mã hoá tài nguyên: gói res.nbx (NekoBox, NekoCrypt)
shared/release/             mẫu workflow phát hành + ghép file (dùng với tools/publish_build.py)
shared/android/             chuẩn APK cài được mọi máy Android (kiểm bằng tools/check_apk.py)
client/android-pc/          code tải tài nguyên cho Android và PC
client/j2me/                code tải tài nguyên cho J2ME
tools/                      script đóng gói (tự chạy, không cần đụng tới)
tests/                      bộ kiểm thử
```

Nên chia gói theo phần chơi: mỗi chương, mỗi đêm, nhạc, ảnh HD là một gói riêng.
Phần cốt lõi (menu, phần chơi đầu, credits) vẫn để trong bản cài để chơi được khi không có mạng.

## Địa chỉ tải

Mỗi game có một địa chỉ cố định:

```
https://github.com/tudaica123gio/neko-yuki-games/releases/download/assets-<tên-game>/
```

Trong đó có `manifest.txt` (danh sách gói) và các file gói `.zip` (Android/PC), `.npk` (J2ME).

## Dùng trong game

### Android và PC

Chép `client/android-pc/nekoyuki/assets/NekoAssets.java` vào project.

```java
NekoAssets assets = new NekoAssets(
    "https://github.com/tudaica123gio/neko-yuki-games/releases/download/assets-demo/",
    new File(getFilesDir(), "assets"));          // PC: new File("assets")

// Chạy trong luồng riêng, không chạy trên luồng giao diện.
try { assets.refreshManifest(); }
catch (IOException e) { assets.loadCachedManifest(); }   // mất mạng: dùng bản đã lưu

assets.ensurePack("chapter1", new NekoAssets.Progress() {
    public void onProgress(String pack, long done, long total) {
        // cập nhật thanh tiến trình
    }
});
InputStream in = assets.open("chapter1", "img/title.png");
```

### J2ME

Chép `Sha256.java` và `NekoAssetsME.java` trong `client/j2me/nekoyuki/assets/` vào project
(thêm `NekoMeter.java`, `NekoDownloadScreen.java` nếu dùng màn tải tài nguyên).
Cần MIDP 2.0 và JSR-75 (J2ME Loader có sẵn).

```java
NekoAssetsME assets = new NekoAssetsME(
    "https://github.com/tudaica123gio/neko-yuki-games/releases/download/assets-demo/",
    NekoAssetsME.defaultDir("demo"));

// Chạy trong Thread riêng.
try { assets.refreshManifest(); }
catch (IOException e) { assets.loadCachedManifest(); }

assets.ensurePack("chapter1", null);
byte[] png = assets.read("chapter1", "img/title.png");
Image img = Image.createImage(png, 0, png.length);
```

### Các hàm chính (giống nhau ở cả hai bản)

| Hàm | Tác dụng |
| --- | --- |
| `refreshManifest()` | Lấy danh sách gói mới nhất |
| `loadCachedManifest()` | Dùng danh sách đã lưu khi mất mạng |
| `isInstalled(gói)` | Gói đã có trên máy và đúng bản mới nhất chưa |
| `sizeOf(gói)` | Dung lượng cần tải, để hỏi người chơi trước khi tải |
| `ensurePack(gói, tiến trình)` | Tải gói nếu chưa có hoặc đã có bản mới |
| `verify(gói)` | Kiểm tra lại gói trên máy, trả về `false` nếu đã bị sửa |
| `open(gói, file)` / `read(gói, file)` | Đọc một file trong gói |
| `remove(gói)` | Xoá gói để giải phóng bộ nhớ |
| `cancel = true` | Dừng lượt tải đang chạy (file tải dở bị xoá, báo `CancelledException`) |

## Màn tải tài nguyên (bắt buộc khi game nặng)

Game nào nặng thì **tách tài nguyên nặng thành gói tải theo từng phần**, bản cài chỉ giữ phần cốt lõi
(menu, phần chơi đầu, credits, phòng khoá). Ngưỡng nên tách:

- J2ME: file JAR trên khoảng 1 MB (nhiều máy Java giới hạn JAR và heap chỉ khoảng 2 MB).
- Android: APK trên 100 MB (giới hạn APK của Google Play), hoặc tài nguyên chỉ dùng ở một phần chơi (ảnh HD, nhạc, video).

Khi người chơi vào phần chưa có tài nguyên, game hiện màn `NekoDownloadScreen`:

1. **Bảng thông báo**: tên phần chơi và dung lượng, yêu cầu Wi-Fi hoặc mạng di động (3G/4G/5G),
   khuyên dùng Wi-Fi khi tải nhiều, "chỉ tải một lần". Nút **Tải ngay** / **Để sau**.
2. **Đang tải**: thanh tiến trình **0% → 100%**, số MB đã tải / tổng, **tốc độ tải** (KB/s, MB/s),
   thời gian còn lại, gói thứ mấy trên mấy. Nút **Huỷ** (xoá phần tải dở, quay lại bảng thông báo;
   gói đã tải xong không phải tải lại).
3. **Tải xong**: thanh đầy 100%, game vào phần chơi.
4. **Lỗi**: mất mạng / máy chủ lỗi, hoặc gói tải về sai mã (bị sửa) thì báo rõ, nút **Thử lại** / **Để sau**.

Chép `NekoMeter.java` và `NekoDownloadScreen.java` (thư mục `client/j2me/nekoyuki/assets/`) vào game,
biên dịch với `-encoding UTF-8`. Dùng được cho J2ME và cho APK chạy lớp MIDP. Không dùng float.

```java
String[] packs = {"night1", "night1_music"};
if (NekoDownloadScreen.needed(assets, packs))
    scr = new NekoDownloadScreen(assets, packs, "Đêm 1", en);   // en = true: tiếng Anh

// trong paint (gọi repaint() đều đặn khi đang tải):
scr.paint(g, getWidth(), getHeight(), fontTieuDe, fontChu, System.currentTimeMillis()); // font null = font máy
// phím / chạm:
scr.key(getGameAction(keyCode));   scr.pointer(x, y);
// sau mỗi khung:
if (scr.state == NekoDownloadScreen.DONE)  vaoChoi();
if (scr.state == NekoDownloadScreen.LATER) veMenu();
```

`fontTieuDe` / `fontChu` là `NekoDownloadScreen.Text` bọc font của game (font bitmap đủ dấu tiếng Việt,
font to cho màn độ phân giải cao). Bản APK nên đặt `System.setProperty("nekoyuki.network", "wifi" | "mobile" | "none")`
theo loại mạng đang dùng để bảng thông báo nhắc đúng (đang dùng dữ liệu di động, hoặc chưa bật mạng).
Bản Android/PC thuần dùng `NekoMeter` (cùng file) để tính phần trăm, tốc độ, thời gian còn lại cho giao diện riêng.

## Chống sửa file

- Gói tải về sai mã SHA-256 sẽ bị huỷ và báo lỗi `TamperedException`. Game nên hiện
  cảnh báo "Tài nguyên không phải bản chính thức của Neko Yuki".
- Gọi `verify(gói)` khi mở game để phát hiện file trên máy bị sửa sau khi tải.
- Danh sách mã kiểm tra nằm trên kho GitHub này, chỉ chủ kho mới sửa được.

Giới hạn cần biết: cách này bảo vệ **tài nguyên tải về**. Nếu ai đó sửa chính file cài
(APK/JAR) thì họ cũng có thể gỡ đoạn kiểm tra. Vì vậy hãy luôn ghi rõ link tải chính
thức trên Facebook, YouTube và Discord.

## Giới hạn dung lượng

- Upload qua web: tối đa 25 MB mỗi file. File lớn hơn thì gửi cho Claude.
- Một file trong kho: tối đa 100 MB. Một gói phát hành: tối đa 2 GB.
- Nên giữ mỗi gói dưới 100 MB để tải được bằng mạng di động.

## Kiểm thử

```
bash tests/run.sh          # tải tài nguyên
bash tests/run_device.sh   # nhận diện máy + tự tối ưu
python3 tools/check_models.py   # bảng model máy
bash tests/run_guard.sh         # khoá chống sửa + phòng khoá
bash tests/run_download_ui.sh   # màn tải: thông báo, 0-100%, tốc độ, huỷ, lỗi (có ảnh chụp)
bash tests/run_crypt.sh         # mã hoá tài nguyên: giải mã, ẩn tên, phát hiện sửa
bash tests/run_publish.sh       # phát hành: cắt file lớn, ghép lại, kiểm SHA-256
bash tests/run_backup.sh        # sao lưu mã nguồn: lịch sử từng bản, bỏ file build, không ghi đè thay đổi của tab khác
bash tests/run_safearea.sh      # Android: vùng an toàn (lỗ camera A54 / Redmi 12), áp bản vá FNaF + DDLC
python3 tools/check_apk.py x.apk   # APK có cài được mọi máy không
```

Lệnh này đóng gói thử, dựng máy chủ giả lập GitHub, rồi chạy cả hai bản code tải:
tải gói, đối chiếu nội dung, phát hiện file bị sửa, chạy khi mất mạng và cập nhật gói.
