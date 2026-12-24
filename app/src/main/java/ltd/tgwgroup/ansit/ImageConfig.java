package ltd.tgwgroup.ansit;

import java.io.File;
import org.json.JSONObject;

/** Screenshot compression used before a vision request. Only readable text matters, so lossy JPEG is enough. */
final class ImageConfig {
    static final String FILE_NAME = "image-config.json";
    static final boolean DEFAULT_ENABLED = true;
    static final int DEFAULT_MAX_EDGE = 1280, MIN_MAX_EDGE = 320, MAX_MAX_EDGE = 4096;
    static final int DEFAULT_QUALITY = 60, MIN_QUALITY = 20, MAX_QUALITY = 95;
    final boolean enabled;
    final int maxEdge;
    final int quality;
    static final class Invalid extends Exception {
        Invalid() { super("截图压缩参数无效：最长边须为 " + MIN_MAX_EDGE + "–" + MAX_MAX_EDGE
            + " 的整数，质量须为 " + MIN_QUALITY + "–" + MAX_QUALITY + " 的整数"); }
    }
    ImageConfig(boolean enabled, int maxEdge, int quality) throws Invalid {
        if (maxEdge < MIN_MAX_EDGE || maxEdge > MAX_MAX_EDGE || quality < MIN_QUALITY || quality > MAX_QUALITY)
            throw new Invalid();
        this.enabled = enabled;
        this.maxEdge = maxEdge;
        this.quality = quality;
    }
    static ImageConfig defaults() {
        try { return new ImageConfig(DEFAULT_ENABLED, DEFAULT_MAX_EDGE, DEFAULT_QUALITY); }
        catch (Invalid impossible) { throw new AssertionError(impossible); }
    }
    static ImageConfig read(File file) throws Exception {
        if (!file.isFile()) return defaults();
        JSONObject json = PrivateSettings.read(file, 1024);
        Object enabled = json.get("enabled");
        if (!(enabled instanceof Boolean flag)) throw new Invalid();
        return new ImageConfig(flag, integer(json.get("maxEdge")), integer(json.get("quality")));
    }
    private static int integer(Object value) throws Invalid {
        if (!(value instanceof Number number) || number.doubleValue() != number.intValue()) throw new Invalid();
        return number.intValue();
    }
    JSONObject json() throws Exception {
        return new JSONObject().put("enabled", enabled).put("maxEdge", maxEdge).put("quality", quality);
    }
}
