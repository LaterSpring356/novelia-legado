// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTextFieldMiuixStateTest {

    @Test
    fun visualTransformationMapsPasswordToMaskOutputTransformation() {
        assertNull(VisualTransformation.None.toMiuixOutputTransformation())
        assertTrue(PasswordVisualTransformation('*').toMiuixOutputTransformation() is PasswordMaskOutputTransformation)
    }

    @Test
    fun keyboardActionsResolveHandlerForConfiguredImeAction() {
        var searched = false
        val actions = KeyboardActions(onSearch = { searched = true })

        assertNull(actions.toKeyboardActionHandler(ImeAction.Done))
        val handler = actions.toKeyboardActionHandler(ImeAction.Search)
        assertNotNull(handler)
        handler!!.onKeyboardAction {}
        assertTrue(searched)
    }
}
