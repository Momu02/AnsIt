package ltd.tgwgroup.ansit;

import android.graphics.Bitmap;

/** Local text recognition. A failure or empty result must make the caller send the screenshot instead. */
interface OcrEngine {
    String recognize(Bitmap bitmap) throws Exception;
}
