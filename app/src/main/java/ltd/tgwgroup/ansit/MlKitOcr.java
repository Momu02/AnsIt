package ltd.tgwgroup.ansit;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.system.Os;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.components.ComponentRegistrar;
import com.google.mlkit.common.internal.CommonComponentRegistrar;
import com.google.mlkit.common.sdkinternal.MlKitContext;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.common.internal.VisionCommonRegistrar;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import com.google.mlkit.vision.text.internal.TextRegistrar;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Bundled ML Kit Chinese recognition inside the root app_process. The normal app Context is
 * replaced with one created from the installed APK; any initialization failure is thrown so the
 * caller can fall back to sending the compressed screenshot.
 */
final class MlKitOcr implements OcrEngine {
    private static final long TIMEOUT_SECONDS = 20;
    private static final int MAX_TEXT = 20_000;
    private static final Object NATIVE_LOCK = new Object();
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "ansit-ocr");
        thread.setDaemon(true);
        return thread;
    });
    private static boolean nativeLoaded;
    private static volatile boolean unavailable;
    private TextRecognizer recognizer;

    @Override
    public String recognize(Bitmap bitmap) throws Exception {
        if (unavailable) throw new IllegalStateException("OCR unavailable after an earlier failure");
        // Bound the whole attempt: module lookup during initialization can block independently of
        // the recognition task, and a stuck OCR must never stall the answer turn.
        FutureTask<String> attempt = new FutureTask<>(() -> recognizeOnce(bitmap));
        EXECUTOR.execute(attempt);
        try { return attempt.get(TIMEOUT_SECONDS, TimeUnit.SECONDS); }
        catch (TimeoutException timeout) {
            unavailable = true;
            attempt.cancel(true);
            throw timeout;
        } catch (java.util.concurrent.ExecutionException failed) {
            unavailable = true;
            Throwable cause = failed.getCause();
            if (cause instanceof Exception exception) throw exception;
            if (cause instanceof Error error) throw error;
            throw failed;
        } catch (InterruptedException interrupted) {
            attempt.cancel(true);
            Thread.currentThread().interrupt();
            throw new java.util.concurrent.CancellationException("OCR cancelled");
        }
    }

    private synchronized String recognizeOnce(Bitmap bitmap) throws Exception {
        if (recognizer == null) recognizer = create();
        Text text = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)),
            TIMEOUT_SECONDS, TimeUnit.SECONDS);
        String value = text.getText().trim();
        // One extra screen of text is never useful and only grows the request.
        return value.length() > MAX_TEXT ? value.substring(0, MAX_TEXT) : value;
    }

    private static TextRecognizer create() throws Exception {
        Context context = RootMain.packageContext();
        prepareNative(context);
        // app_process never runs the manifest's MlKitInitProvider, so initialize the same
        // registrars it would have discovered.
        MlKitContext.initializeIfNeeded(context, List.<ComponentRegistrar>of(
            new TextRegistrar(), new VisionCommonRegistrar(), new CommonComponentRegistrar()));
        return TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
    }

    /**
     * The APK is installed with extractNativeLibs=false and app_process has no native library
     * directory, so extract the pipeline library and load it before ML Kit asks for it by name.
     */
    private static void prepareNative(Context context) throws Exception {
        synchronized (NATIVE_LOCK) {
            if (nativeLoaded) return;
            File directory = new File(context.getCacheDir(), "ocr-native");
            if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory())
                throw new IOException("Cannot create OCR native directory");
            File target = null;
            try (ZipFile apk = new ZipFile(context.getApplicationInfo().sourceDir)) {
                for (String abi : Build.SUPPORTED_ABIS) {
                    ZipEntry entry = apk.getEntry("lib/" + abi + "/libmlkit_google_ocr_pipeline.so");
                    if (entry == null) continue;
                    target = new File(directory, "libmlkit_google_ocr_pipeline-" + abi + ".so");
                    File temporary = new File(directory, target.getName() + ".tmp");
                    try (InputStream in = apk.getInputStream(entry); FileOutputStream out = new FileOutputStream(temporary)) {
                        byte[] block = new byte[64 * 1024];
                        int count;
                        while ((count = in.read(block)) != -1) out.write(block, 0, count);
                    }
                    Os.chmod(temporary.getPath(), 0700);
                    if (!temporary.renameTo(target) && (!target.delete() || !temporary.renameTo(target)))
                        throw new IOException("Cannot publish OCR native library");
                    break;
                }
            }
            if (target == null) throw new IllegalStateException("OCR native library missing for this ABI");
            String path = System.getProperty("java.library.path", "");
            if (!path.contains(directory.getAbsolutePath()))
                System.setProperty("java.library.path", path + File.pathSeparator + directory.getAbsolutePath());
            System.load(target.getAbsolutePath());
            nativeLoaded = true;
        }
    }
}
