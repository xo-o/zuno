package com.zuno.ai.ui.screens

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButton
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoLogoMark
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout

/**
 * `11 · Paywall` (`2365:8836` Paywall · 1 · Plans).
 */
@Composable
fun PaywallScreen(
    onClose: () -> Unit,
    onStartTrial: (yearly: Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRestorePurchases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var yearlySelected by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = zunoLayout.topBarPaddingH),
            contentAlignment = Alignment.CenterStart,
        ) {
            ZunoIconButton(
                icon = R.drawable.zuno_ic_t_x,
                onClick = onClose,
                size = ZunoIconButtonSize.Large,
                tint = ZunoColors.IconPrimary,
                contentDescription = stringResource(R.string.paywall_close_cd),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = zunoLayout.screenPaddingH),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s20),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10)) {
                ZunoLogoMark(52.dp)
                Spacer(Modifier.height(ZunoSpace.s2))
                Text(
                    text = stringResource(R.string.home_explore_upgrade_action),
                    style = ZunoType.Display,
                    color = ZunoColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.paywall_subtitle),
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14)) {
                PaywallFeatureRow(
                    icon = R.drawable.zuno_ic_t_audio_lines,
                    title = stringResource(R.string.paywall_feature_calls_title),
                    subtitle = stringResource(R.string.paywall_feature_calls_sub),
                )
                PaywallFeatureRow(
                    icon = R.drawable.zuno_ic_book_open,
                    title = stringResource(R.string.paywall_welcome_perk_2_title),
                    subtitle = stringResource(R.string.paywall_feature_courses_sub),
                )
                PaywallFeatureRow(
                    icon = R.drawable.zuno_ic_camera,
                    title = stringResource(R.string.paywall_welcome_perk_3_title),
                    subtitle = stringResource(R.string.paywall_feature_media_sub),
                )
                PaywallFeatureRow(
                    icon = R.drawable.zuno_ic_trending_up,
                    title = stringResource(R.string.paywall_feature_feedback_title),
                    subtitle = stringResource(R.string.paywall_feature_feedback_sub),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ZunoSpace.s8),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zunoGlassSubtle(
                            RoundedCornerShape(ZunoRadius.xl),
                            borderBrush = SolidColor(ZunoColors.BorderDefault),
                        ),
                ) {
                    PaywallPlanRow(
                        icon = R.drawable.zuno_ic_t_calendar,
                        title = stringResource(R.string.paywall_plan_yearly_title),
                        subtitle = stringResource(R.string.paywall_plan_yearly_sub),
                        selected = yearlySelected,
                        onClick = { yearlySelected = true },
                    )
                    ZunoGlassHairline()
                    PaywallPlanRow(
                        icon = R.drawable.zuno_ic_t_repeat,
                        title = stringResource(R.string.paywall_plan_monthly_title),
                        subtitle = stringResource(R.string.paywall_plan_monthly_sub),
                        selected = !yearlySelected,
                        onClick = { yearlySelected = false },
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-14).dp, y = (-11).dp)
                        .clip(CircleShape)
                        .background(ZunoColors.SurfaceInverse)
                        .padding(horizontal = ZunoSpace.s10, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.paywall_save_badge),
                        style = ZunoType.FootnoteStrong,
                        color = ZunoColors.TextOnInverse,
                    )
                }
            }
            Spacer(Modifier.height(ZunoSpace.s4))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s10, bottom = ZunoSpace.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        ) {
            ZunoButton(
                label = stringResource(
                    if (yearlySelected) R.string.paywall_cta_start_trial else R.string.paywall_cta_continue_monthly,
                ),
                onClick = { onStartTrial(yearlySelected) },
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(
                    if (yearlySelected) R.string.paywall_legal_yearly else R.string.paywall_legal_monthly,
                ),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s20),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.welcome_legal_terms),
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextSecondary,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenTerms),
                )
                Text(
                    text = stringResource(R.string.about_privacy),
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextSecondary,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenPrivacy),
                )
                Text(
                    text = stringResource(R.string.settings_acc_restore_purchases),
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextSecondary,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onRestorePurchases),
                )
            }
        }
    }
}

@Composable
private fun PaywallFeatureRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .zunoGlassSubtle(
                    RoundedCornerShape(ZunoRadius.md),
                    borderBrush = null,
                    fillColor = ZunoColors.SurfaceDefault,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(icon, 18.dp, tint = ZunoColors.IconPrimary)
        }
        Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Text(title, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
            Text(subtitle, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
        }
    }
}

@Composable
private fun PaywallPlanRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s14),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (selected) Modifier.zunoGlassElevated(CircleShape, fillColor = ZunoColors.SurfaceStrong, borderBrush = null)
                    else Modifier.zunoGlassSubtle(CircleShape, fillColor = ZunoColors.SurfaceDefault, borderBrush = null),
                ),
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(icon, 16.dp, tint = ZunoColors.IconSecondary)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
        ) {
            Text(title, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
            Text(subtitle, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
        }
        if (selected) {
            ZunoIcon(R.drawable.zuno_ic_t_check, 18.dp, tint = ZunoColors.IconPrimary)
        }
    }
}

/**
 * `11 · Paywall · 2 · Welcome to Pro` (`2365:8964`).
 */
@Composable
fun WelcomeToProScreen(
    onStartPractising: () -> Unit,
    onManageSubscription: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = zunoLayout.screenPaddingH),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s20),
        ) {
            Box(
                modifier = Modifier.size(60.dp).zunoGlassSubtle(
                    CircleShape,
                    fillColor = ZunoColors.SurfaceDefault,
                    borderBrush = SolidColor(ZunoColors.BorderDefault),
                ),
                contentAlignment = Alignment.Center,
            ) {
                ZunoIcon(R.drawable.zuno_ic_t_sparkles, 24.dp, tint = ZunoColors.IconPrimary)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            ) {
                Text(
                    text = stringResource(R.string.paywall_welcome_title),
                    style = ZunoType.TitleLarge,
                    color = ZunoColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.paywall_welcome_body),
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxl))
                    .padding(ZunoSpace.s16),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
            ) {
                WelcomePerkRow(
                    title = stringResource(R.string.paywall_welcome_perk_1_title),
                    subtitle = stringResource(R.string.paywall_welcome_perk_1_sub),
                )
                WelcomePerkRow(
                    title = stringResource(R.string.paywall_welcome_perk_2_title),
                    subtitle = stringResource(R.string.paywall_welcome_perk_2_sub),
                )
                WelcomePerkRow(
                    title = stringResource(R.string.paywall_welcome_perk_3_title),
                    subtitle = stringResource(R.string.paywall_welcome_perk_3_sub),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = ZunoSpace.s16),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
        ) {
            ZunoButton(
                label = stringResource(R.string.paywall_welcome_start_btn),
                onClick = onStartPractising,
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
            ZunoButton(
                label = stringResource(R.string.paywall_welcome_manage_btn),
                onClick = onManageSubscription,
                variant = ZunoButtonVariant.Ghost,
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WelcomePerkRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp).zunoGlassSubtle(
                CircleShape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = null,
            ),
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(R.drawable.zuno_ic_t_check, 15.dp, tint = ZunoColors.IconSuccess)
        }
        Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Text(title, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
            Text(subtitle, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
        }
    }
}
