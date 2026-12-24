package ltd.tgwgroup.ansit;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenshotEncoderTest {
    @Test public void scalesLongestEdgeAndUsesJpeg() throws Exception {
        Bitmap source = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888);
        try {
            ScreenshotEncoder.Encoded encoded = ScreenshotEncoder.encode(source, new ImageConfig(true, 800, 45));
            assertEquals("image/jpeg", encoded.mimeType());
            assertEquals(800, encoded.width());
            assertEquals(400, encoded.height());
            byte[] bytes = Base64.decode(encoded.base64(), Base64.NO_WRAP);
            Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            assertNotNull(decoded);
            try {
                assertEquals(800, decoded.getWidth());
                assertEquals(400, decoded.getHeight());
            } finally { decoded.recycle(); }
        } finally { source.recycle(); }
    }
    @Test public void disabledCompressionKeepsTheOriginalPng() throws Exception {
        Bitmap source = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888);
        try {
            ScreenshotEncoder.Encoded encoded = ScreenshotEncoder.encode(source, new ImageConfig(false, 800, 45));
            assertEquals("image/png", encoded.mimeType());
            assertEquals(100, encoded.width());
            assertEquals(50, encoded.height());
            assertEquals(LlmCall.encodePng(source), encoded.base64());
        } finally { source.recycle(); }
    }
    @Test public void smallerScreenshotsAreNotUpscaled() throws Exception {
        Bitmap source = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888);
        try {
            ScreenshotEncoder.Encoded encoded = ScreenshotEncoder.encode(source, new ImageConfig(true, 800, 60));
            assertEquals("image/jpeg", encoded.mimeType());
            assertEquals(400, encoded.width());
            assertEquals(200, encoded.height());
        } finally { source.recycle(); }
    }
}
