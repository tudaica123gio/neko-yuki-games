package nekoyuki.crypt;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;

/**
 * Đọc gói tài nguyên đã mã hoá (.nbx) của Neko Yuki.
 *
 * Trong JAR/APK chỉ còn MỘT file mờ (ví dụ res.nbx). Mở ra bằng trình quản lý file sẽ không thấy
 * pn0.wav, bgm8.mp3... nữa — cả tên file lẫn nội dung đều đã mã hoá. Game nạp gói này rồi
 * giải mã từng tài nguyên trong bộ nhớ khi cần.
 *
 * Định dạng (các số là big-endian):
 *   "NBX1"        4 byte nhận dạng
 *   salt          16 byte muối (để trần, mỗi lần đóng gói một khác)
 *   flag          1 byte (1 = dòng khoá SHA-256)
 *   dirLen        4 byte
 *   dir           dirLen byte: danh mục đã mã hoá (nonce = 0)
 *   body          nội dung từng tài nguyên đã mã hoá (nonce = thứ tự + 1)
 * Danh mục sau khi giải mã:
 *   "NBOX1|<game>|<số mục>"
 *   "<tên>\t<độ dài>\t<dấu kiểm tra 16 byte hex>"   (mỗi mục một dòng)
 *
 * Dùng chung cho J2ME và Android/PC. Chỉ dùng java.io có sẵn trên CLDC 1.0, không số thực.
 */
public final class NekoBox {

    /** Ném ra khi gói hoặc một tài nguyên đã bị sửa, hoặc sai khoá. */
    public static class TamperedException extends IOException {
        public TamperedException(String message) {
            super(message);
        }
    }

    private final byte[] key;
    private final String game;
    private final String[] names;
    private final int[] lens;
    private final byte[][] tags;
    private final int[] offsets;
    private final byte[] data;

    /** Mở gói từ toàn bộ byte của file .nbx và mật khẩu của game. */
    public NekoBox(byte[] file, String passphrase) throws IOException {
        this.data = file;
        if (file.length < 25 || file[0] != 'N' || file[1] != 'B' || file[2] != 'X' || file[3] != '1')
            throw new TamperedException("Khong phai goi tai nguyen Neko Yuki (.nbx).");
        byte[] salt = new byte[16];
        System.arraycopy(file, 4, salt, 0, 16);
        // file[20] = flag (bỏ qua, hiện chỉ có 1 kiểu)
        int dirLen = i32(file, 21);
        int dirStart = 25;
        int bodyStart = dirStart + dirLen;
        if (dirLen < 0 || bodyStart > file.length)
            throw new TamperedException("Goi tai nguyen bi hong (danh muc sai).");
        this.key = NekoCrypt.deriveKey(passphrase, salt);

        byte[] dirCt = new byte[dirLen];
        System.arraycopy(file, dirStart, dirCt, 0, dirLen);
        NekoCrypt.crypt(key, NekoCrypt.nonce(0), dirCt, 0, dirLen);
        String dir;
        try {
            dir = new String(dirCt, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            dir = new String(dirCt);
        }

        String[] lines = split(dir, '\n');
        if (lines.length == 0 || !lines[0].startsWith("NBOX1|"))
            throw new TamperedException("Sai khoa hoac goi da bi sua.");   // giải mã ra rác -> sai khoá
        String[] head = split(lines[0], '|');
        this.game = head.length > 1 ? head[1] : "";
        int count = head.length > 2 ? parseInt(head[2]) : 0;

        this.names = new String[count];
        this.lens = new int[count];
        this.tags = new byte[count][];
        this.offsets = new int[count];
        int off = bodyStart;
        int got = 0;
        for (int i = 1; i < lines.length && got < count; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = split(lines[i], '\t');
            if (f.length < 3) throw new TamperedException("Danh muc goi bi hong.");
            names[got] = f[0];
            lens[got] = parseInt(f[1]);
            tags[got] = unhex(f[2]);
            offsets[got] = off;
            off += lens[got];
            got++;
        }
        if (got != count || off > file.length)
            throw new TamperedException("Goi tai nguyen khong day du (thieu tai nguyen).");
    }

    /** Tên game ghi trong gói. */
    public String game() {
        return game;
    }

    /** Danh sách tên tài nguyên trong gói. */
    public String[] names() {
        String[] c = new String[names.length];
        System.arraycopy(names, 0, c, 0, names.length);
        return c;
    }

    public boolean has(String name) {
        return indexOf(name) >= 0;
    }

    /**
     * Giải mã và trả về một tài nguyên. Nếu tài nguyên đã bị sửa (dấu kiểm tra lệch) thì
     * ném TamperedException — game nên coi đây là dấu hiệu bị can thiệp và hiện phòng khoá.
     */
    public byte[] read(String name) throws IOException {
        int idx = indexOf(name);
        if (idx < 0) throw new IOException("Khong co tai nguyen '" + name + "' trong goi.");
        int len = lens[idx];
        byte[] out = new byte[len];
        System.arraycopy(data, offsets[idx], out, 0, len);
        NekoCrypt.crypt(key, NekoCrypt.nonce(idx + 1), out, 0, len);
        byte[] t = NekoCrypt.tag16(out, 0, len);
        for (int i = 0; i < 16; i++) {
            if (t[i] != tags[idx][i])
                throw new TamperedException("Tai nguyen '" + name + "' da bi sua.");
        }
        return out;
    }

    /** Kiểm tra toàn bộ gói còn nguyên vẹn không (giải mã và so dấu mọi tài nguyên). */
    public boolean verifyAll() {
        for (int i = 0; i < names.length; i++) {
            try {
                read(names[i]);
            } catch (IOException e) {
                return false;
            }
        }
        return true;
    }

    private int indexOf(String name) {
        for (int i = 0; i < names.length; i++) if (names[i].equals(name)) return i;
        return -1;
    }

    // ------------------------------------------------------------------ tiện ích
    /** Đọc hết một luồng vào mảng byte (CLDC: không có readAllBytes). */
    public static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) bo.write(buf, 0, n);
        return bo.toByteArray();
    }

    private static int i32(byte[] b, int o) {
        return ((b[o] & 255) << 24) | ((b[o + 1] & 255) << 16) | ((b[o + 2] & 255) << 8) | (b[o + 3] & 255);
    }

    private static String[] split(String s, char sep) {
        int n = 1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == sep) n++;
        String[] out = new String[n];
        int start = 0, k = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == sep) {
                out[k++] = s.substring(start, i);
                start = i + 1;
            }
        }
        out[k] = s.substring(start);
        return out;
    }

    private static int parseInt(String s) {
        int v = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') break;
            v = v * 10 + (c - '0');
        }
        return v;
    }

    private static byte[] unhex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) ((hexVal(s.charAt(i * 2)) << 4) | hexVal(s.charAt(i * 2 + 1)));
        }
        return out;
    }

    private static int hexVal(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return 0;
    }
}
