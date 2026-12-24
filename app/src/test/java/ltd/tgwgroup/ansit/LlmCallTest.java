package ltd.tgwgroup.ansit;

import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import java.util.concurrent.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class LlmCallTest {
    private static final String KEY = "test-only-credential";
    @Test public void normalizesBaseAndFullEndpoint() throws Exception {
        assertEquals("https://example.com/v1/chat/completions",new ApiConfig("https://example.com",KEY,"vision").endpoint);
        assertEquals("https://example.com/v1/chat/completions",new ApiConfig("https://example.com/v1/",KEY,"vision").endpoint);
        assertEquals("https://example.com/custom/chat/completions",new ApiConfig("https://example.com/custom/chat/completions",KEY,"vision").endpoint);
        assertThrows(ApiConfig.Invalid.class,()->new ApiConfig("https://user:pass@example.com",KEY,"vision"));
        assertThrows(ApiConfig.Invalid.class,()->new ApiConfig("https://example.com?token=private",KEY,"vision"));
        assertThrows(ApiConfig.Invalid.class,()->new ApiConfig("https://example.com",KEY,""));
    }
    @Test public void customHeadersAreSentWithModelRequests() throws Exception {
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}"));
            server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"vision",
                ApiConfig.parseHeaders("X-Title: AnsIt\nHTTP-Referer: https://example.com"));
            assertEquals("ok",new LlmCall().answerImage(config,"frame"));
            RecordedRequest recorded=server.takeRequest(2,TimeUnit.SECONDS); assertNotNull(recorded);
            assertEquals("AnsIt",recorded.getHeader("X-Title"));
            assertEquals("https://example.com",recorded.getHeader("HTTP-Referer"));
            assertEquals("Bearer "+KEY,recorded.getHeader("Authorization"));
        }
    }
    @Test public void eachImageIsAnIndependentConversation() throws Exception {
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"choices\":[{\"message\":{\"content\":\"独立答案1\"}}]}"));
            server.enqueue(new MockResponse().setBody("{\"choices\":[{\"message\":{\"content\":\"独立答案2\"}}]}"));
            server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"my-vision-model");
            assertEquals("独立答案1",new LlmCall().answerImage(config,"first-frame"));
            assertEquals("独立答案2",new LlmCall().answerImage(config,"second-frame"));
            for(int i=0;i<2;i++) {
                RecordedRequest recorded=server.takeRequest(2,TimeUnit.SECONDS); assertNotNull(recorded);
                assertEquals("POST",recorded.getMethod());assertEquals("/v1/chat/completions",recorded.getPath());
                assertEquals("Bearer "+KEY,recorded.getHeader("Authorization"));
                JSONObject request=new JSONObject(recorded.getBody().readUtf8());
                assertEquals("my-vision-model",request.getString("model"));assertFalse(request.getBoolean("stream"));
                assertEquals(2,request.getJSONArray("messages").length());
                assertEquals("system",request.getJSONArray("messages").getJSONObject(0).getString("role"));
                assertEquals("user",request.getJSONArray("messages").getJSONObject(1).getString("role"));
                String image=request.getJSONArray("messages").getJSONObject(1).getJSONArray("content").getJSONObject(1).getJSONObject("image_url").getString("url");
                assertEquals("data:image/png;base64,"+(i==0?"first-frame":"second-frame"),image);
                assertFalse(request.has("conversation"));assertFalse(request.has("previous_response_id"));
                assertFalse(request.toString().contains("独立答案"));
            }
        }
    }
    @Test public void ocrTextIsSentAsPlainUserContentWithoutAnImage() throws Exception {
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}"));
            server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"vision");
            assertEquals("ok",new LlmCall().answerText(config,SearchConfig.disabled(),"识别出的题目文字",
                java.util.Collections.emptyList(),AnswerPromptConfig.DEFAULT));
            JSONObject request=new JSONObject(server.takeRequest().getBody().readUtf8());
            JSONArray messages=request.getJSONArray("messages");
            assertEquals(2,messages.length());
            String content=messages.getJSONObject(1).getString("content");
            assertTrue(content.contains("识别出的题目文字"));
            assertFalse(request.toString().contains("image_url"));
            assertFalse(request.has("tools"));
        }
    }
    @Test public void jpegScreenshotKeepsItsMimeTypeAndHighDetail() throws Exception {
        JSONObject message=LlmCall.imageMessage("image/jpeg","compressed","题目");
        JSONObject image=message.getJSONArray("content").getJSONObject(1).getJSONObject("image_url");
        assertEquals("data:image/jpeg;base64,compressed",image.getString("url"));
        assertEquals("high",image.getString("detail"));
        assertEquals("data:image/png;base64,legacy",LlmCall.imageMessage("legacy","题目")
            .getJSONArray("content").getJSONObject(1).getJSONObject("image_url").getString("url"));
    }
    @Test public void errorsAreSanitizedAndRedirectIsNotFollowed() throws Exception {
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(401).setBody(KEY));
            server.enqueue(new MockResponse().setResponseCode(302).setHeader("Location","/stolen"));
            server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"vision");
            LlmCall.Failure failure=assertThrows(LlmCall.Failure.class,()->new LlmCall().answerImage(config,"frame"));
            assertFalse(failure.getMessage().contains(KEY));assertTrue(failure.getMessage().contains("401"));
            assertThrows(LlmCall.Failure.class,()->new LlmCall().answerImage(config,"frame"));
            assertEquals(2,server.getRequestCount());
        }
    }
    @Test public void serverErrorReasonIsShownButCredentialsAreRedacted() throws Exception {
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(400).setBody(
                "{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"This OpenCode Go model is hosted outside Europe and the United States.\\n" + KEY + " " + "header-secret-value" + "\"}}"));
            server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"deepseek-v4-pro",
                ApiConfig.parseHeaders("X-Api-Key: header-secret-value"));
            LlmCall.Failure failure=assertThrows(LlmCall.Failure.class,()->new LlmCall().answerText(config,
                SearchConfig.disabled(),"题目",java.util.Collections.emptyList(),AnswerPromptConfig.DEFAULT));
            assertTrue(failure.getMessage().contains("HTTP 400"));
            assertTrue(failure.getMessage().contains("hosted outside Europe and the United States. *** ***"));
            assertFalse(failure.getMessage().contains(KEY));
            assertFalse(failure.getMessage().contains("header-secret-value"));
        }
    }
    @Test public void cancelledCallCannotReturnAnAnswer() throws Exception {
        ExecutorService executor=Executors.newSingleThreadExecutor();
        try(MockWebServer server=new MockWebServer()) {
            server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));server.start();
            ApiConfig config=new ApiConfig(server.url("/v1").toString(),KEY,"vision");
            LlmCall call=new LlmCall();
            Future<?> task=executor.submit(()->assertThrows(CancellationException.class,()->call.answerImage(config,"frame")));
            assertNotNull(server.takeRequest(2,TimeUnit.SECONDS));call.cancel();task.get(3,TimeUnit.SECONDS);
            assertThrows(CancellationException.class,()->call.answerImage(config,"other"));
        } finally { executor.shutdownNow(); }
    }
}
