package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthOverlayState
import com.example.ui.OtpPurpose
import com.example.ui.components.AuthBottomLink
import com.example.ui.components.AuthScreenScaffold
import com.example.ui.components.OtpSixDigitRow
import com.example.ui.components.SoulmatePrimaryButton
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen

@Composable
fun OtpVerificationScreen(
    purpose: OtpPurpose,
    targetEmail: String,
    otp: String,
    otpError: String?,
    secondsRemaining: Int,
    isResendEnabled: Boolean,
    inlineStatusMessage: String?,
    inlineIsError: Boolean,
    overlayState: AuthOverlayState,
    onOtpChange: (String) -> Unit,
    onResendClick: () -> Unit,
    onEditEmailClick: () -> Unit,
    onVerifyClick: () -> Unit,
    onAlreadyHaveAccountClick: (() -> Unit)?,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    val title = when (purpose) {
        OtpPurpose.SIGNUP -> stringResource(id = R.string.otp_signup_title)
        OtpPurpose.FORGOT_PASSWORD -> stringResource(id = R.string.otp_forgot_title)
    }
    val verifyButtonLabel = when (purpose) {
        OtpPurpose.SIGNUP -> stringResource(id = R.string.otp_verify_button)
        OtpPurpose.FORGOT_PASSWORD -> stringResource(id = R.string.otp_verify_account_button)
    }
    val stepLabel = when (purpose) {
        OtpPurpose.SIGNUP -> "STEP 2 OF 4"
        OtpPurpose.FORGOT_PASSWORD -> "VERIFICATION"
    }

    AuthScreenScaffold(
        title = title,
        subtitle = stringResource(id = R.string.otp_subtitle_format, targetEmail),
        stepLabel = stepLabel,
        onBackClick = onBackClick,
        overlayState = overlayState,
        modifier = modifier,
        bottomContent = onAlreadyHaveAccountClick?.let { callback ->
            {
                AuthBottomLink(
                    label = stringResource(id = R.string.action_already_have_account),
                    onClick = callback,
                    testTag = "already_have_account_link",
                )
            }
        },
    ) {
        OtpSixDigitRow(
            otp = otp,
            onOtpChange = onOtpChange,
            isError = otpError != null,
        )

        AnimatedVisibility(visible = otpError != null) {
            Text(
                text = otpError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = CoralRose,
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        AnimatedVisibility(visible = !inlineStatusMessage.isNullOrBlank() && inlineStatusMessage != otpError) {
            val statusColor = if (inlineIsError) CoralRose else EmeraldGreen
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Text(
                    text = inlineStatusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onResendClick,
                enabled = isResendEnabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("resend_otp_link"),
            ) {
                Text(
                    text = if (isResendEnabled) {
                        stringResource(id = R.string.otp_resend_action)
                    } else {
                        stringResource(id = R.string.otp_resend_timer_format, secondsRemaining)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isResendEnabled) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isResendEnabled) {
                        EmeraldGreen
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            TextButton(
                onClick = onEditEmailClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("edit_email_link"),
            ) {
                Text(
                    text = stringResource(id = R.string.otp_edit_email),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        SoulmatePrimaryButton(
            text = verifyButtonLabel,
            onClick = {
                focusManager.clearFocus()
                onVerifyClick()
            },
            trailingIcon = Icons.Rounded.VerifiedUser,
            testTag = if (purpose == OtpPurpose.SIGNUP) {
                "verify_otp_button"
            } else {
                "verify_account_button"
            },
        )
    }
}
