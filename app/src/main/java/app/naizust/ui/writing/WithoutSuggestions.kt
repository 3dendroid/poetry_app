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
                            outAttributes.inputType =
                                outAttributes.inputType or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        }
                },
            )
        }
    }
    InterceptPlatformTextInput(interceptor, content)
}
