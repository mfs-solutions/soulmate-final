package com.example.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthUiState
import com.example.ui.components.AuthBottomLink
import com.example.ui.components.AuthScreenScaffold
import com.example.ui.components.SoulmatePrimaryButton
import com.example.ui.components.SoulmateTextField

@Composable
fun ForgotPasswordScreen(
    uiState: AuthUiState,
    onIdentifierChange: (String) -> Unit,
    onNextClick: () -> Unit,
    onBackToLoginClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    AuthScreenScaffold(
        title = stringResource(id = R.string.forgot_title),
        subtitle = stringResource(id = R.string.forgot_subtitle),
        onBackClick = onBackClick,
        overlayState = uiState.overlay,
        modifier = modifier,
        bottomContent = {
            AuthBottomLink(
                label = stringResource(id = R.string.action_back_to_login),
                onClick = onBackToLoginClick,
                testTag = "back_to_login_link",
            )
        },
    ) {
        SoulmateTextField(
            value = uiState.forgotIdentifier,
            onValueChange = onIdentifierChange,
            label = stringResource(id = R.string.field_identifier_label),
            placeholder = stringResource(id = R.string.field_identifier_placeholder),
            leadingIcon = Icons.Rounded.AlternateEmail,
            errorText = uiState.forgotIdentifierError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onNextClick()
                },
            ),
            testTag = "forgot_identifier_input",
        )

        Spacer(modifier = Modifier.height(28.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_next),
            onClick = {
                focusManager.clearFocus()
                onNextClick()
            },
            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "forgot_next_button",
        )
    }
}
