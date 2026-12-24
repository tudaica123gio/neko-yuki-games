package android.graphics;
/** Ghi lai bang mot anh: du de thu phep dat vi tri. */
public class Picture {
    java.awt.image.BufferedImage im;
    public Canvas beginRecording(int w, int h) { im = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB); return new Canvas(new Bitmap(im)); }
    public void endRecording() { }
}
