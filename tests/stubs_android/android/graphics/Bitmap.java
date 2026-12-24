package android.graphics;
public final class Bitmap {
    public final java.awt.image.BufferedImage im;
    public Bitmap(java.awt.image.BufferedImage b) { im = b; }
    public int getWidth() { return im.getWidth(); }
    public int getHeight() { return im.getHeight(); }
}
