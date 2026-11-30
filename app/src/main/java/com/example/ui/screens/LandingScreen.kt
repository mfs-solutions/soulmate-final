package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.SoulmateAtmosphere
import com.example.ui.theme.EmeraldGreen
import kotlinx.coroutines.delay

@Composable
fun LandingScreen(
    onGetStartedClick: () -> Unit,
    onExistingAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showHero by remember { mutableStateOf(false) }
    var showCopy by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHero = true
        delay(120L)
        showCopy = true
        delay(120L)
        showActions = true
    }

    SoulmateAtmosphere(
        modifier = modifier.testTag("landing_screen"),
        showOrbitalRings = true,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            val isWideLayout = maxWidth >= 700.dp
            val isShortViewport = maxHeight < 520.dp

            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp)
                        .padding(horizontal = 40.dp, vertical = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showHero,
                            enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 12 },
                        ) {
                            LandingBrandHero(centered = true)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showCopy,
                            enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 10 },
                        ) {
                            LandingWelcomeCopy(centered = false)
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showActions,
                            enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 8 },
                        ) {
                            LandingActionButtons(
                                onGetStartedClick = onGetStartedClick,
                                onExistingAccountClick = onExistingAccountClick,
                            )
                        }
                    }
                }
            } else if (isShortViewport) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LandingBrandHero(centered = true)
                    Spacer(modifier = Modifier.height(24.dp))
                    LandingWelcomeCopy(centered = true)
                    Spacer(modifier = Modifier.height(28.dp))
                    LandingActionButtons(
                        onGetStartedClick = onGetStartedClick,
                        onExistingAccountClick = onExistingAccountClick,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showHero,
                            enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 12 },
                        ) {
                            LandingBrandHero(centered = true)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showCopy,
                            enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 10 },
                        ) {
                            LandingWelcomeCopy(centered = true)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    AnimatedVisibility(
                        visible = showActions,
                        enter = fadeIn(tween(550, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(550, easing = FastOutSlowInEasing)) { it / 8 },
                    ) {
                        LandingActionButtons(
                            onGetStartedClick = onGetStartedClick,
                            onExistingAccountClick = onExistingAccountClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandingBrandHero(
    centered: Boolean,
) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    Column(
        horizontalAlignment = alignment,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(128.dp)
                .clip(RoundedCornerShape(32.dp))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                        ),
                    ),
                    shape = RoundedCornerShape(32.dp),
                ),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_soulmate_logo),
                contentDescription = stringResource(id = R.string.cd_soulmate_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("landing_logo"),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
private fun LandingWelcomeCopy(
    centered: Boolean,
) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        horizontalAlignment = alignment,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(id = R.string.landing_welcome_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = textAlign,
            modifier = Modifier.testTag("landing_welcome_title"),
        )
    }
}

@Composable
private fun LandingActionButtons(
    onGetStartedClick: () -> Unit,
    onExistingAccountClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Button(
            onClick = onGetStartedClick,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldGreen,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .minimumInteractiveComponentSize()
                .testTag("get_started_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(id = R.string.landing_cta_get_started),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onExistingAccountClick,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .minimumInteractiveComponentSize()
                .testTag("existing_account_button"),
        ) {
            Text(
                text = stringResource(id = R.string.landing_cta_existing_account),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(id = R.string.landing_legal_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
    }
}
