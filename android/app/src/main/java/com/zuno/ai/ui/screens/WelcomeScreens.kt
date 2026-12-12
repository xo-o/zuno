package com.zuno.ai.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.AppLanguage
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoLogoMark
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import kotlinx.coroutines.delay

/** 1 · Splash — centered 64dp mark. */
@Composable
fun SplashScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(durationMillis = 500))
        delay(900)
        currentOnFinished()
    }
    Box(
        modifier = modifier.fillMaxSize().zunoCanvasBackground(),
        contentAlignment = Alignment.Center,
    ) {
        ZunoLogoMark(64.dp, Modifier.graphicsLayer { this.alpha = alpha.value })
    }
}

/** 2 · Onboarding — brand + top-right language pill + Get started. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onGetStarted: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    appLanguage: AppLanguage = AppLanguage.English,
    onSelectAppLanguage: ((AppLanguage) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showLanguagePicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = zunoLayout.topBarPillEndPadding),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onSelectAppLanguage != null) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .zunoGlassSubtle(CircleShape)
                        .clickable(role = Role.Button) { showLanguagePicker = true }
                        .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZunoIcon(
                        icon = R.drawable.zuno_ic_t_globe,
                        size = 16.dp,
                        tint = ZunoColors.TextSecondary,
                    )
                    Text(
                        text = appLanguage.shortCode,
                        style = ZunoType.FootnoteStrong,
                        color = ZunoColors.TextPrimary,
                    )
                    ZunoIcon(
                        icon = R.drawable.zuno_ic_t_chevron_down,
                        size = 14.dp,
                        tint = ZunoColors.TextTertiary,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = ZunoSpace.s40),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ZunoLogoMark(56.dp)
            Spacer(Modifier.height(ZunoSpace.s16))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            ) {
                Text(stringResource(R.string.app_name), style = ZunoType.Wordmark, color = ZunoColors.TextPrimary)
                Text(
                    stringResource(R.string.welcome_tagline),
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, bottom = ZunoSpace.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            ZunoButton(label = stringResource(R.string.welcome_get_started), onClick = onGetStarted, modifier = Modifier.fillMaxWidth())
            LegalText(onOpenTerms, onOpenPrivacy)
        }
    }

    if (showLanguagePicker && onSelectAppLanguage != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var query by remember { mutableStateOf("") }
        val filtered = remember(query, appLanguage) {
            AppLanguage.entries.filter { it.matches(query, appLanguage) }
        }
        ModalBottomSheet(
            onDismissRequest = { showLanguagePicker = false },
            sheetState = sheetState,
            containerColor = ZunoColors.BgElevated,
            contentColor = ZunoColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = zunoLayout.screenPaddingH)
                    .padding(bottom = ZunoSpace.s24),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
            ) {
                Text(
                    text = stringResource(R.string.settings_app_language),
                    style = ZunoType.TitleMedium,
                    color = ZunoColors.TextPrimary,
                )
                OnboardingLanguageSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.onboarding_search_languages, AppLanguage.entries.size),
                )
                val listShape = RoundedCornerShape(ZunoRadius.xxxxl)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .zunoGlassSubtle(listShape),
                ) {
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(ZunoSpace.s24),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_no_languages_match, query.trim()),
                                style = ZunoType.BodySmall,
                                color = ZunoColors.TextTertiary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            itemsIndexed(filtered, key = { _, item -> item.code }) { index, language ->
                                val isSelected = language == appLanguage
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isSelected) ZunoColors.SurfaceDefault else Color.Transparent)
                                        .clickable(role = Role.RadioButton) {
                                            onSelectAppLanguage(language)
                                            showLanguagePicker = false
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s10),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
                                        ) {
                                            Text(
                                                text = language.nativeLabel,
                                                style = ZunoType.BodyMediumStrong,
                                                color = ZunoColors.TextPrimary,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = language.subtitleRes?.let { stringResource(it) }
                                                    ?: language.displayName(appLanguage),
                                                style = ZunoType.CaptionRegular,
                                                color = ZunoColors.TextTertiary,
                                                maxLines = 1,
                                            )
                                        }
                                        if (isSelected) {
                                            ZunoIcon(
                                                icon = R.drawable.zuno_ic_check,
                                                size = 18.dp,
                                                tint = ZunoColors.TextPrimary,
                                            )
                                        }
                                    }
                                    if (index < filtered.lastIndex) {
                                        ZunoGlassHairline()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalText(onOpenTerms: () -> Unit, onOpenPrivacy: () -> Unit) {
    val linkStyle = TextLinkStyles(
        style = SpanStyle(fontWeight = FontWeight.Medium, color = ZunoColors.TextSecondary)
    )
    val termsLabel = stringResource(R.string.welcome_legal_terms)
    val privacyLabel = stringResource(R.string.about_privacy)
    val fullText = stringResource(R.string.welcome_legal_agreement, termsLabel, privacyLabel)
    val text = buildAnnotatedString {
        append(fullText)
        val termsStart = fullText.indexOf(termsLabel)
        if (termsStart >= 0) {
            addLink(LinkAnnotation.Clickable("terms", linkStyle) { onOpenTerms() }, termsStart, termsStart + termsLabel.length)
        }
        val privacyStart = fullText.indexOf(privacyLabel)
        if (privacyStart >= 0) {
            addLink(LinkAnnotation.Clickable("privacy", linkStyle) { onOpenPrivacy() }, privacyStart, privacyStart + privacyLabel.length)
        }
    }
    Text(
        text = text,
        style = ZunoType.FootnoteRegular,
        color = ZunoColors.TextTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
