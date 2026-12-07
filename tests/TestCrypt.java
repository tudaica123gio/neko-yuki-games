import java.io.*;
import java.nio.file.Files;
import java.util.*;
import nekoyuki.crypt.NekoBox;
import nekoyuki.crypt.NekoCrypt;

/** Kiem thu goi tai nguyen ma hoa: giai ma khop ban goc, an ten file, phat hien sua doi, sai khoa thi hong. */
public class TestCrypt {
    static int checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError("FAIL: " + what); System.out.println("  ok  " + what); }

    static List<String> walk(File root, File d, List<String> out) {
        File[] kids = d.listFiles(); Arrays.sort(kids);
        for (File k : kids) { if (k.isDirectory()) walk(root, k, out); else out.add(root.toURI().relativize(k.toURI()).getPath()); }
        return out;
    }
    static boolean contains(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return true;
        }
        return false;
    }

    public static void main(String[] a) throws Exception {
        File nbx = new File(a[0]); File src = new File(a[1]); String pass = a[2];
        byte[] file = Files.readAllBytes(nbx.toPath());

        System.out.println("== file .nbx khong lo tai nguyen tran");
        check(file[0] == 'N' && file[1] == 'B' && file[2] == 'X' && file[3] == '1', "co nhan dang NBX1");
        check(!contains(file, "pn0.wav".getBytes("UTF-8")), "khong thay ten 'pn0.wav' trong file");
        check(!contains(file, "bgm8".getBytes("UTF-8")), "khong thay ten 'bgm8' trong file");
        check(!contains(file, "NBOX1".getBytes("UTF-8")), "danh muc da ma hoa (khong thay 'NBOX1')");
        byte[] title = Files.readAllBytes(new File(src, "img/title.png").toPath());
        check(!contains(file, Arrays.copyOfRange(title, 0, 32)), "noi dung title.png khong nam tran trong file");

        System.out.println("== mo bang mat khau dung, giai ma khop ban goc");
        NekoBox box = new NekoBox(file, pass);
        List<String> names = walk(src, src, new ArrayList<String>());
        check(box.names().length == names.size(), "du so tai nguyen: " + names.size());
        for (String name : names) {
            check(box.has(name), "co tai nguyen " + name);
            byte[] want = Files.readAllBytes(new File(src, name).toPath());
            check(Arrays.equals(box.read(name), want), "giai ma khop ban goc: " + name);
        }
        check(box.verifyAll(), "verifyAll() = true khi goi nguyen ven");

        System.out.println("== sai mat khau thi khong mo duoc");
        boolean threw = false;
        try { new NekoBox(file, pass + "x"); } catch (IOException e) { threw = true; }
        check(threw, "sai mat khau -> bao loi, khong giai ma ra tai nguyen");

        System.out.println("== tai nguyen bi sua -> bi phat hien");
        byte[] bad = file.clone();
        bad[bad.length - 1] ^= 0x01;                 // sua 1 byte cuoi (thuoc tai nguyen cuoi)
        NekoBox box2 = new NekoBox(bad, pass);        // danh muc con nguyen -> van mo duoc
        String last = box2.names()[box2.names().length - 1];
        threw = false;
        try { box2.read(last); } catch (NekoBox.TamperedException e) { threw = true; }
        check(threw, "tai nguyen bi sua (" + last + ") -> TamperedException");
        check(!box2.verifyAll(), "verifyAll() = false khi co tai nguyen bi sua");

        System.out.println("== NekoCrypt: ma hoa roi giai ma lai ra nhu cu");
        byte[] msg = new byte[5000]; new Random(7).nextBytes(msg);
        byte[] key = NekoCrypt.deriveKey(pass, new byte[16]);
        byte[] enc = NekoCrypt.crypt(key, NekoCrypt.nonce(3), msg);
        check(!Arrays.equals(enc, msg), "ma hoa xong khac ban goc");
        byte[] dec = NekoCrypt.crypt(key, NekoCrypt.nonce(3), enc);
        check(Arrays.equals(dec, msg), "giai ma lai ra dung ban goc");
        check(!Arrays.equals(NekoCrypt.crypt(key, NekoCrypt.nonce(4), msg), enc), "nonce khac -> dong khoa khac");

        System.out.println("CRYPT: " + checks + " kiem tra deu dat");
    }
}
