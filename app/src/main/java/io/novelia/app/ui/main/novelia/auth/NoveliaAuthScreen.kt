package io.novelia.app.ui.main.novelia.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.theme.CouiTheme
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LocalHazeState
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.responsiveHazeEffect
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.button.AppIconButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private val AuthPillShape = RoundedCornerShape(percent = 50)
private val AuthFieldHeight = 56.dp

@Composable
fun NoveliaAuthScreen(
    onAuthSuccess: () -> Unit,
    onBack: () -> Unit,
    viewModel: NoveliaAuthViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                NoveliaAuthEffect.AuthSuccess -> onAuthSuccess()
                is NoveliaAuthEffect.ShowToast -> context.toastOnUi(effect.message)
            }
        }
    }

    NoveliaAuthScreenContent(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onBack,
    )
}

@Composable
internal fun NoveliaAuthScreenContent(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    onBack: () -> Unit,
) {
    val title = when (state.mode) {
        NoveliaAuthMode.Login -> stringResource(R.string.novelia_auth_title_login)
        NoveliaAuthMode.Register -> stringResource(R.string.novelia_auth_title_register)
        NoveliaAuthMode.ResetPassword -> stringResource(R.string.novelia_auth_title_reset)
    }
    val submitLabel = when (state.mode) {
        NoveliaAuthMode.Login -> stringResource(R.string.novelia_auth_title_login)
        NoveliaAuthMode.Register -> stringResource(R.string.novelia_auth_title_register)
        NoveliaAuthMode.ResetPassword -> stringResource(R.string.novelia_auth_title_reset)
    }
    val scrollState = rememberScrollState()
    val collapseThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    val showCompactBar by remember {
        derivedStateOf { scrollState.value > collapseThreshold }
    }

    AppScaffold { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TopBarNavigationButton(onBack)
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth(),
                    ) {
                        AppText(
                            text = stringResource(R.string.novelia_auth_heading, title),
                            style = LegadoTheme.typography.headlineMedium,
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        AnimatedContent(
                            targetState = state.mode,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(120))
                            },
                            label = "authForm",
                        ) { mode ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when (mode) {
                                    NoveliaAuthMode.Login -> LoginForm(state, onIntent) {
                                        onIntent(NoveliaAuthIntent.Submit)
                                    }
                                    NoveliaAuthMode.Register -> RegisterForm(state, onIntent) {
                                        onIntent(NoveliaAuthIntent.Submit)
                                    }
                                    NoveliaAuthMode.ResetPassword -> ResetPasswordForm(state, onIntent) {
                                        onIntent(NoveliaAuthIntent.Submit)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AuthErrorCard(error = state.error)

                        Spacer(modifier = Modifier.height(8.dp))

                        AuthPrimaryButton(
                            text = submitLabel,
                            loading = state.loading,
                            enabled = !state.otpSending,
                            onClick = { onIntent(NoveliaAuthIntent.Submit) },
                        )
                    }
                }
            }

            AuthCompactBar(
                visible = showCompactBar,
                title = "Novelia $title",
                onBack = onBack,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun AuthCompactBar(
    visible: Boolean,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 },
        modifier = modifier,
    ) {
        val hazeState = LocalHazeState.current
        val containerColor = GlassTopAppBarDefaults.containerColor()
        val backgroundModifier = if (hazeState != null) {
            Modifier
                .background(containerColor)
                .responsiveHazeEffect(state = hazeState)
        } else {
            Modifier.background(containerColor)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(backgroundModifier)
                .padding(start = 16.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarNavigationButton(onBack)
            Spacer(modifier = Modifier.size(8.dp))
            AppText(
                text = title,
                style = LegadoTheme.typography.titleMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LoginForm(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    onSubmit: () -> Unit,
) {
    AuthPillField(
        value = state.username,
        onValueChange = { onIntent(NoveliaAuthIntent.UsernameChanged(it)) },
        placeholder = stringResource(R.string.novelia_auth_placeholder_username_or_email),
        leadingIcon = Icons.Outlined.Person,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        testTag = "auth_username",
    )
    AuthPasswordField(
        state = state,
        onIntent = onIntent,
        imeAction = ImeAction.Done,
        onImeAction = onSubmit,
    )
}

@Composable
private fun RegisterForm(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    onSubmit: () -> Unit,
) {
    AuthPillField(
        value = state.username,
        onValueChange = { onIntent(NoveliaAuthIntent.UsernameChanged(it)) },
        placeholder = stringResource(R.string.novelia_auth_placeholder_username),
        leadingIcon = Icons.Outlined.Person,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        testTag = "auth_username",
    )
    AuthPasswordField(
        state = state,
        onIntent = onIntent,
        imeAction = ImeAction.Next,
    )
    AuthPillField(
        value = state.email,
        onValueChange = { onIntent(NoveliaAuthIntent.EmailChanged(it)) },
        placeholder = stringResource(R.string.novelia_auth_placeholder_email),
        leadingIcon = Icons.Outlined.Email,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        testTag = "auth_email",
    )
    AuthOtpRow(state, onIntent, onImeAction = onSubmit)
    AppText(
        text = stringResource(R.string.novelia_auth_spam_hint),
        style = LegadoTheme.typography.bodySmall,
        color = LegadoTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ResetPasswordForm(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    onSubmit: () -> Unit,
) {
    AuthPillField(
        value = state.email,
        onValueChange = { onIntent(NoveliaAuthIntent.EmailChanged(it)) },
        placeholder = stringResource(R.string.novelia_auth_placeholder_email),
        leadingIcon = Icons.Outlined.Email,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        testTag = "auth_email",
    )
    AuthOtpRow(state, onIntent, imeAction = ImeAction.Next)
    AuthPasswordField(
        state = state,
        onIntent = onIntent,
        placeholder = stringResource(R.string.novelia_auth_placeholder_new_password),
        imeAction = ImeAction.Done,
        onImeAction = onSubmit,
    )
    AppText(
        text = stringResource(R.string.novelia_auth_spam_hint),
        style = LegadoTheme.typography.bodySmall,
        color = LegadoTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AuthPillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    testTag: String,
    secure: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val visualTransformation = if (secure && !passwordVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    when (LegadoTheme.composeEngine) {
        ComposeEngine.Material, ComposeEngine.Oxygen -> MaterialAuthField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            modifier = modifier,
            testTag = testTag,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            trailingContent = if (secure && onTogglePassword != null) {
                {
                    AuthPasswordVisibilityButton(
                        passwordVisible = passwordVisible,
                        onClick = onTogglePassword,
                    )
                }
            } else {
                null
            },
        )
        ComposeEngine.Miuix -> MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .fillMaxWidth()
                .height(AuthFieldHeight)
                .testTag(testTag),
            label = placeholder,
            useLabelAsPlaceholder = true,
            singleLine = true,
            textStyle = LegadoTheme.typography.bodyLarge,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            leadingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                }
            },
            trailingIcon = if (secure && onTogglePassword != null) {
                {
                    AuthPasswordVisibilityButton(
                        passwordVisible = passwordVisible,
                        onClick = onTogglePassword,
                    )
                }
            } else {
                null
            },
            visualTransformation = visualTransformation,
        )
        ComposeEngine.Mochi -> if (secure) {
            MochiPasswordField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                modifier = modifier,
                testTag = testTag,
                passwordVisible = passwordVisible,
                onTogglePassword = onTogglePassword,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )
        } else {
            MochiTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                placeholder = placeholder,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                textStyle = MochiTheme.textStyles.body,
                leading = {
                    AppIcon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        ComposeEngine.Coui -> CouiAuthField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            modifier = modifier,
            testTag = testTag,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            onTogglePassword = if (secure) onTogglePassword else null,
            passwordVisible = passwordVisible,
        )
    }
}

@Composable
private fun MaterialAuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier,
    testTag: String,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    trailingContent: (@Composable () -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val containerColor by animateColorAsState(
        targetValue = if (focused) {
            LegadoTheme.colorScheme.surfaceContainerHigh
        } else {
            LegadoTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(200),
        label = "authFieldContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) LegadoTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "authFieldBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) LegadoTheme.colorScheme.primary else LegadoTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "authFieldIcon",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AuthFieldHeight)
            .clip(AuthPillShape)
            .background(containerColor)
            .border(width = 1.5.dp, color = borderColor, shape = AuthPillShape)
            .testTag(testTag)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.size(10.dp))

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = LegadoTheme.typography.bodyLarge.copy(
                color = LegadoTheme.colorScheme.onSurface,
            ),
            singleLine = true,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            cursorBrush = SolidColor(LegadoTheme.colorScheme.primary),
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        AppText(
                            text = placeholder,
                            style = LegadoTheme.typography.bodyLarge,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )

        trailingContent?.invoke()
    }
}

@Composable
private fun MochiPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier,
    testTag: String,
    passwordVisible: Boolean,
    onTogglePassword: (() -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val textStyle = MochiTheme.textStyles.body.copy(
        color = MochiTheme.colorScheme.onSurface,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AuthFieldHeight)
            .testTag(testTag)
            .background(
                color = MochiDefaults.groupedContainer(),
                shape = MochiRoundedRectangle(28.dp),
            )
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (focused) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.size(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = textStyle,
            singleLine = true,
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation('•')
            },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            cursorBrush = SolidColor(MochiTheme.colorScheme.primary),
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        AppText(
                            text = placeholder,
                            style = textStyle.copy(color = MochiTheme.colorScheme.onSurfaceVariant),
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (onTogglePassword != null) {
            AuthPasswordVisibilityButton(
                passwordVisible = passwordVisible,
                onClick = onTogglePassword,
            )
        }
    }
}

@Composable
private fun CouiAuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier,
    testTag: String,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    onTogglePassword: (() -> Unit)?,
    passwordVisible: Boolean,
) {
    com.itos.coui.textfield.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .height(AuthFieldHeight)
            .testTag(testTag),
        placeholder = placeholder,
        useLabelAsPlaceholder = true,
        leading = {
            AppIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = CouiTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailing = if (onTogglePassword != null) {
            {
                AuthPasswordVisibilityButton(
                    passwordVisible = passwordVisible,
                    onClick = onTogglePassword,
                )
            }
        } else {
            null
        },
        textStyle = LegadoTheme.typography.bodyLarge,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = CouiShape(28.dp),
    )
}

@Composable
private fun AuthPasswordVisibilityButton(
    passwordVisible: Boolean,
    onClick: () -> Unit,
) {
    val description = stringResource(
        if (passwordVisible) R.string.hide_password else R.string.show_password,
    )
    val icon = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility

    when {
        LegadoTheme.composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported() -> {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .testTag("auth_password_visibility")
                    .clip(CouiCapsuleShape)
                    .couiButtonFeedback(
                        dark = CouiTheme.isDark,
                        interactionSource = interactionSource,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = CouiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LegadoTheme.composeEngine == ComposeEngine.Mochi -> MochiIconButton(
            onClick = onClick,
            modifier = Modifier
                .size(36.dp)
                .testTag("auth_password_visibility")
                .semantics {
                    contentDescription = description
                    role = Role.Button
                },
            style = MochiButtonStyle.Text,
            size = 36.dp,
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> AppIconButton(
            onClick = onClick,
            modifier = Modifier
                .size(36.dp)
                .testTag("auth_password_visibility"),
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(20.dp),
                tint = LegadoTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AuthPasswordField(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    placeholder: String = stringResource(R.string.novelia_auth_placeholder_password),
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
) {
    AuthPillField(
        value = state.password,
        onValueChange = { onIntent(NoveliaAuthIntent.PasswordChanged(it)) },
        placeholder = placeholder,
        leadingIcon = Icons.Outlined.Lock,
        testTag = "auth_password",
        secure = true,
        passwordVisible = state.passwordVisible,
        onTogglePassword = { onIntent(NoveliaAuthIntent.TogglePasswordVisible) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = if (onImeAction != null) KeyboardActions(onDone = { onImeAction() }) else KeyboardActions.Default,
    )
}

@Composable
private fun AuthOtpRow(
    state: NoveliaAuthUiState,
    onIntent: (NoveliaAuthIntent) -> Unit,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuthPillField(
            value = state.otp,
            onValueChange = { onIntent(NoveliaAuthIntent.OtpChanged(it)) },
            placeholder = stringResource(R.string.novelia_auth_placeholder_otp),
            leadingIcon = Icons.Outlined.Sms,
            modifier = Modifier.weight(1f),
            testTag = "auth_otp",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = imeAction),
            keyboardActions = if (onImeAction != null) KeyboardActions(onDone = { onImeAction() }) else KeyboardActions.Default,
        )
        val otpButtonText = when {
            state.otpCooldownSec > 0 -> stringResource(R.string.novelia_auth_otp_retry, state.otpCooldownSec)
            state.otpSending -> stringResource(R.string.novelia_auth_otp_sending)
            else -> stringResource(R.string.novelia_auth_otp_send)
        }
        AuthTonalPillButton(
            text = otpButtonText,
            onClick = { onIntent(NoveliaAuthIntent.RequestOtp) },
            enabled = !state.otpSending && state.otpCooldownSec == 0 && !state.loading,
            modifier = Modifier
                .height(AuthFieldHeight)
                .widthIn(min = 112.dp),
        )
    }
}

@Composable
private fun AuthPrimaryButton(
    text: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val clickAction: () -> Unit = { if (!loading) onClick() }
    val modifier = Modifier
        .fillMaxWidth()
        .height(AuthFieldHeight)
        .testTag("auth_submit")

    when (LegadoTheme.composeEngine) {
        ComposeEngine.Material, ComposeEngine.Oxygen -> Button(
            onClick = clickAction,
            modifier = modifier,
            enabled = enabled,
            shape = AuthPillShape,
        ) {
            AuthSubmitContent(text = text, loading = loading)
        }
        ComposeEngine.Miuix -> MiuixButton(
            onClick = clickAction,
            modifier = modifier,
            enabled = enabled,
            colors = MiuixButtonDefaults.buttonColorsPrimary(),
        ) {
            AuthSubmitContent(text = text, loading = loading)
        }
        ComposeEngine.Mochi -> MochiButton(
            onClick = clickAction,
            modifier = modifier,
            enabled = enabled,
            style = MochiButtonStyle.Filled,
        ) {
            AuthSubmitContent(text = text, loading = loading)
        }
        ComposeEngine.Coui -> CouiAuthPillButton(
            onClick = clickAction,
            modifier = modifier,
            enabled = enabled,
            primary = true,
        ) {
            AuthSubmitContent(text = text, loading = loading)
        }
    }
}

@Composable
private fun CouiAuthPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = CouiTheme.colorScheme
    val containerColor = if (primary) colors.accent else colors.container
    val borderColor = if (primary) Color.Transparent else colors.outlineVariant
    Box(
        modifier = modifier
            .clip(CouiCapsuleShape)
            .background(containerColor.copy(alpha = if (enabled) 1f else 0.38f))
            .border(
                width = if (primary) 0.dp else 1.dp,
                color = borderColor,
                shape = CouiCapsuleShape,
            )
            .couiButtonFeedback(
                dark = CouiTheme.isDark,
                interactionSource = interactionSource,
                enabled = enabled,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun AuthSubmitContent(text: String, loading: Boolean) {
    AnimatedContent(
        targetState = loading,
        label = "authSubmitContent",
    ) { isLoading ->
        if (isLoading) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuthLoadingIndicator()
                AuthButtonText(stringResource(R.string.novelia_auth_submitting))
            }
        } else {
            AuthButtonText(text)
        }
    }
}

@Composable
private fun AuthLoadingIndicator() {
    val modifier = Modifier
        .size(18.dp)
        .semantics {
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }
    when (LegadoTheme.composeEngine) {
        ComposeEngine.Material, ComposeEngine.Oxygen -> CircularProgressIndicator(
            modifier = modifier,
            strokeWidth = 2.5.dp,
            color = LegadoTheme.colorScheme.onPrimary,
        )
        ComposeEngine.Miuix -> MiuixCircularProgressIndicator(modifier = modifier)
        ComposeEngine.Mochi -> MochiProgressRing(
            progress = null,
            modifier = modifier,
            size = 18.dp,
            strokeWidth = 2.5.dp,
            color = MochiTheme.colorScheme.onPrimary,
        )
        ComposeEngine.Coui -> CouiAuthLoadingIndicator(modifier)
    }
}

@Composable
private fun CouiAuthLoadingIndicator(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "couiAuthLoading")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "couiAuthLoadingRotation",
    )
    val color = CouiTheme.colorScheme.onAccent
    Canvas(modifier) {
        val strokeWidth = 2.5.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        drawArc(
            color = color,
            startAngle = rotation - 90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f,
            ),
            size = Size(diameter, diameter),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun AuthButtonText(text: String, primary: Boolean = true) {
    when (LegadoTheme.composeEngine) {
        ComposeEngine.Miuix -> MiuixText(
            text = text,
            style = LegadoTheme.typography.labelLarge,
        )
        ComposeEngine.Mochi -> MochiText(
            text = text,
            style = LegadoTheme.typography.labelLarge,
        )
        ComposeEngine.Coui -> AppText(
            text = text,
            style = LegadoTheme.typography.labelLarge,
            color = if (primary) {
                CouiTheme.colorScheme.onAccent
            } else {
                CouiTheme.colorScheme.accent
            },
        )
        ComposeEngine.Material, ComposeEngine.Oxygen -> Text(
            text = text,
            style = LegadoTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun AuthTonalPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val taggedModifier = modifier.testTag("auth_request_otp")
    when (LegadoTheme.composeEngine) {
        ComposeEngine.Material, ComposeEngine.Oxygen -> FilledTonalButton(
            onClick = onClick,
            modifier = taggedModifier,
            enabled = enabled,
            shape = AuthPillShape,
        ) {
            AuthButtonText(text = text, primary = false)
        }
        ComposeEngine.Miuix -> MiuixButton(
            onClick = onClick,
            modifier = taggedModifier,
            enabled = enabled,
            colors = MiuixButtonDefaults.buttonColors(),
        ) {
            AuthButtonText(text = text, primary = false)
        }
        ComposeEngine.Mochi -> MochiButton(
            onClick = onClick,
            modifier = taggedModifier,
            enabled = enabled,
            style = MochiButtonStyle.Tonal,
        ) {
            AuthButtonText(text = text, primary = false)
        }
        ComposeEngine.Coui -> CouiAuthPillButton(
            onClick = onClick,
            modifier = taggedModifier,
            enabled = enabled,
            primary = false,
        ) {
            AuthButtonText(text = text, primary = false)
        }
    }
}

@Composable
private fun AuthErrorCard(error: String?) {
    AnimatedVisibility(
        visible = error != null,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(150)),
    ) {
        error?.let { message ->
            when (LegadoTheme.composeEngine) {
                ComposeEngine.Material, ComposeEngine.Miuix, ComposeEngine.Oxygen -> NormalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error"),
                    containerColor = LegadoTheme.colorScheme.surfaceContainer,
                    cornerRadius = 16.dp,
                ) {
                    AuthErrorMessageContent(
                        message = message,
                        iconTint = LegadoTheme.colorScheme.onSurfaceVariant,
                        textColor = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ComposeEngine.Mochi -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error")
                        .background(
                            color = MochiDefaults.groupedContainer(),
                            shape = MochiRoundedRectangle(16.dp),
                        ),
                ) {
                    AuthErrorMessageContent(
                        message = message,
                        iconTint = MochiTheme.colorScheme.onSurfaceVariant,
                        textColor = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ComposeEngine.Coui -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error")
                        .background(
                            color = CouiTheme.colorScheme.container,
                            shape = CouiShape(16.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = CouiTheme.colorScheme.outlineVariant,
                            shape = CouiShape(16.dp),
                        ),
                ) {
                    AuthErrorMessageContent(
                        message = message,
                        iconTint = CouiTheme.colorScheme.onSurfaceVariant,
                        textColor = CouiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthErrorMessageContent(
    message: String,
    iconTint: Color,
    textColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        AppText(
            text = message,
            style = LegadoTheme.typography.bodyMedium,
            color = textColor,
        )
    }
}
