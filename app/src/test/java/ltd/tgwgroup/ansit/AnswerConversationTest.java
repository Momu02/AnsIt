package ltd.tgwgroup.ansit;

import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnswerConversationTest {
    @Test public void successfulTurnsAppendOnlyScreenshotAndFinalAnswer() throws Exception {
        AnswerConversation conversation = new AnswerConversation();
        conversation.append("image-one", "答案一");
        conversation.append("image-two", "答案二");
        assertEquals(2, conversation.turns());
        List<JSONObject> messages = conversation.snapshot();
        assertEquals(4, messages.size());
        assertEquals("user", messages.get(0).getString("role"));
        assertEquals("assistant", messages.get(1).getString("role"));
        assertEquals("答案一", messages.get(1).getString("content"));
        assertEquals("user", messages.get(2).getString("role"));
        assertFalse(messages.toString().contains("tool_calls"));
    }
    @Test public void ocrTurnsKeepTextAndCompressedTurnsKeepTheirMimeType() throws Exception {
        AnswerConversation conversation = new AnswerConversation();
        conversation.appendText("识别文字", "答案一");
        conversation.appendImage("image/jpeg", "jpeg-frame", "答案二");
        List<JSONObject> messages = conversation.snapshot();
        assertEquals(4, messages.size());
        assertTrue(messages.get(0).getString("content").contains("识别文字"));
        assertFalse(messages.get(0).toString().contains("image_url"));
        assertEquals("data:image/jpeg;base64,jpeg-frame", messages.get(2).getJSONArray("content")
            .getJSONObject(1).getJSONObject("image_url").getString("url"));
    }
    @Test public void textOnlySnapshotSkipsEarlierScreenshotTurns() throws Exception {
        AnswerConversation conversation = new AnswerConversation();
        conversation.append("image-one", "图片答案");
        conversation.appendText("识别文字", "文本答案");
        conversation.appendImage("image/jpeg", "jpeg-frame", "图片答案二");
        List<JSONObject> text = conversation.snapshotTextOnly();
        assertEquals(2, text.size());
        assertTrue(text.get(0).getString("content").contains("识别文字"));
        assertFalse(text.toString().contains("image_url"));
        assertEquals(6, conversation.snapshot().size());
    }
    @Test public void providerFullFreezesUntilReset() {
        AnswerConversation conversation = new AnswerConversation();
        assertFalse(conversation.full());
        conversation.markFull();
        assertTrue(conversation.full());
        conversation.append("image", "answer");
        assertTrue(conversation.full());
        conversation.reset();
        assertFalse(conversation.full());
        assertEquals(0, conversation.turns());
        assertTrue(conversation.snapshot().isEmpty());
    }
    @Test public void localLimitMarksTheSessionFull() {
        AnswerConversation conversation = new AnswerConversation();
        for (int i = 0; i < AnswerConversation.MAX_TURNS; i++) conversation.append("i", "a");
        assertTrue(conversation.limitReached());
        assertTrue(conversation.full());
    }
}
