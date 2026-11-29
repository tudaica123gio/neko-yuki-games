package nekoyuki.assets;

/**
 * Đo tiến độ tải: phần trăm, tốc độ (trung bình vài giây gần nhất), thời gian còn lại, và chữ hiển thị
 * ("12,3 MB / 45,0 MB", "1,2 MB/s", "còn khoảng 25 giây"). Không float: chạy được trên CLDC 1.0.
 * Dùng chung cho bản J2ME và bản Android / PC (file giống hệt nhau).
 */
public final class NekoMeter {
    private static final int N = 24;            // số mẫu giữ lại
    private static final long WINDOW = 4000;    // đo tốc độ trên 4 giây gần nhất
    private final long[] st = new long[N], sb = new long[N];
    private int count, head;
    private long done;
    public final long total;

    public NekoMeter(long total, long nowMs) {
        this.total = Math.max(0, total);
        add(0, nowMs);
    }

    /** Cập nhật số byte đã tải (cộng dồn cho mọi gói). */
    public synchronized void set(long bytes, long nowMs) {
        done = bytes;
        long last = st[(head + N - 1) % N];
        if (count == 0 || nowMs - last >= 200) add(bytes, nowMs);
        else sb[(head + N - 1) % N] = bytes;
    }

    private void add(long bytes, long nowMs) {
        st[head] = nowMs;
        sb[head] = bytes;
        head = (head + 1) % N;
        if (count < N) count++;
    }

    public synchronized long done() {
        return done;
    }

    /** 0..100. */
    public synchronized int percent() {
        if (total <= 0) return done > 0 ? 100 : 0;
        long p = done * 100 / total;
        return (int) (p < 0 ? 0 : (p > 100 ? 100 : p));
    }

    /** Byte / giây trên khoảng gần nhất; 0 khi chưa đủ dữ liệu. */
    public synchronized long speed(long nowMs) {
        if (count < 2) return 0;
        int newest = (head + N - 1) % N;
        int oldest = newest;
        for (int i = 1; i < count; i++) {
            int k = (newest - i + N) % N;
            if (nowMs - st[k] > WINDOW) break;
            oldest = k;
        }
        if (oldest == newest) oldest = (newest + N - 1) % N;
        long dt = Math.max(1, Math.max(nowMs, st[newest]) - st[oldest]);
        long db = sb[newest] - sb[oldest];
        return db <= 0 ? 0 : db * 1000 / dt;
    }

    /** Số giây còn lại, -1 nếu chưa đoán được. */
    public synchronized long etaSeconds(long nowMs) {
        long sp = speed(nowMs);
        if (sp <= 0 || total <= 0) return -1;
        return Math.max(0, (total - done + sp - 1) / sp);
    }

    // ------------------------------------------------------------------ chữ
    /** "512 KB", "12,3 MB", "1,05 GB". */
    public static String size(long bytes) {
        if (bytes < 1024 * 1024) return Math.max(0, (bytes + 1023) / 1024) + " KB";
        if (bytes < 1024L * 1024 * 1024) {
            long t = bytes * 10 / (1024 * 1024);
            return (t / 10) + "," + (t % 10) + " MB";
        }
        long h = bytes * 100 / (1024L * 1024 * 1024);
        return (h / 100) + "," + pad2(h % 100) + " GB";
    }

    /** "350 KB/s", "1,2 MB/s". */
    public static String speedText(long bytesPerSecond) {
        if (bytesPerSecond < 1024 * 1024) return (bytesPerSecond / 1024) + " KB/s";
        long t = bytesPerSecond * 10 / (1024 * 1024);
        return (t / 10) + "," + (t % 10) + " MB/s";
    }

    /** "còn khoảng 25 giây", "còn khoảng 3 phút 10 giây"; chuỗi rỗng nếu chưa biết. */
    public static String eta(long sec, boolean en) {
        if (sec < 0) return en ? "estimating time left..." : "đang ước tính thời gian...";
        if (sec < 60) return en ? "about " + sec + " s left" : "còn khoảng " + sec + " giây";
        long m = sec / 60, s = sec % 60;
        if (m < 60) return en ? "about " + m + " min " + s + " s left" : "còn khoảng " + m + " phút " + s + " giây";
        return en ? "about " + (m / 60) + " h " + (m % 60) + " min left" : "còn khoảng " + (m / 60) + " giờ " + (m % 60) + " phút";
    }

    private static String pad2(long v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }
}
