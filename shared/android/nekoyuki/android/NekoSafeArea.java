package nekoyuki.android;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Picture;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;

/**
 * Vùng an toàn trên màn Android: lỗ camera (Galaxy A54, Redmi 12...), tai thỏ hoặc mép cong không được che nút bấm và chữ.
 *
 * QUY TẮC: NỀN PHỦ KÍN MÀN, CHỈ NÚT VÀ CHỮ LÙI VÀO VÙNG AN TOÀN. Không để viền đen quanh game.
 *
 * Vì sao cần: game bật toàn màn hình và vẽ cả vào vùng tai thỏ (LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES).
 * Từ Android 15, app đặt targetSdk 35 trở lên luôn bị vẽ tràn viền như vậy. Khi xoay ngang, lỗ camera nằm ở mép trái
 * hoặc phải, giữa chiều cao màn: đúng chỗ các nút menu, nút cửa, nút đèn hay nằm.
 *
 * Cách dùng trong View vẽ game:
 *   Rect s = NekoSafeArea.forGame(this);          // lề trái/trên/phải/dưới (px), đã cân hai bên
 *   1. Game vẽ riêng được nền: vẽ nền ra cả getWidth() x getHeight(), chỉ dời nút và chữ vào trong lề. Đẹp nhất.
 *   2. Nền và nút nằm chung một khung hình: dst = (s.left, s.top) .. (getWidth() - s.right, getHeight() - s.bottom),
 *      rồi NekoSafeArea.drawFrame(canvas, khungHinh, dst, getWidth(), getHeight(), paint): phần lề được lấp bằng mép hình.
 *   chạm:    x_game = (x - s.left) / scale,  y_game = (y - s.top) / scale
 *   NekoSafeArea.watch(this, chayLaiBoCuc);       // lề đổi khi xoay máy / bật tắt thanh hệ thống
 *
 * Chạy được từ Android 5 (minSdk 21): máy dưới Android 9 không có API tai thỏ, lề = 0.
 */
public final class NekoSafeArea {

    private NekoSafeArea() {
    }

    /** Lề thật của tai thỏ / lỗ camera / mép cong (px). Chưa gắn vào cửa sổ thì trả về 0. */
    public static Rect raw(View v) {
        Rect r = new Rect();
        if (v == null || Build.VERSION.SDK_INT < 28) return r;
        WindowInsets wi = v.getRootWindowInsets();
        if (wi == null) return r;
        DisplayCutout c = wi.getDisplayCutout();
        if (c == null) return r;
        r.set(c.getSafeInsetLeft(), c.getSafeInsetTop(), c.getSafeInsetRight(), c.getSafeInsetBottom());
        if (Build.VERSION.SDK_INT >= 30) {                 // màn cong tràn cạnh (waterfall)
            android.graphics.Insets w = c.getWaterfallInsets();
            r.left = Math.max(r.left, w.left);
            r.top = Math.max(r.top, w.top);
            r.right = Math.max(r.right, w.right);
            r.bottom = Math.max(r.bottom, w.bottom);
        }
        return r;
    }

    /**
     * Lề cho game: lấy lề thật rồi cân hai bên (trái = phải, trên = dưới) để hình game vẫn nằm giữa màn
     * và không nhảy sang một bên khi xoay máy 180 độ.
     */
    public static Rect forGame(View v) {
        Rect r = raw(v);
        int h = Math.max(r.left, r.right), t = Math.max(r.top, r.bottom);
        return new Rect(h, t, h, t);
    }

    /** Bề rộng dải mép khung hình (điểm ảnh) kéo ra lấp lề; độ tối ở mép ngoài cùng. */
    private static final int MEP = 2, TOI = 0x70000000;
    private static final Paint BONG = new Paint();
    private static final Rect bongD = new Rect();
    private static final LinearGradient[] bong = new LinearGradient[4];
    private static int bongW, bongH;

    /**
     * Vẽ khung hình game vào vùng an toàn dst, rồi lấp phần lề của màn w x h bằng mép hình kéo giãn, tối dần ra ngoài.
     * Không lật gương mép hình: chữ sát mép sẽ hiện ngược trong lề.
     */
    public static void drawFrame(Canvas c, Bitmap f, Rect dst, int w, int h, Paint p) {
        cells(c, f, null, f.getWidth(), f.getHeight(), dst, w, h, p);
    }

    /** Như trên, cho game vẽ thẳng lên Canvas: ghi khung hình fw x fh vào một Picture trước (GPU phát lại được từ Android 6). */
    public static void drawFrame(Canvas c, Picture f, int fw, int fh, Rect dst, int w, int h) {
        cells(c, null, f, fw, fh, dst, w, h, null);
    }

    private static void cells(Canvas c, Bitmap b, Picture k, int fw, int fh, Rect d, int w, int h, Paint p) {
        int mx = Math.min(MEP, fw), my = Math.min(MEP, fh);
        int[] dx = {0, d.left, d.right, w}, dy = {0, d.top, d.bottom, h};
        int[] sx = {0, 0, fw - mx}, sw = {mx, fw, mx}, sy = {0, 0, fh - my}, sh = {my, fh, my};
        for (int j = 0; j < 3; j++) {
            for (int i = 0; i < 3; i++) {                       // 3 x 3 ô: giữa là cả khung hình, quanh là mép kéo giãn
                if (dx[i + 1] <= dx[i] || dy[j + 1] <= dy[j]) continue;
                int n = c.save();
                c.clipRect(dx[i], dy[j], dx[i + 1], dy[j + 1]);
                c.translate(dx[i], dy[j]);
                c.scale((dx[i + 1] - dx[i]) / (float) sw[i], (dy[j + 1] - dy[j]) / (float) sh[j]);
                c.translate(-sx[i], -sy[j]);
                if (b != null) c.drawBitmap(b, 0f, 0f, p);
                else c.drawPicture(k);
                c.restoreToCount(n);
            }
        }
        if (w != bongW || h != bongH || !d.equals(bongD)) {      // đổi lề mới tạo lại dải bóng
            Shader.TileMode m = Shader.TileMode.CLAMP;
            bong[0] = d.left > 0 ? new LinearGradient(0, 0, d.left, 0, TOI, 0, m) : null;
            bong[1] = d.right < w ? new LinearGradient(d.right, 0, w, 0, 0, TOI, m) : null;
            bong[2] = d.top > 0 ? new LinearGradient(0, 0, 0, d.top, TOI, 0, m) : null;
            bong[3] = d.bottom < h ? new LinearGradient(0, d.bottom, 0, h, 0, TOI, m) : null;
            bongW = w;
            bongH = h;
            bongD.set(d);
        }
        for (int i = 0; i < 4; i++) {
            if (bong[i] == null) continue;
            BONG.setShader(bong[i]);
            c.drawRect(i == 1 ? d.right : 0, i == 3 ? d.bottom : 0, i == 0 ? d.left : w, i == 2 ? d.top : h, BONG);
        }
    }

    /** Gọi lại onChange mỗi khi lề màn thay đổi (xoay máy, đổi chế độ toàn màn, gập / mở máy gập). */
    public static void watch(final View v, final Runnable onChange) {
        if (v == null || Build.VERSION.SDK_INT < 20) return;
        v.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                try {
                    onChange.run();
                } catch (Throwable t) {
                }
                return view.onApplyWindowInsets(insets);
            }
        });
        v.requestApplyInsets();
    }
}
