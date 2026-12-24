import android.graphics.*;
import java.awt.Color;
import java.awt.image.BufferedImage;
import nekoyuki.android.NekoSafeArea;

/** Thu NekoSafeArea.drawFrame tren may tinh: le duoc lap kin, khong co diem den, khung hinh dung cho. Android gia lap bang Java2D. */
public class TestSafeArea {
    static int bad;
    static void ok(String n, boolean c) { System.out.println((c ? "  ok  " : "  SAI ") + n); if (!c) bad++; }
    public static void main(String[] a) {
        int[][] t = {{2340, 1080, 91, 0}, {2460, 1080, 80, 0}, {1080, 2340, 0, 96}, {1600, 1200, 40, 30}, {1280, 720, 0, 0}};     // man w h, le ngang, le doc
        for (int k = 0; k < t.length; k++) for (int pic = 0; pic < 2; pic++) {
            int w = t[k][0], h = t[k][1], lx = t[k][2], ly = t[k][3], fw = (w - 2 * lx) / 2, fh = (h - 2 * ly) / 2;
            BufferedImage f = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = f.createGraphics(); g.setColor(new Color(200, 120, 60)); g.fillRect(0, 0, fw, fh);
            g.setColor(Color.GREEN); g.fillRect(6, 6, 20, 20); g.fillRect(fw - 26, fh - 26, 20, 20);                              // "chu" cach mep 6 diem: khong duoc lap lai trong le
            BufferedImage s = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); Canvas c = new Canvas(new Bitmap(s)); Rect d = new Rect(lx, ly, w - lx, h - ly);
            if (pic == 0) NekoSafeArea.drawFrame(c, new Bitmap(f), d, w, h, new Paint());
            else { Picture p = new Picture(); p.beginRecording(fw, fh).drawBitmap(new Bitmap(f), 0, 0, null); p.endRecording(); NekoSafeArea.drawFrame(c, p, fw, fh, d, w, h); }
            int black = 0, hole = 0, green = 0, inside = 0;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int v = s.getRGB(x, y), r = v >> 16 & 255, gr = v >> 8 & 255, b = v & 255; boolean le = x < lx || y < ly || x >= w - lx || y >= h - ly;
                if (v >>> 24 != 255) hole++; if (r + gr + b < 90) black++; if (le && gr > r) green++; if (!le && (r != 200 || gr != 120 || b != 60) && !(gr == 255 && r == 0)) inside++;
            }
            ok(w + "x" + h + " le " + lx + "/" + ly + (pic == 0 ? " Bitmap" : " Picture") + ": kin man, khong den, khong lap chu, khung hinh nguyen mau", hole == 0 && black == 0 && green == 0 && inside == 0);
            if (hole + black + green + inside > 0) System.out.println("      ho " + hole + " den " + black + " lap chu " + green + " lech mau trong khung " + inside);
        }
        if (bad > 0) System.exit(1);
    }
}
