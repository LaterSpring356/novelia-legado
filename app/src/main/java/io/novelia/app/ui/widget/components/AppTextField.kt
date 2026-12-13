package io.novelia.app.ui.widget.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.InputField as MiuixSearchBarInputField
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldColors as MiuixTextFieldColors
import top.yukonga.miuix.kmp.basic.TextFieldDefaults as MiuixTextFieldDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    backgroundColor: Color = Color.Unspecified,
    label: String? = null,
    labelPosition: TextFieldLabelPosition = TextFieldLabelPosition.Attached(),
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    shape: Shape = TextFieldDefaults.shape,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val engine = LegadoTheme.composeEngine
    val isMiuix = ThemeResolver.isMiuixEngine(engine)

    if (engine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.basic.TextField(
                state = state,
                modifier = modifier.oxygenInputSemantics(isError),
                enabled = enabled,
                readOnly = readOnly,
                label = label?.let { { AppText(it) } },
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                prefix = prefix,
                suffix = suffix,
                supportingText = supportingText,
                isError = isError,
                keyboardOptions = keyboardOptions,
                shape = shape,
                colors = oxygenFieldColors(backgroundColor),
                interactionSource = interactionSource,
                inputTransformation = inputTransformation,
                outputTransformation = outputTransformation,
                onKeyboardAction = onKeyboardAction,
                lineLimits = lineLimits,
                onTextLayout = onTextLayout,
                scrollState = scrollState,
                contentPadding = contentPadding ?: io.oxygenx.ui.basic.TextFieldDefaults.contentPadding,
            )
        }
        return
    }

    if (isMiuix) {
        MiuixTextField(
            state = state,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            colors = MiuixTextFieldDefaults.textFieldColors(
                backgroundColor = if (backgroundColor != Color.Unspecified) {
                    backgroundColor
                } else {
                    MiuixTheme.colorScheme.surfaceContainerHigh
                },
            ),
            label = label ?: "",
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            onTextLayout = onTextLayout,
            scrollState = scrollState,
            interactionSource = interactionSource
        )
    } else {
        val resolvedContentPadding =
            contentPadding ?: if (label == null || labelPosition is TextFieldLabelPosition.Above) {
                TextFieldDefaults.contentPaddingWithoutLabel()
            } else {
                TextFieldDefaults.contentPaddingWithLabel()
            }

        val resolvedColors = if (backgroundColor != Color.Unspecified) {
            TextFieldDefaults.colors(
                focusedContainerColor = backgroundColor,
                unfocusedContainerColor = backgroundColor,
                disabledContainerColor = backgroundColor,
                errorContainerColor = backgroundColor,
                focusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().focusedIndicatorColor,
                unfocusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().unfocusedIndicatorColor,
                disabledIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().disabledIndicatorColor,
            )
        } else {
            TextFieldDefaults.colors()
        }

        TextField(
            state = state,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            labelPosition = labelPosition,
            label = label?.let { { AppText(it) } },
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            prefix = prefix,
            suffix = suffix,
            supportingText = supportingText,
            isError = isError,
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            onTextLayout = onTextLayout,
            scrollState = scrollState,
            shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
            colors = resolvedColors,
            contentPadding = resolvedContentPadding,
            interactionSource = interactionSource
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    backgroundColor: Color = Color.Unspecified,
    label: String? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = TextFieldDefaults.shape,
    interactionSource: MutableInteractionSource? = null,
) {
    val engine = LegadoTheme.composeEngine
    val isMiuix = ThemeResolver.isMiuixEngine(engine)

    if (engine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.basic.TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier.oxygenInputSemantics(isError),
                enabled = enabled,
                readOnly = readOnly,
                label = label?.let { { AppText(it) } },
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                prefix = prefix,
                suffix = suffix,
                supportingText = supportingText,
                isError = isError,
                keyboardOptions = keyboardOptions,
                shape = shape,
                colors = oxygenFieldColors(backgroundColor),
                interactionSource = interactionSource,
                visualTransformation = visualTransformation,
                keyboardActions = keyboardActions,
                singleLine = singleLine,
                maxLines = maxLines,
                minLines = minLines,
            )
        }
        return
    }

    if (isMiuix) {
        MiuixStateTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            colors = MiuixTextFieldDefaults.textFieldColors(
                backgroundColor = if (backgroundColor != Color.Unspecified) {
                    backgroundColor
                } else {
                    MiuixTheme.colorScheme.surfaceContainerHigh
                },
            ),
            label = label ?: "",
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            outputTransformation = visualTransformation.toMiuixOutputTransformation(),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            lineLimits = if (singleLine) {
                TextFieldLineLimits.SingleLine
            } else {
                TextFieldLineLimits.MultiLine(
                    minHeightInLines = minLines,
                    maxHeightInLines = maxLines,
                )
            },
            interactionSource = interactionSource,
        )
    } else {
        val resolvedColors = if (backgroundColor != Color.Unspecified) {
            TextFieldDefaults.colors(
                focusedContainerColor = backgroundColor,
                unfocusedContainerColor = backgroundColor,
                disabledContainerColor = backgroundColor,
                errorContainerColor = backgroundColor,
                focusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().focusedIndicatorColor,
                unfocusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().unfocusedIndicatorColor,
                disabledIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().disabledIndicatorColor,
            )
        } else {
            TextFieldDefaults.colors()
        }

        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            label = label?.let { { AppText(it) } },
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            prefix = prefix,
            suffix = suffix,
            supportingText = supportingText,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
            colors = resolvedColors,
            interactionSource = interactionSource
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    backgroundColor: Color = Color.Unspecified,
    label: String? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = TextFieldDefaults.shape,
    interactionSource: MutableInteractionSource? = null,
) {
    // Material TextField keeps selection; Miuix String API cannot — use M3 path for MD editors.
    val resolvedColors = if (backgroundColor != Color.Unspecified) {
        TextFieldDefaults.colors(
            focusedContainerColor = backgroundColor,
            unfocusedContainerColor = backgroundColor,
            disabledContainerColor = backgroundColor,
            errorContainerColor = backgroundColor,
            focusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().focusedIndicatorColor,
            unfocusedIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().unfocusedIndicatorColor,
            disabledIndicatorColor = if (backgroundColor == Color.Transparent) Color.Transparent else TextFieldDefaults.colors().disabledIndicatorColor,
        )
    } else {
        TextFieldDefaults.colors()
    }

    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = label?.let { { AppText(it) } },
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
        colors = resolvedColors,
        interactionSource = interactionSource,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextFieldSurface(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: String? = null,
    labelPosition: TextFieldLabelPosition = TextFieldLabelPosition.Attached(),
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    shape: Shape = TextFieldDefaults.shape,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    AppTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        backgroundColor = LegadoTheme.colorScheme.surface,
        label = label,
        labelPosition = labelPosition,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        onTextLayout = onTextLayout,
        scrollState = scrollState,
        shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
        contentPadding = contentPadding,
        interactionSource = interactionSource
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDenseTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    backgroundColor: Color = Color.Unspecified,
    label: String? = null,
    labelPosition: TextFieldLabelPosition = TextFieldLabelPosition.Attached(),
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    shape: Shape = TextFieldDefaults.shape,
    interactionSource: MutableInteractionSource? = null,
    miuixUseSearchBarInputField: Boolean = false,
    miuixSearchBarLabel: String = label ?: "",
    miuixOnSearch: (String) -> Unit = {},
) {
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)
    if (isMiuix && miuixUseSearchBarInputField) {
        MiuixSearchBarInputField(
            query = state.text.toString(),
            onQueryChange = { newQuery ->
                val current = state.text.toString()
                if (newQuery != current) {
                    state.edit {
                        replace(0, length, newQuery)
                    }
                }
            },
            onSearch = miuixOnSearch,
            expanded = false,
            onExpandedChange = {},
            modifier = modifier.heightIn(min = 45.dp),
            label = miuixSearchBarLabel,
            enabled = enabled,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            interactionSource = interactionSource
        )
        return
    }

    val denseMinHeight = if (isMiuix) 45.dp else 48.dp
    val denseBackgroundColor = if (isMiuix && backgroundColor == Color.Unspecified) {
        MiuixTheme.colorScheme.surfaceContainerHigh
    } else {
        backgroundColor
    }

    AppTextField(
        state = state,
        modifier = modifier.heightIn(min = denseMinHeight),
        enabled = enabled,
        readOnly = readOnly,
        backgroundColor = denseBackgroundColor,
        label = label,
        labelPosition = labelPosition,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        onTextLayout = onTextLayout,
        scrollState = scrollState,
        shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
        contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp, start = 12.dp, end = 12.dp),
        interactionSource = interactionSource
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextFieldSurface(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: String? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = TextFieldDefaults.shape,
    interactionSource: MutableInteractionSource? = null,
) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        backgroundColor = LegadoTheme.colorScheme.surface,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = if (LegadoTheme.composeEngine == ComposeEngine.Mochi) MochiRoundedRectangle(22.dp) else shape,
        interactionSource = interactionSource
    )
}

@Composable
private fun oxygenFieldColors(background: Color): io.oxygenx.ui.basic.TextFieldColors {
    val defaults = io.oxygenx.ui.basic.TextFieldDefaults.colors()
    if (background == Color.Unspecified) return defaults
    return defaults.copy(
        containerColor = background,
        disabledContainerColor = background,
        indicatorColor = if (background == Color.Transparent) Color.Transparent else defaults.indicatorColor,
        focusedIndicatorColor = if (background == Color.Transparent) Color.Transparent else defaults.focusedIndicatorColor,
        disabledIndicatorColor = if (background == Color.Transparent) Color.Transparent else defaults.disabledIndicatorColor,
    )
}

@Composable
private fun Modifier.oxygenInputSemantics(isError: Boolean): Modifier {
    if (!isError) return this
    val message = stringResource(R.string.error)
    return semantics { error(message) }
}

/**
 * Miuix 的 state 版输入框把受控值交给 `TextFieldState`，这里负责与宿主的 String 值双向同步：
 * 外部值变化（切换条目、程序化清空）回写输入框；输入框自身变化只在确实不同时回调，避免回环。
 */
@Composable
private fun MiuixStateTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    readOnly: Boolean,
    colors: MiuixTextFieldColors,
    label: String,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    outputTransformation: OutputTransformation?,
    lineLimits: TextFieldLineLimits,
    interactionSource: MutableInteractionSource?,
) {
    val fieldState = rememberTextFieldState(value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (fieldState.text.toString() != value) {
            fieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }
            .distinctUntilChanged()
            .collect { text -> if (text != latestValue) latestOnValueChange(text) }
    }
    MiuixTextField(
        state = fieldState,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        colors = colors,
        label = label,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = keyboardActions.toKeyboardActionHandler(keyboardOptions.imeAction),
        outputTransformation = outputTransformation,
        lineLimits = lineLimits,
        interactionSource = interactionSource,
    )
}

/**
 * Miuix 的 state 版输入框不再接受 [VisualTransformation]，密码遮挡改写成输出变换：
 * 逐字符替换为等长的遮挡字符，光标与选区映射因此仍是 1:1。
 */
internal class PasswordMaskOutputTransformation(private val mask: Char) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (length == 0) return
        val masked = mask.toString()
        for (index in 0 until length) {
            replace(index, index + 1, masked)
        }
    }
}

internal fun VisualTransformation.toMiuixOutputTransformation(): OutputTransformation? = when {
    this == VisualTransformation.None -> null
    this is PasswordVisualTransformation -> PasswordMaskOutputTransformation(mask)
    else -> PasswordMaskOutputTransformation('•')
}

internal fun KeyboardActions.toKeyboardActionHandler(imeAction: ImeAction): KeyboardActionHandler? {
    val handler = when (imeAction) {
        ImeAction.Done -> onDone
        ImeAction.Go -> onGo
        ImeAction.Next -> onNext
        ImeAction.Previous -> onPrevious
        ImeAction.Search -> onSearch
        ImeAction.Send -> onSend
        else -> null
    } ?: return null
    return object : KeyboardActionHandler {
        override fun onKeyboardAction(performDefaultAction: () -> Unit) {
            handler.invoke(
                object : KeyboardActionScope {
                    override fun defaultKeyboardAction(imeAction: ImeAction) = performDefaultAction()
                },
            )
        }
    }
}
