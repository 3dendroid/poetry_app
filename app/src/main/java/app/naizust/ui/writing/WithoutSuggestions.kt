package app.naizust.ui.writing

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Gboard shows suggestions in a plain text field despite NO_SUGGESTIONS, so the field poses as a visible password.
 * It is also said to have one line, for the keyboard to have "next" instead of a line break.
 */
internal fun withoutSuggestions(inputType: Int): Int =
    (inputType and InputType.TYPE_MASK_VARIATION.inv() and InputType.TYPE_TEXT_FLAG_MULTI_LINE.inv()) or
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

/** Asks the keyboard not to suggest words: autoCorrectEnabled = false only turns off autocorrection. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WithoutSuggestions(content: @Composable () -> Unit) {
    val interceptor = remember {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod(
                object : PlatformTextInputMethodRequest {
                    override fun createInputConnection(outAttributes: EditorInfo): InputConnection =
                        request.createInputConnection(outAttributes).also {
                            outAttributes.inputType = withoutSuggestions(outAttributes.inputType)
                        }
                },
            )
        }
    }
    InterceptPlatformTextInput(interceptor, content)
}
