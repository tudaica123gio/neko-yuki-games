import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URL;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import nekoyuki.assets.NekoAssetsME;
import nekoyuki.assets.NekoDownloadScreen;
import nekoyuki.assets.NekoMeter;

/** Kiem thu man tai tai nguyen: hoi -> dang tai (0..100%, toc do) -> huy -> tai lai -> xong; loi mang; goi bi sua. */
public class TestDownloadUI {
    static int checks = 0;
    static File shots;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError("FAIL: " + what); System.out.println("  ok  " + what); }
    static void shot(NekoDownloadScreen s, int w, int h, String tag) throws IOException {
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        s.paint(new Graphics(bi), w, h, null, null, System.currentTimeMillis());
        ImageIO.write(bi, "png", new File(shots, w + "x" + h + "_" + tag + ".png"));
    }
    static void shotAll(NekoDownloadScreen s, String tag) throws IOException {
        int[][] sz = {{240, 320}, {320, 240}, {360, 640}, {640, 360}, {720, 1600}};
        for (int[] d : sz) shot(s, d[0], d[1], tag);
    }
    static void waitFor(NekoDownloadScreen s, int state, long ms) throws Exception {
        long end = System.currentTimeMillis() + ms;
        while (s.state != state && System.currentTimeMillis() < end) Thread.sleep(20);
    }
    static void click(NekoDownloadScreen s, int i) {
        int[] b = s.button(i);
        s.pointer(b[0] + b[2] / 2, b[1] + b[3] / 2);
    }

    public static void main(String[] a) throws Exception {
        String server = a[0]; shots = new File(a[1]); File src = new File(a[2]); shots.mkdirs();
        String[] packs = {"chuong1", "chuong2", "nhac"};

        System.out.println("== NekoMeter");
        check(NekoMeter.size(512 * 1024).equals("512 KB"), "512 KB");
        check(NekoMeter.size(12 * 1024 * 1024 + 300 * 1024).equals("12,2 MB"), "12,2 MB: " + NekoMeter.size(12 * 1024 * 1024 + 300 * 1024));
        check(NekoMeter.size(1024L * 1024 * 1024 * 3 / 2).equals("1,50 GB"), "1,50 GB");
        check(NekoMeter.speedText(350 * 1024).equals("350 KB/s"), "350 KB/s");
        check(NekoMeter.speedText(1310720).equals("1,2 MB/s"), "1,2 MB/s");
        check(NekoMeter.eta(25, false).equals("còn khoảng 25 giây"), "con khoang 25 giay");
        check(NekoMeter.eta(190, false).equals("còn khoảng 3 phút 10 giây"), "3 phut 10 giay");
        check(NekoMeter.eta(190, true).equals("about 3 min 10 s left"), "EN eta");
        NekoMeter m = new NekoMeter(10_000_000, 0);
        for (int t = 250; t <= 5000; t += 250) m.set(t * 1000L, t);   // 1 000 000 byte / giay
        check(m.percent() == 50, "50% sau 5 000 000 / 10 000 000 byte");
        long sp = m.speed(5000);
        check(Math.abs(sp - 1_000_000) < 20_000, "toc do ~1 000 000 B/s: " + sp);
        check(Math.abs(m.etaSeconds(5000) - 5) <= 1, "con ~5 giay: " + m.etaSeconds(5000));
        NekoMeter z = new NekoMeter(0, 0);
        check(z.percent() == 0 && z.speed(100) == 0 && z.etaSeconds(100) == -1, "chua co du lieu: 0%, chua biet toc do");

        System.out.println("== loi mang (may chu khong chay)");
        NekoAssetsME dead = new NekoAssetsME("http://127.0.0.1:1/dl/", NekoAssetsME.defaultDir("uidead"));
        NekoDownloadScreen sd = new NekoDownloadScreen(dead, packs, "Chương 1", false);
        check(sd.totalBytes() == -1, "chua co danh sach goi: chua biet dung luong");
        shot(sd, 240, 320, "0_hoi_chua_biet_dung_luong");
        sd.key(Canvas.FIRE);                       // Tai ngay
        waitFor(sd, NekoDownloadScreen.ERROR, 5000);
        check(sd.state == NekoDownloadScreen.ERROR && sd.error == NekoDownloadScreen.ERR_NET, "khong co mang -> bao loi ket noi");
        shotAll(sd, "5_loi_mang");
        sd.key(Canvas.RIGHT); sd.key(Canvas.FIRE);
        check(sd.state == NekoDownloadScreen.LATER, "'De sau' -> quay ve menu");

        System.out.println("== hoi truoc khi tai");
        NekoAssetsME as = new NekoAssetsME(server + "/dl/", NekoAssetsME.defaultDir("uidemo"));
        as.refreshManifest();
        check(NekoDownloadScreen.needed(as, packs), "can tai tai nguyen");
        NekoDownloadScreen s = new NekoDownloadScreen(as, packs, "Chương 1: Câu lạc bộ", false);
        long total = 0; for (String p : packs) total += as.sizeOf(p);
        check(s.totalBytes() == total, "tong dung luong = tong 3 goi (" + NekoMeter.size(total) + ")");
        shotAll(s, "1_hoi");
        System.setProperty("nekoyuki.network", "mobile");
        long big = NekoDownloadScreen.BIG; NekoDownloadScreen.BIG = 1024 * 1024;
        shot(s, 360, 640, "1b_hoi_du_lieu_di_dong");
        System.setProperty("nekoyuki.network", "none");
        shot(s, 360, 640, "1c_hoi_khong_co_mang");
        System.setProperty("nekoyuki.network", ""); NekoDownloadScreen.BIG = big;
        s.en = true; shot(s, 360, 640, "1d_hoi_EN"); s.en = false;

        System.out.println("== dang tai, roi huy");
        click(s, 0);                               // cham "Tai ngay"
        check(s.state == NekoDownloadScreen.RUN, "bam Tai ngay -> dang tai");
        long end = System.currentTimeMillis() + 20000;
        while (s.percent() < 37 && System.currentTimeMillis() < end) Thread.sleep(10);
        check(s.percent() >= 37 && s.percent() < 100, "tien trinh chay: " + s.percent() + "%");
        Thread.sleep(600);
        long spd = s.speed();
        check(spd > 100 * 1024, "co toc do tai: " + NekoMeter.speedText(spd));
        shotAll(s, "2_dang_tai");
        s.en = true; shot(s, 360, 640, "2b_dang_tai_EN"); s.en = false;
        int before = s.percent();
        click(s, 0);                               // Huy
        waitFor(s, NekoDownloadScreen.ASK, 5000);
        check(s.state == NekoDownloadScreen.ASK, "huy -> quay lai bang hoi (o " + before + "%)");
        check(!new File(System.getProperty("shim.root"), "root1/NekoYuki/uidemo/" + "chuong1.part").exists()
            && !new File(System.getProperty("shim.root"), "root1/NekoYuki/uidemo/" + "chuong2.part").exists(), "file tai do da bi xoa");
        check(s.totalBytes() > 0 && s.totalBytes() <= total, "con phai tai " + NekoMeter.size(s.totalBytes()) + " (goi xong roi khong tai lai)");

        System.out.println("== tai lai den 100%");
        final int[] seen = new int[101];
        s.start();
        end = System.currentTimeMillis() + 30000;
        while (s.state == NekoDownloadScreen.RUN && System.currentTimeMillis() < end) { seen[s.percent()]++; Thread.sleep(5); }
        check(s.state == NekoDownloadScreen.DONE, "tai xong");
        check(s.percent() == 100, "dat 100%");
        int distinct = 0; for (int c : seen) if (c > 0) distinct++;
        check(distinct >= 20, "thanh tien trinh tang dan (" + distinct + " muc phan tram khac nhau)");
        for (String p : packs) check(as.isInstalled(p) && as.verify(p), "goi " + p + " da cai va dung ma SHA-256");
        byte[] want = Files.readAllBytes(new File(src, "chuong2/script.txt").toPath());
        check(java.util.Arrays.equals(as.read("chuong2", "script.txt"), want), "doc duoc noi dung tu goi da tai");
        check(!NekoDownloadScreen.needed(as, packs), "lan sau khong can tai nua");
        shotAll(s, "3_xong");

        System.out.println("== tai nguyen tai ve bi sua");
        new URL(server + "/_tamper/on").openStream().close();
        as.remove("nhac");
        NekoDownloadScreen st = new NekoDownloadScreen(as, packs, "Chương 1: Câu lạc bộ", false);
        st.start();
        waitFor(st, NekoDownloadScreen.ERROR, 20000);
        check(st.state == NekoDownloadScreen.ERROR && st.error == NekoDownloadScreen.ERR_TAMPER, "goi bi sua -> tu choi, bao loi");
        check(!as.isInstalled("nhac"), "goi bi sua khong duoc cai");
        shotAll(st, "4_loi_bi_sua");
        new URL(server + "/_tamper/off").openStream().close();
        click(st, 0);                              // Thu lai
        waitFor(st, NekoDownloadScreen.DONE, 20000);
        check(st.state == NekoDownloadScreen.DONE && as.isInstalled("nhac"), "thu lai -> tai dung ban goc");
        System.out.println("TAI NGUYEN UI: " + checks + " kiem tra deu dat");
    }
}
