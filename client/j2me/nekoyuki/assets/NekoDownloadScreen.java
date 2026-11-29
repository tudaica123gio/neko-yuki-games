package nekoyuki.assets;

import java.io.IOException;
import java.util.Vector;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;

/**
 * Màn tải tài nguyên chuẩn cho mọi game của Neko Yuki (J2ME và APK chạy lớp MIDP).
 *
 *  1. HỎI: thông báo phần chơi cần tải thêm tài nguyên (tên, dung lượng), yêu cầu Wi-Fi hoặc mạng di động,
 *     nút "Tải ngay" / "Để sau".
 *  2. ĐANG TẢI: thanh tiến trình 0% -> 100%, số MB đã tải / tổng, tốc độ tải, thời gian còn lại, nút "Huỷ".
 *  3. XONG: 100%, game vào phần chơi (state == DONE).
 *  4. LỖI: không có mạng / máy chủ lỗi, hoặc tài nguyên tải về sai mã (bị hỏng, bị sửa) -> "Thử lại" / "Để sau".
 *
 * Cách dùng trong game (vòng vẽ của Canvas):
 *   if (NekoDownloadScreen.needed(assets, packs)) scr = new NekoDownloadScreen(assets, packs, "Chương 1", en);
 *   paint:   scr.paint(g, getWidth(), getHeight(), null, null, System.currentTimeMillis());   // gọi repaint() đều đặn
 *   phím:    scr.key(getGameAction(keyCode));      chạm: scr.pointer(x, y);
 *   sau mỗi khung: scr.state == DONE -> vào chơi; scr.state == LATER -> quay lại menu.
 *
 * Bản APK có thể đặt System.setProperty("nekoyuki.network", "wifi" | "mobile" | "none") để màn biết loại mạng;
 * không đặt thì màn vẫn chạy (chỉ không cảnh báo riêng cho dữ liệu di động).
 * Không float, không generics: chạy được trên CLDC 1.0 / MIDP 2.0.
 */
public final class NekoDownloadScreen implements Runnable {

    public static final int ASK = 0, RUN = 1, DONE = 2, ERROR = 3, LATER = 4;
    public static final int ERR_NET = 1, ERR_TAMPER = 2, ERR_SPACE = 3;
    /** Trên mức này mà đang dùng dữ liệu di động thì nhắc nên dùng Wi-Fi. */
    public static long BIG = 20L * 1024 * 1024;

    /** Vẽ chữ bằng font của game (font bitmap đủ dấu tiếng Việt); null -> font hệ thống. */
    public interface Text {
        int height();

        int width(String s);

        void draw(Graphics g, String s, int x, int y, int rgb);
    }

    public volatile int state = ASK;
    public volatile int error;
    public final String label;
    public boolean en;

    private final NekoAssetsME assets;
    private final String[] packs;
    private volatile long total = -1;
    private volatile NekoMeter meter;
    private volatile String current = "";
    private volatile int curIndex, curCount;
    private int sel;                            // nút đang chọn
    private final int[] btn = new int[8];       // x, y, w, h của 2 nút
    private int btnCount;

    public NekoDownloadScreen(NekoAssetsME assets, String[] packs, String label, boolean en) {
        this.assets = assets;
        this.packs = packs;
        this.label = label;
        this.en = en;
        total = missingBytes();
    }

    /** Có gói nào trong danh sách chưa tải (hoặc đã có bản mới) không. */
    public static boolean needed(NekoAssetsME a, String[] packs) {
        for (int i = 0; i < packs.length; i++) if (!a.isInstalled(packs[i])) return true;
        return false;
    }

    private long missingBytes() {
        long t = 0;
        for (int i = 0; i < packs.length; i++) {
            if (assets.isInstalled(packs[i])) continue;
            int s = assets.sizeOf(packs[i]);
            if (s < 0) return -1;               // chưa có danh sách gói: chưa biết dung lượng
            t += s;
        }
        return t;
    }

    static String network() {
        try {
            String n = System.getProperty("nekoyuki.network");
            return n == null ? "" : n;
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ điều khiển
    /** Bấm "Tải ngay" / "Thử lại". */
    public synchronized void start() {
        if (state == RUN) return;
        error = 0;
        assets.cancel = false;
        long left = missingBytes();             // tính lại: sau khi huỷ, gói đã tải xong không phải tải lại
        if (left >= 0) total = left;
        meter = new NekoMeter(total < 0 ? 0 : total, System.currentTimeMillis());
        state = RUN;
        new Thread(this).start();
    }

    /** Bấm "Huỷ": dừng tải, gói đang tải dở bị xoá, quay về màn hỏi. */
    public void cancel() {
        assets.cancel = true;
    }

    public void run() {
        try {
            if (total < 0) {                    // chưa có danh sách gói: tải danh sách trước
                assets.refreshManifest();
                total = missingBytes();
                meter = new NekoMeter(total < 0 ? 0 : total, System.currentTimeMillis());
            }
            Vector todo = new Vector();
            for (int i = 0; i < packs.length; i++) if (!assets.isInstalled(packs[i])) todo.addElement(packs[i]);
            curCount = todo.size();
            long base = 0;
            for (int i = 0; i < todo.size(); i++) {
                final String p = (String) todo.elementAt(i);
                current = p;
                curIndex = i + 1;
                final long b = base;
                assets.ensurePack(p, new NekoAssetsME.Progress() {
                    public void onProgress(String pack, int done, int tot) {
                        meter.set(b + done, System.currentTimeMillis());
                    }
                });
                base += Math.max(0, assets.sizeOf(p));
                meter.set(base, System.currentTimeMillis());
            }
            state = DONE;
        } catch (NekoAssetsME.CancelledException e) {
            long left = missingBytes();
            if (left >= 0) total = left;
            sel = 0;
            state = ASK;
        } catch (NekoAssetsME.TamperedException e) {
            error = ERR_TAMPER;
            sel = 0;
            state = ERROR;
        } catch (IOException e) {
            String m = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            error = m.indexOf("space") >= 0 || m.indexOf("full") >= 0 || m.indexOf("dung lượng") >= 0 ? ERR_SPACE : ERR_NET;
            sel = 0;
            state = ERROR;
        } catch (Throwable t) {
            error = ERR_NET;
            sel = 0;
            state = ERROR;
        }
    }

    /** Phím: Canvas.LEFT / RIGHT đổi nút, FIRE bấm nút đang chọn. */
    public void key(int gameAction) {
        if (gameAction == Canvas.LEFT || gameAction == Canvas.UP) sel = 0;
        else if (gameAction == Canvas.RIGHT || gameAction == Canvas.DOWN) sel = btnCount > 1 ? 1 : 0;
        else if (gameAction == Canvas.FIRE) press(sel);
    }

    /** Vị trí nút thứ i sau lần vẽ gần nhất: {x, y, w, h}, hoặc null. */
    public int[] button(int i) {
        if (i < 0 || i >= btnCount) return null;
        return new int[]{btn[i * 4], btn[i * 4 + 1], btn[i * 4 + 2], btn[i * 4 + 3]};
    }

    /** Tổng dung lượng còn phải tải (byte), -1 nếu chưa biết. */
    public long totalBytes() {
        return total;
    }

    /** Phần trăm đang tải (0..100). */
    public int percent() {
        NekoMeter m = meter;
        return state == DONE ? 100 : (m == null ? 0 : m.percent());
    }

    /** Tốc độ tải hiện tại (byte / giây). */
    public long speed() {
        NekoMeter m = meter;
        return m == null ? 0 : m.speed(System.currentTimeMillis());
    }

    /** Chạm vào nút. */
    public void pointer(int x, int y) {
        for (int i = 0; i < btnCount; i++) {
            int bx = btn[i * 4], by = btn[i * 4 + 1], bw = btn[i * 4 + 2], bh = btn[i * 4 + 3];
            if (x >= bx && x < bx + bw && y >= by && y < by + bh) {
                sel = i;
                press(i);
                return;
            }
        }
    }

    private void press(int i) {
        if (state == ASK || state == ERROR) {
            if (i == 0) start();
            else state = LATER;
        } else if (state == RUN) {
            cancel();
        }
    }

    // ------------------------------------------------------------------ chữ
    private String t(String vi, String enText) {
        return en ? enText : vi;
    }

    // ------------------------------------------------------------------ vẽ
    public void paint(Graphics g, int w, int h, Text title, Text body, long now) {
        if (title == null) title = new SysText(true, Font.SIZE_LARGE);
        if (body == null) body = new SysText(false, Math.min(w, h) >= 360 ? Font.SIZE_MEDIUM : Font.SIZE_SMALL);
        g.setClip(0, 0, w, h);
        g.setColor(0x0E1018);
        g.fillRect(0, 0, w, h);
        int pad = Math.max(4, Math.min(w, h) / 28);
        int st = state;
        String head = st == RUN ? t("ĐANG TẢI TÀI NGUYÊN", "DOWNLOADING RESOURCES")
                : st == DONE ? t("TẢI XONG", "DOWNLOAD COMPLETE")
                : st == ERROR ? t("KHÔNG TẢI ĐƯỢC", "DOWNLOAD FAILED")
                : t("TẢI TÀI NGUYÊN", "DOWNLOAD RESOURCES");
        int headColor = st == DONE ? 0x7CE38B : st == ERROR ? 0xFF5A6E : 0x7FD4FF;
        int pw = w <= 240 ? w - pad * 2 : Math.min(w - pad * 2, Math.max(200, w * 70 / 100));
        pw = Math.min(w - pad * 2, Math.max(pw, title.width(head) + pad * 2));   // tiêu đề luôn vừa khung
        if (title.width(head) > pw - pad) title = body;                            // màn quá hẹp: dùng chữ nhỏ
        int px = (w - pw) / 2;
        int inner = pw - pad * 2;
        Vector lines = new Vector();            // Object[]{Text, String, Integer màu}
        String net = network();
        long tot = total;
        NekoMeter m = meter;
        if (st == ASK || st == LATER) {
            add(lines, body, t("Phần chơi này cần tải thêm tài nguyên:", "This part of the game needs extra resources:"), inner, 0xE6E8F0);
            add(lines, body, label + (tot > 0 ? " (" + NekoMeter.size(tot) + ")" : ""), inner, 0xFFD27A);
            if ("none".equals(net)) {
                add(lines, body, t("Máy đang không có mạng. Hãy bật Wi-Fi hoặc dữ liệu di động (3G/4G/5G).",
                        "No connection. Turn on Wi-Fi or mobile data (3G/4G/5G)."), inner, 0xFF7A8A);
            } else {
                add(lines, body, t("Cần kết nối Wi-Fi hoặc mạng di động (3G/4G/5G) để tải.",
                        "A Wi-Fi or mobile data (3G/4G/5G) connection is required."), inner, 0xE6E8F0);
            }
            if (tot > BIG) add(lines, body, "mobile".equals(net)
                    ? t("Bạn đang dùng dữ liệu di động, dung lượng lớn: nên chuyển sang Wi-Fi.", "You are on mobile data and this is large: Wi-Fi is recommended.")
                    : t("Dung lượng lớn: nên dùng Wi-Fi.", "Large download: Wi-Fi is recommended."), inner, 0xFFB86B);
            add(lines, body, t("Chỉ tải một lần, lần sau chơi không cần mạng.", "Downloaded once; no connection needed afterwards."), inner, 0x9AA0B4);
        } else if (st == RUN || st == DONE) {
            String part = curCount > 1 ? " (" + curIndex + "/" + curCount + ")" : "";
            add(lines, body, label + part, inner, 0xFFD27A);
        } else {
            String msg = error == ERR_TAMPER
                    ? t("Tài nguyên tải về bị lỗi hoặc đã bị sửa nên đã bị huỷ. Hãy thử lại.",
                        "The downloaded resources were damaged or modified and were discarded. Please try again.")
                    : error == ERR_SPACE
                    ? t("Máy không đủ bộ nhớ trống. Hãy xoá bớt file rồi thử lại.", "Not enough free storage. Free some space and try again.")
                    : t("Không kết nối được máy chủ. Hãy bật Wi-Fi hoặc mạng di động rồi thử lại.",
                        "Could not reach the server. Turn on Wi-Fi or mobile data and try again.");
            add(lines, body, msg, inner, 0xE6E8F0);
        }
        // thanh tiến trình + số liệu (khi đang tải / xong)
        boolean bar = (st == RUN || st == DONE) && m != null;
        int barH = Math.max(body.height() + 4, Math.min(28, h / 22));   // đủ cao cho chữ phần trăm
        Vector stats = new Vector();            // dòng dưới thanh tiến trình
        String etaRight = null;                 // thời gian còn lại, căn phải cùng dòng tốc độ nếu vừa
        if (bar) {
            long d = st == DONE ? m.total : m.done();
            add(stats, body, NekoMeter.size(d) + " / " + NekoMeter.size(m.total), inner, 0xE6E8F0);
            if (st == RUN) {
                long sp = m.speed(now);
                String spd = t("Tốc độ: ", "Speed: ") + (sp > 0 ? NekoMeter.speedText(sp) : "...");
                String eta = NekoMeter.eta(m.etaSeconds(now), en);
                add(stats, body, spd, inner, 0x7FD4FF);
                if (body.width(spd + "   " + eta) <= inner) etaRight = eta;
                else add(stats, body, eta, inner, 0x9AA0B4);
                add(stats, body, t("Giữ Wi-Fi / mạng bật, đừng tắt game.", "Keep Wi-Fi / data on and the game open."), inner, 0x6E7590);
            } else {
                add(stats, body, t("Đã tải đủ tài nguyên.", "All resources downloaded."), inner, 0x7CE38B);
            }
        }
        int statH = bar ? barH + pad / 2 + stats.size() * body.height() : 0;
        // nút
        String[] bl = st == RUN ? new String[]{t("Huỷ", "Cancel")}
                : st == DONE ? new String[0]
                : st == ERROR ? new String[]{t("Thử lại", "Retry"), t("Để sau", "Later")}
                : new String[]{t("Tải ngay", "Download"), t("Để sau", "Later")};
        int bh = body.height() + pad;
        int linesH = lines.size() * body.height();
        int ph = pad + title.height() + pad / 2 + linesH + (bar ? pad + statH : 0) + (bl.length > 0 ? pad + bh : 0) + pad;
        int py = Math.max(0, (h - ph) / 2);
        g.setColor(0x171B28);
        g.fillRoundRect(px, py, pw, ph, pad * 2, pad * 2);
        g.setColor(0x2E3650);
        g.drawRoundRect(px, py, pw - 1, ph - 1, pad * 2, pad * 2);
        int y = py + pad;
        title.draw(g, head, px + (pw - title.width(head)) / 2, y, headColor);
        y += title.height() + pad / 2;
        y = drawLines(g, lines, px + pad, y);
        if (bar) {
            y += pad;
            int pct = st == DONE ? 100 : m.percent();
            g.setColor(0x0B0D14);
            g.fillRoundRect(px + pad, y, inner, barH, barH, barH);
            int fw = inner * pct / 100;
            if (fw > 0) {
                g.setColor(st == DONE ? 0x3FBF6B : 0x3FA9F5);
                g.fillRoundRect(px + pad, y, Math.max(barH, fw), barH, barH, barH);
                g.setColor(st == DONE ? 0x7CE38B : 0x8FD3FF);
                g.fillRect(px + pad + barH / 2, y + 2, Math.max(0, Math.max(barH, fw) - barH), Math.max(1, barH / 5));
            }
            g.setColor(0x2E3650);
            g.drawRoundRect(px + pad, y, inner - 1, barH - 1, barH, barH);
            String ps = pct + "%";
            body.draw(g, ps, px + pad + (inner - body.width(ps)) / 2, y + (barH - body.height()) / 2 + 1, 0xFFFFFF);
            y += barH + pad / 2;
            if (etaRight != null) body.draw(g, etaRight, px + pad + inner - body.width(etaRight), y + body.height(), 0x9AA0B4);
            y = drawLines(g, stats, px + pad, y);
        }
        // nút
        btnCount = bl.length;
        if (bl.length > 0) {
            y = py + ph - pad - bh;
            int gap = pad, bw = (inner - gap * (bl.length - 1)) / bl.length;
            if (bl.length == 1) bw = Math.min(inner, Math.max(body.width(bl[0]) + pad * 4, inner / 2));
            int bx = bl.length == 1 ? px + (pw - bw) / 2 : px + pad;
            for (int i = 0; i < bl.length; i++) {
                boolean on = i == sel;
                g.setColor(on ? (i == 0 && st != RUN ? 0x3FA9F5 : 0x4A5372) : 0x232A3E);
                g.fillRoundRect(bx, y, bw, bh, pad, pad);
                g.setColor(on ? 0xFFFFFF : 0x3A4360);
                g.drawRoundRect(bx, y, bw - 1, bh - 1, pad, pad);
                body.draw(g, bl[i], bx + (bw - body.width(bl[i])) / 2, y + (bh - body.height()) / 2, 0xFFFFFF);
                btn[i * 4] = bx;
                btn[i * 4 + 1] = y;
                btn[i * 4 + 2] = bw;
                btn[i * 4 + 3] = bh;
                bx += bw + gap;
            }
        }
    }

    private static int drawLines(Graphics g, Vector lines, int x, int y) {
        for (int i = 0; i < lines.size(); i++) {
            Object[] o = (Object[]) lines.elementAt(i);
            Text tt = (Text) o[0];
            tt.draw(g, (String) o[1], x, y, ((Integer) o[2]).intValue());
            y += tt.height();
        }
        return y;
    }

    private static void add(Vector v, Text t, String s, int maxW, int rgb) {
        Vector words = new Vector();
        int st = 0;
        while (true) {
            int i = s.indexOf(' ', st);
            if (i < 0) {
                words.addElement(s.substring(st));
                break;
            }
            words.addElement(s.substring(st, i));
            st = i + 1;
        }
        String cur = "";
        for (int i = 0; i < words.size(); i++) {
            String wd = (String) words.elementAt(i);
            String nx = cur.length() == 0 ? wd : cur + " " + wd;
            if (cur.length() > 0 && t.width(nx) > maxW) {
                v.addElement(new Object[]{t, cur, new Integer(rgb)});
                cur = wd;
            } else {
                cur = nx;
            }
        }
        if (cur.length() > 0) v.addElement(new Object[]{t, cur, new Integer(rgb)});
    }

    /** Font hệ thống của máy. */
    public static final class SysText implements Text {
        private final Font f;

        public SysText(boolean bold, int size) {
            f = Font.getFont(Font.FACE_SYSTEM, bold ? Font.STYLE_BOLD : Font.STYLE_PLAIN, size);
        }

        public int height() {
            return f.getHeight();
        }

        public int width(String s) {
            return f.stringWidth(s);
        }

        public void draw(Graphics g, String s, int x, int y, int rgb) {
            g.setFont(f);
            g.setColor(rgb);
            g.drawString(s, x, y, Graphics.TOP | Graphics.LEFT);
        }
    }
}
