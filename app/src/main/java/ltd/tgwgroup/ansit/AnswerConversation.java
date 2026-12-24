package ltd.tgwgroup.ansit;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/**
 * In-memory history for one continuous answering session. Only the screenshot (or OCR text) and
 * final answer of each successful turn are retained; search/tool messages belong to their own turn.
 */
final class AnswerConversation {
    // A local bound avoids re-uploading an ever-growing screenshot history; the provider's own
    // context limit is the primary "full" signal and is reported the same way.
    static final int MAX_TURNS = 32;
    static final long MAX_CHARS = 20L * 1024 * 1024;
    private final List<JSONObject> messages = new ArrayList<>();
    private int turns;
    private long chars;
    private boolean full;

    synchronized List<JSONObject> snapshot() { return new ArrayList<>(messages); }
    /** OCR-text history only: a text-only model must never receive earlier screenshots. */
    synchronized List<JSONObject> snapshotTextOnly() {
        List<JSONObject> text = new ArrayList<>();
        for (int i = 0; i + 1 < messages.size(); i += 2) {
            if (messages.get(i).opt("content") instanceof String) {
                text.add(messages.get(i));
                text.add(messages.get(i + 1));
            }
        }
        return text;
    }
    synchronized boolean full() { return full; }
    synchronized void markFull() { full = true; }
    synchronized void reset() { messages.clear(); turns = 0; chars = 0; full = false; }
    synchronized boolean limitReached() {
        if (turns >= MAX_TURNS || chars >= MAX_CHARS) { full = true; return true; }
        return false;
    }
    synchronized void append(String base64Png, String answer) { appendImage("image/png", base64Png, answer); }
    synchronized void appendImage(String mimeType, String base64, String answer) {
        try { add(LlmCall.imageMessage(mimeType, base64, LlmCall.FRESH_QUESTION), answer, base64.length()); }
        catch (Exception impossible) { throw new IllegalStateException("Invalid conversation message", impossible); }
    }
    synchronized void appendText(String recognized, String answer) {
        try { add(LlmCall.textMessage(recognized, LlmCall.FRESH_QUESTION), answer, recognized.length()); }
        catch (Exception impossible) { throw new IllegalStateException("Invalid conversation message", impossible); }
    }
    private void add(JSONObject userMessage, String answer, long inputChars) {
        try {
            messages.add(userMessage);
            messages.add(LlmCall.assistantMessage(answer));
        } catch (Exception impossible) { throw new IllegalStateException("Invalid conversation message", impossible); }
        turns++;
        chars += inputChars + answer.length() + 64L;
    }
    synchronized int turns() { return turns; }
}
