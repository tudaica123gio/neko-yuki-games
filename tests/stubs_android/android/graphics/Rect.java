package android.graphics;
/** Ban gia lap toi thieu tren may tinh (Java2D), chi du cho NekoSafeArea.drawFrame. */
public final class Rect {
    public int left, top, right, bottom;
    public Rect() { }
    public Rect(int l, int t, int r, int b) { left = l; top = t; right = r; bottom = b; }
    public void set(int l, int t, int r, int b) { left = l; top = t; right = r; bottom = b; }
    public void set(Rect o) { set(o.left, o.top, o.right, o.bottom); }
    public boolean equals(Object o) { return o instanceof Rect && ((Rect) o).left == left && ((Rect) o).top == top && ((Rect) o).right == right && ((Rect) o).bottom == bottom; }
    public int hashCode() { return left * 31 + top; }
}
