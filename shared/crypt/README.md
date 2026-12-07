# Mã hoá tài nguyên (chống bóc tách JAR/APK)

Game không mã hoá thì ai mở JAR/APK bằng trình quản lý file cũng thấy ngay `pn0.wav`, `bgm8.mp3`,
`img/title.png`... và chép hoặc thay thế được. Module này gộp toàn bộ tài nguyên thành **một file mờ**
`res.nbx`: cả tên file lẫn nội dung đều đã mã hoá, trong game mới giải mã lúc chạy.

## Cách dùng

1. Đóng gói (máy của dev):

   ```
   python3 tools/build_box.py --src res/ --out res.nbx --game ddlc --pass "<mật khẩu của game>"
   ```

   Bỏ `res.nbx` vào JAR/APK **thay cho** các file tài nguyên trần.

2. Chép thư mục `shared/crypt/nekoyuki/crypt/` (`Sha256`, `NekoCrypt`, `NekoBox`) vào game.
   Dùng chung cho J2ME (CLDC 1.0, không số thực) và Android/PC. Biên dịch với `-encoding UTF-8`.

3. Trong game:

   ```java
   NekoBox box = new NekoBox(NekoBox.readAll(getClass().getResourceAsStream("/res.nbx")), MAT_KHAU);
   byte[] png = box.read("img/title.png");
   Image img = Image.createImage(png, 0, png.length);
   ```

   `read()` ném `NekoBox.TamperedException` nếu tài nguyên bị sửa hoặc thay thế → game hiện phòng khoá
   "Just Neko Yuki" (xem [../guard/README.md](../guard/README.md)). Gọi `box.verifyAll()` khi mở game để kiểm tra cả gói.

## Mật khẩu

- Mật khẩu ở bước 1 và chuỗi `MAT_KHAU` trong game phải giống nhau.
- **Không đưa mật khẩu lên kho công khai.** Để trong kho Dev riêng tư.
- Mỗi game một mật khẩu riêng. Mỗi lần đóng gói có muối (salt) ngẫu nhiên nên file `.nbx` mỗi bản đều khác nhau.

## Mức bảo vệ (nói thật)

- Chặn được: mở JAR/APK ra xem, chép, thay file tài nguyên trần (như ảnh chụp `MonikaAfterStory.jar`).
- Phát hiện được: sửa hoặc thay một tài nguyên trong gói (dấu kiểm tra SHA-256 lệch).
- Không chặn tuyệt đối được: khoá nằm trong chính game, người rất rành có thể dịch ngược code để lấy khoá.
  Mọi game chạy trên máy người chơi đều vậy. Nên làm rối thêm code (`.class`) bằng ProGuard khi xuất bản.

## Kiểm thử

```
bash tests/run_crypt.sh
```

Đóng gói bằng Python, giải mã bằng Java: khớp từng byte, không thấy tên/nội dung trần trong file,
sai mật khẩu không mở được, sửa 1 byte là bị phát hiện.
