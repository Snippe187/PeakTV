// Reads the QR code from a screenshot: java -cp zxing-core.jar QrRead.java shot.png
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

public class QrRead {
    public static void main(String[] args) throws Exception {
        BufferedImage img = ImageIO.read(new java.io.File(args[0]));
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        System.out.println(new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, px)))).getText());
    }
}
