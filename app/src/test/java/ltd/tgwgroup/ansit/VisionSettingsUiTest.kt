package ltd.tgwgroup.ansit

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h900dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisionSettingsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun compressionAndOcrDraftCanBeEditedAndSaved() {
        val state = mutableStateOf(MainState(visionLoading = false))
        var saves = 0
        compose.setContent { AnsItTheme { AnsItContent(state.value,
            onVisionEdit = { state.value = state.value.copy(vision = it) },
            onVisionSave = { saves++ }) } }
        compose.onNodeWithTag("image_max_edge").performScrollTo().performTextReplacement("960")
        compose.onNodeWithTag("image_quality").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("ocr_enabled").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("960", state.value.vision.maxEdge)
            assertEquals("45", state.value.vision.quality)
            assertEquals(true, state.value.vision.ocrEnabled)
        }
        compose.onNodeWithTag("save_vision").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, saves) }
        render("vision-settings")
    }

    @Test fun savedOcrSwitchesModelCheckHintToText() {
        val state = mutableStateOf(MainState(visionLoading = false, visionSaved = VisionForm(ocrEnabled = true)))
        compose.setContent { AnsItTheme { AnsItContent(state.value) } }
        compose.onNodeWithText("检测只发送本地测试文字（已开启本地 OCR）；启用搜索时也会核对工具调用。")
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun invalidNumbersDisableSaving() {
        val state = mutableStateOf(MainState(visionLoading = false))
        compose.setContent { AnsItTheme { AnsItContent(state.value,
            onVisionEdit = { state.value = state.value.copy(vision = it) }) } }
        for (value in listOf("319", "4097", "abc", "")) {
            compose.onNodeWithTag("image_max_edge").performScrollTo().performTextReplacement(value)
            compose.onNodeWithTag("save_vision").performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithTag("image_max_edge").performScrollTo().performTextReplacement("1280")
        compose.onNodeWithTag("image_quality").performScrollTo().performTextReplacement("96")
        compose.onNodeWithTag("save_vision").performScrollTo().assertIsNotEnabled()
    }

    private fun render(name: String) {
        val directory = System.getProperty("ansit.renderDir") ?: return
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File(directory, name + ".png"); file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
