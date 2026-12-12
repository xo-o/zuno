package com.zuno.ai.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.ui.components.ZunoOnboardingTopBar
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoDivider
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoTextField
import kotlinx.coroutines.delay
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoLayout

enum class AuthMode(
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int,
    @param:StringRes val primaryLabelRes: Int,
    @param:StringRes val footerPromptRes: Int,
    @param:StringRes val footerActionRes: Int,
) {
    SignIn(
        titleRes = R.string.auth_sign_in_title,
        subtitleRes = R.string.auth_sign_in_subtitle,
        primaryLabelRes = R.string.auth_sign_in_action,
        footerPromptRes = R.string.auth_no_account_prompt,
        footerActionRes = R.string.auth_sign_up_action,
    ),
    SignUp(
        titleRes = R.string.auth_sign_up_title,
        subtitleRes = R.string.auth_sign_up_subtitle,
        primaryLabelRes = R.string.auth_create_account_action,
        footerPromptRes = R.string.auth_has_account_prompt,
        footerActionRes = R.string.auth_sign_in_action,
    ),
}

/** 3 · Sign In and 4 · Sign Up share one layout. */
@Composable
fun AuthScreen(
    mode: AuthMode,
    onBack: () -> Unit,
    onSubmit: (email: String) -> Unit,
    onContinueWithGoogle: () -> Unit,
    onSwitchMode: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
    isGoogleBusy: Boolean = false,
    isCompletingSignIn: Boolean = false,
    linkSentTo: String? = null,
    errorMessage: String? = null,
    onUseDifferentEmail: () -> Unit = {},
) {
    val isSendingLink = isBusy && !isGoogleBusy && !isCompletingSignIn
    val isWorking = isBusy || isCompletingSignIn
    if (linkSentTo != null) {
        MagicLinkSent(
            email = linkSentTo,
            isBusy = isBusy,
            isCompletingSignIn = isCompletingSignIn,
            errorMessage = errorMessage,
            onBack = onUseDifferentEmail,
            onResend = { onSubmit(linkSentTo) },
            onUseDifferentEmail = onUseDifferentEmail,
            modifier = modifier,
        )
        return
    }

    var email by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val signingInLabel = stringResource(R.string.auth_signing_in)

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ZunoOnboardingTopBar(onBack = { if (!isCompletingSignIn) onBack() })
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s32),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                Text(stringResource(mode.titleRes), style = ZunoType.TitleLarge, color = ZunoColors.TextPrimary)
                Text(stringResource(mode.subtitleRes), style = ZunoType.BodySmall, color = ZunoColors.TextSecondary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                ZunoTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = stringResource(R.string.auth_email_label),
                    placeholder = stringResource(R.string.auth_email_placeholder),
                    helper = if (isSendingLink) stringResource(R.string.auth_email_sending_helper) else null,
                    enabled = !isWorking,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (!isWorking && email.isNotBlank()) {
                            focusManager.clearFocus()
                            onSubmit(email.trim())
                        }
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMessage?.let { AuthError(it) }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, bottom = ZunoSpace.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            ZunoButton(
                label = when {
                    isCompletingSignIn && !isGoogleBusy -> signingInLabel
                    isSendingLink -> stringResource(R.string.auth_sending_link)
                    else -> stringResource(mode.primaryLabelRes)
                },
                onClick = {
                    focusManager.clearFocus()
                    onSubmit(email.trim())
                },
                enabled = email.isNotBlank() && !isWorking,
                loading = isSendingLink || (isCompletingSignIn && !isGoogleBusy),
                modifier = Modifier.fillMaxWidth(),
            )
            ZunoDivider(label = stringResource(R.string.auth_divider_or))
            ZunoButton(
                label = if (isCompletingSignIn && isGoogleBusy) signingInLabel else stringResource(R.string.auth_continue_with_google),
                onClick = onContinueWithGoogle,
                variant = ZunoButtonVariant.Secondary,
                enabled = !isWorking,
                loading = isGoogleBusy || (isCompletingSignIn && isGoogleBusy),
                leadingIcon = R.drawable.zuno_ic_google,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(ZunoSpace.s4))
            Row(
                modifier = Modifier.alpha(if (isWorking) 0.4f else 1f),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(mode.footerPromptRes), style = ZunoType.CaptionRegular, color = ZunoColors.TextTertiary)
                Text(
                    stringResource(mode.footerActionRes),
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextPrimary,
                    modifier = Modifier.clickable(enabled = !isWorking, role = Role.Button, onClick = onSwitchMode),
                )
            }
        }
    }
}

private const val RESEND_COOLDOWN_SECONDS = 30

/** 4c · Check Your Email — the link can be opened on this phone or any browser; this screen polls. */
@Composable
private fun MagicLinkSent(
    email: String,
    isBusy: Boolean,
    isCompletingSignIn: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onResend: () -> Unit,
    onUseDifferentEmail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isWorking = isBusy || isCompletingSignIn
    val signingInLabel = stringResource(R.string.auth_signing_in)
    var cooldown by rememberSaveable(email) { mutableIntStateOf(RESEND_COOLDOWN_SECONDS) }
    LaunchedEffect(email, cooldown > 0) {
        while (cooldown > 0) {
            delay(1_000)
            cooldown--
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ZunoOnboardingTopBar(onBack = { if (!isWorking) onBack() })
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = ZunoSpace.s32),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .zunoGlassElevated(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ZunoIcon(R.drawable.ic_mail, 32.dp)
            }
            Spacer(Modifier.height(ZunoSpace.s24))
            Text(stringResource(R.string.auth_check_email_title), style = ZunoType.TitleLarge, color = ZunoColors.TextPrimary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(ZunoSpace.s8))
            Text(stringResource(R.string.auth_magic_link_sent_prefix), style = ZunoType.BodySmall, color = ZunoColors.TextSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(ZunoSpace.s8))
            Text(email, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(ZunoSpace.s12))
            Text(
                stringResource(R.string.auth_magic_link_expires_note),
                style = ZunoType.CaptionRegular,
                color = ZunoColors.TextTertiary,
                textAlign = TextAlign.Center,
            )
            errorMessage?.let {
                Spacer(Modifier.height(ZunoSpace.s12))
                AuthError(it)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, bottom = ZunoSpace.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            ZunoButton(
                label = if (isCompletingSignIn) signingInLabel else stringResource(R.string.auth_open_email_app),
                onClick = { openEmailApp(context) },
                enabled = !isWorking,
                loading = isCompletingSignIn,
                modifier = Modifier.fillMaxWidth(),
            )
            ZunoButton(
                label = if (cooldown > 0) stringResource(R.string.auth_resend_link_countdown, cooldown) else stringResource(R.string.auth_resend_link),
                onClick = {
                    onResend()
                    cooldown = RESEND_COOLDOWN_SECONDS
                },
                variant = ZunoButtonVariant.Ghost,
                enabled = cooldown == 0 && !isWorking,
                loading = isBusy && !isCompletingSignIn,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.alpha(if (isWorking) 0.4f else 1f),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.auth_wrong_email_prompt), style = ZunoType.CaptionRegular, color = ZunoColors.TextTertiary)
                Text(
                    stringResource(R.string.auth_use_different_email),
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextPrimary,
                    modifier = Modifier.clickable(enabled = !isWorking, role = Role.Button, onClick = onUseDifferentEmail),
                )
            }
        }
    }
}

private fun openEmailApp(context: Context) {
    val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.auth_no_email_app_toast), Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun AuthError(message: String) {
    Text(message, style = ZunoType.CaptionRegular, color = ZunoColors.TextSecondary)
}
