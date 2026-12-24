package ltd.tgwgroup.ansit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class OcrConfigTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    @Test public void absentSettingsKeepOcrOff() throws Exception {
        assertFalse(OcrConfig.read(temporary.getRoot().toPath().resolve("missing").toFile()).enabled);
    }
    @Test public void savedSwitchRoundTrips() throws Exception {
        var file = temporary.newFile();
        Files.write(file.toPath(), new OcrConfig(true).json().toString().getBytes(StandardCharsets.UTF_8));
        assertTrue(OcrConfig.read(file).enabled);
    }
    @Test public void malformedSwitchCannotEnableOcr() throws Exception {
        for (String value : new String[]{"{}", "{\"enabled\":\"true\"}", "{\"enabled\":1}", "{\"enabled\":null}"}) {
            var file = temporary.newFile();
            Files.write(file.toPath(), value.getBytes(StandardCharsets.UTF_8));
            assertThrows(Exception.class, () -> OcrConfig.read(file));
        }
    }
}
