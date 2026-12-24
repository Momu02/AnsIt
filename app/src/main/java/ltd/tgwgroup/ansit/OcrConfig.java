package ltd.tgwgroup.ansit;

import java.io.File;
import org.json.JSONObject;

/** Experimental on-device OCR: send recognized text instead of the screenshot when it succeeds. */
final class OcrConfig {
    static final String FILE_NAME = "ocr-config.json";
    final boolean enabled;
    static final class Invalid extends Exception { Invalid() { super("本地 OCR 开关无效"); } }
    OcrConfig(boolean enabled) { this.enabled = enabled; }
    static OcrConfig disabled() { return new OcrConfig(false); }
    static OcrConfig read(File file) throws Exception {
        if (!file.isFile()) return disabled();
        Object value = PrivateSettings.read(file, 1024).get("enabled");
        if (!(value instanceof Boolean enabled)) throw new Invalid();
        return new OcrConfig(enabled);
    }
    JSONObject json() throws Exception { return new JSONObject().put("enabled", enabled); }
}
