package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.EmeraldGreen

@Composable
fun LoginScreen(
    uiState: AuthUiState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onForgotPasswordClick: () -> Unit,
    onLoginClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    AuthScreenScaffold(
        title = stringResource(id = R.string.login_title),
        subtitle = stringResource(id = R.string.login_subtitle),
        onBackClick = onBackClick,
        overlayState = uiState.overlay,
        modifier = modifier,
        bottomContent = {
            AuthBottomLink(
                label = stringResource(id = R.string.action_create_account),
                onClick = onCreateAccountClick,
                testTag = "create_account_link",
            )
        },
    ) {
        SoulmateTextField(
            value = uiState.loginIdentifier,
            onValueChange = onIdentifierChange,
            label = stringResource(id = R.string.field_identifier_label),
            placeholder = stringResource(id = R.string.field_identifier_placeholder),
            leadingIcon = Icons.Rounded.AlternateEmail,
            errorText = uiState.loginIdentifierError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            testTag = "login_identifier_input",
        )

        Spacer(modifier = Modifier.height(16.dp))

        SoulmateTextField(
            value = uiState.loginPassword,
            onValueChange = onPasswordChange,
            label = stringResource(id = R.string.field_password_label),
            placeholder = stringResource(id = R.string.field_password_placeholder),
            leadingIcon = Icons.Rounded.Lock,
            errorText = uiState.loginPasswordError,
            isPassword = true,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onLoginClick()
                },
            ),
            testTag = "login_password_input",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onForgotPasswordClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("forgot_password_link"),
            ) {
                Text(
                    text = stringResource(id = R.string.action_forgot_password),
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldGreen,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_login),
            onClick = {
                focusManager.clearFocus()
                onLoginClick()
            },
            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "login_button",
        )
    }
}
