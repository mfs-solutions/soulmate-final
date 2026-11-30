package com.example.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthUiState
import com.example.ui.components.AuthBottomLink
import com.example.ui.components.AuthScreenScaffold
import com.example.ui.components.SoulmatePrimaryButton
import com.example.ui.components.SoulmateTextField

@Composable
fun NewPasswordScreen(
    uiState: AuthUiState,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onResetPasswordClick: () -> Unit,
    onBackToLoginClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    AuthScreenScaffold(
        title = stringResource(id = R.string.new_password_title),
        subtitle = stringResource(id = R.string.new_password_subtitle),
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
            value = uiState.newPassword,
            onValueChange = onNewPasswordChange,
            label = stringResource(id = R.string.field_new_password_label),
            placeholder = stringResource(id = R.string.field_password_placeholder),
            leadingIcon = Icons.Rounded.Lock,
            errorText = uiState.newPasswordError,
            helperText = stringResource(id = R.string.field_password_hint),
            isPassword = true,
            imeAction = ImeAction.Next,
            testTag = "new_password_input",
        )

        Spacer(modifier = Modifier.height(16.dp))

        SoulmateTextField(
            value = uiState.confirmNewPassword,
            onValueChange = onConfirmPasswordChange,
            label = stringResource(id = R.string.field_confirm_password_label),
            placeholder = stringResource(id = R.string.field_password_placeholder),
            leadingIcon = Icons.Rounded.Lock,
            errorText = uiState.confirmNewPasswordError,
            isPassword = true,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onResetPasswordClick()
                },
            ),
            testTag = "confirm_new_password_input",
        )

        Spacer(modifier = Modifier.height(28.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_reset_password),
            onClick = {
                focusManager.clearFocus()
                onResetPasswordClick()
            },
            trailingIcon = Icons.Rounded.CheckCircle,
            testTag = "reset_password_button",
        )
    }
}
