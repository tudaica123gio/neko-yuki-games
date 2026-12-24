package android.graphics;
public class Canvas {
    java.awt.Graphics2D g; final java.util.ArrayDeque<java.awt.Graphics2D> st = new java.util.ArrayDeque<java.awt.Graphics2D>();
    public Canvas(Bitmap b) { g = b.im.createGraphics(); }
    public int save() { st.push(g); g = (java.awt.Graphics2D) g.create(); return st.size(); }
    public void restoreToCount(int n) { while (st.size() >= n) g = st.pop(); }
    public boolean clipRect(int l, int t, int r, int b) { g.clipRect(l, t, r - l, b - t); return true; }
    public void translate(float x, float y) { g.translate(x, y); }
    public void scale(float x, float y) { g.scale(x, y); }
    public void drawBitmap(Bitmap b, float x, float y, Paint p) { g.drawImage(b.im, (int) x, (int) y, null); }
    public void drawPicture(Picture p) { g.drawImage(p.im, 0, 0, null); }
    public void drawRect(float l, float t, float r, float b, Paint p) { g.setPaint(p.sh.p); g.fill(new java.awt.geom.Rectangle2D.Float(l, t, r - l, b - t)); }
}
