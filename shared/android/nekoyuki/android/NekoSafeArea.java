package nekoyuki.android;

import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;

/**
 * Vùng an toàn trên màn Android: chừa lề để lỗ camera (Galaxy A54, Redmi 12...), tai thỏ hoặc mép cong
 * không che hình game và nút bấm.
 *
 * Vì sao cần: game bật toàn màn hình và vẽ cả vào vùng tai thỏ (LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES).
 * Từ Android 15, app đặt targetSdk 35 trở lên luôn bị vẽ tràn viền như vậy. Khi xoay ngang, lỗ camera nằm ở mép trái
 * hoặc phải, giữa chiều cao màn: đúng chỗ các nút menu, nút cửa, nút đèn hay nằm.
 *
 * Cách dùng trong View vẽ game:
 *   Rect s = NekoSafeArea.forGame(this);          // lề trái/trên/phải/dưới (px), đã cân hai bên
 *   vùng vẽ = (s.left, s.top) .. (getWidth() - s.right, getHeight() - s.bottom); phần lề tô đen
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
