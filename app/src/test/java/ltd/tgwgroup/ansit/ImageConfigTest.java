package ltd.tgwgroup.ansit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ImageConfigTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    @Test public void absentSettingsUseCompressingDefaults() throws Exception {
        ImageConfig missing = ImageConfig.read(temporary.getRoot().toPath().resolve("missing").toFile());
        assertTrue(missing.enabled);
        assertEquals(1280, missing.maxEdge);
        assertEquals(60, missing.quality);
    }
    @Test public void supportedRangesAreAcceptedAtTheirBounds() throws Exception {
        assertEquals(320, new ImageConfig(true, 320, 20).maxEdge);
        assertEquals(4096, new ImageConfig(false, 4096, 95).maxEdge);
        assertThrows(ImageConfig.Invalid.class, () -> new ImageConfig(true, 319, 60));
        assertThrows(ImageConfig.Invalid.class, () -> new ImageConfig(true, 4097, 60));
        assertThrows(ImageConfig.Invalid.class, () -> new ImageConfig(true, 1280, 19));
        assertThrows(ImageConfig.Invalid.class, () -> new ImageConfig(true, 1280, 96));
    }
    @Test public void savedSettingsRoundTrip() throws Exception {
        var file = temporary.newFile();
        Files.write(file.toPath(), new ImageConfig(false, 960, 45).json().toString().getBytes(StandardCharsets.UTF_8));
        ImageConfig read = ImageConfig.read(file);
        assertFalse(read.enabled);
        assertEquals(960, read.maxEdge);
        assertEquals(45, read.quality);
    }
    @Test public void malformedSettingsCannotChangeCompression() throws Exception {
        for (String value : new String[]{"{}", "{\"enabled\":true,\"maxEdge\":1280}",
            "{\"enabled\":\"true\",\"maxEdge\":1280,\"quality\":60}",
            "{\"enabled\":true,\"maxEdge\":\"1280\",\"quality\":60}",
            "{\"enabled\":true,\"maxEdge\":1280.5,\"quality\":60}",
            "{\"enabled\":true,\"maxEdge\":100,\"quality\":60}",
            "{\"enabled\":true,\"maxEdge\":1280,\"quality\":100}"}) {
            var file = temporary.newFile();
            Files.write(file.toPath(), value.getBytes(StandardCharsets.UTF_8));
            assertThrows(Exception.class, () -> ImageConfig.read(file));
        }
    }
}
