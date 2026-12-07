package nekoyuki.crypt;

import java.io.UnsupportedEncodingException;

/**
 * Mã hoá tài nguyên của Neko Yuki. Dùng SHA-256 làm dòng khoá (keystream) theo kiểu đếm (CTR):
 * mỗi khối 32 byte khoá = SHA-256( K || nonce[8] || số_khối[4] ), rồi XOR với dữ liệu.
 * Giải mã và mã hoá là cùng một phép (XOR), nên một hàm dùng cho cả hai chiều.
 *
 * Chạy được trên mọi máy ảo Java kể cả J2ME CLDC 1.0: chỉ dùng SHA-256 thuần Java (lớp Sha256),
 * không số thực, không thư viện mã hoá của hệ thống (J2ME không có javax.crypto).
 *
 * MỨC BẢO VỆ (nói thật): đây là mã hoá để **chống bóc tách và sao chép tài nguyên trần**.
 * Khoá nằm trong chính file game, nên người rất rành vẫn có thể lấy lại khoá từ code.
 * Mục tiêu là chặn việc mở JAR/APK ra thấy ngay pn0.wav, bgm8.mp3... rồi chép/sửa — việc đó
 * sẽ không còn làm được dễ dàng. Muốn giấu cả code (các file .class) thì cần làm rối mã (ProGuard),
 * là việc khác với lớp này.
 */
public final class NekoCrypt {

    private NekoCrypt() {
    }

    /** Tạo khoá 32 byte từ mật khẩu của game và muối (salt) ngẫu nhiên của mỗi lần đóng gói. */
    public static byte[] deriveKey(String passphrase, byte[] salt) {
        Sha256 s = new Sha256();
        byte[] p = utf8(passphrase);
        s.update(p, 0, p.length);
        s.update(salt, 0, salt.length);
        return s.digest();
    }

    /** XOR dữ liệu với dòng khoá sinh từ (key, nonce). Sửa trực tiếp trên mảng data. */
    public static void crypt(byte[] key, byte[] nonce8, byte[] data, int off, int len) {
        Sha256 s = new Sha256();
        byte[] ctr = new byte[4];
        byte[] block;
        int i = 0;
        int done = 0;
        while (done < len) {
            ctr[0] = (byte) (i >>> 24);
            ctr[1] = (byte) (i >>> 16);
            ctr[2] = (byte) (i >>> 8);
            ctr[3] = (byte) i;
            s.update(key, 0, key.length);
            s.update(nonce8, 0, nonce8.length);
            s.update(ctr, 0, 4);
            block = s.digest();                 // 32 byte khoá cho khối này; digest() tự reset
            int n = len - done;
            if (n > 32) n = 32;
            for (int j = 0; j < n; j++) data[off + done + j] ^= block[j];
            done += n;
            i++;
        }
    }

    /** Trả về bản sao đã XOR (không đụng tới mảng gốc). */
    public static byte[] crypt(byte[] key, byte[] nonce8, byte[] data) {
        byte[] out = new byte[data.length];
        System.arraycopy(data, 0, out, 0, data.length);
        crypt(key, nonce8, out, 0, out.length);
        return out;
    }

    /** nonce 8 byte từ một số nguyên (dùng cho mỗi mục trong gói). */
    public static byte[] nonce(long value) {
        byte[] n = new byte[8];
        for (int i = 7; i >= 0; i--) {
            n[i] = (byte) value;
            value >>>= 8;
        }
        return n;
    }

    /** 16 byte đầu của SHA-256(data) — dấu kiểm tra ngắn để phát hiện tài nguyên bị sửa. */
    public static byte[] tag16(byte[] data, int off, int len) {
        Sha256 s = new Sha256();
        s.update(data, off, len);
        byte[] d = s.digest();
        byte[] t = new byte[16];
        System.arraycopy(d, 0, t, 0, 16);
        return t;
    }

    public static String hex(byte[] b) {
        String digits = "0123456789abcdef";
        StringBuffer sb = new StringBuffer(b.length * 2);
        for (int i = 0; i < b.length; i++) {
            sb.append(digits.charAt((b[i] >> 4) & 15));
            sb.append(digits.charAt(b[i] & 15));
        }
        return sb.toString();
    }

    static byte[] utf8(String s) {
        try {
            return s.getBytes("UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s.getBytes();
        }
    }
}
