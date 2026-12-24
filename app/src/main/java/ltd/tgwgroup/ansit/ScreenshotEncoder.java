package ltd.tgwgroup.ansit;

import android.graphics.Bitmap;
import android.util.Base64;
import java.io.ByteArrayOutputStream;

/** Scales a captured screen down and encodes it for the vision request. */
final class ScreenshotEncoder {
    static final String PNG = "image/png", JPEG = "image/jpeg";
    record Encoded(String mimeType, String base64, int width, int height) { }

    static Encoded encode(Bitmap source, ImageConfig config) throws LlmCall.Failure {
        if (!config.enabled)
            return new Encoded(PNG, LlmCall.encodePng(source), source.getWidth(), source.getHeight());
        int longest = Math.max(source.getWidth(), source.getHeight());
        int width = source.getWidth(), height = source.getHeight();
        if (longest > config.maxEdge) {
            float scale = (float)config.maxEdge / longest;
            width = Math.max(1, Math.round(source.getWidth() * scale));
            height = Math.max(1, Math.round(source.getHeight() * scale));
        }
        Bitmap scaled = width == source.getWidth() && height == source.getHeight()
            ? source : Bitmap.createScaledBitmap(source, width, height, true);
        try {
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, config.quality, jpeg))
                throw new LlmCall.Failure("图像压缩失败");
            return new Encoded(JPEG, Base64.encodeToString(jpeg.toByteArray(), Base64.NO_WRAP), width, height);
        } finally {
            if (scaled != source) scaled.recycle();
        }
    }

    private ScreenshotEncoder() { }
}
