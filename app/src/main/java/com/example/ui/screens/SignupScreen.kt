package com.example.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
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
fun SignupScreen(
    uiState: AuthUiState,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onNextClick: () -> Unit,
    onAlreadyHaveAccountClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    AuthScreenScaffold(
        title = stringResource(id = R.string.signup_title),
        subtitle = stringResource(id = R.string.signup_subtitle),
        stepLabel = "STEP 1 OF 4",
        onBackClick = onBackClick,
        overlayState = uiState.overlay,
        modifier = modifier,
        bottomContent = {
            AuthBottomLink(
                label = stringResource(id = R.string.action_already_have_account),
                onClick = onAlreadyHaveAccountClick,
                testTag = "already_have_account_link",
            )
        },
    ) {
        SoulmateTextField(
            value = uiState.name,
            onValueChange = onNameChange,
            label = stringResource(id = R.string.field_name_label),
            placeholder = stringResource(id = R.string.field_name_placeholder),
            leadingIcon = Icons.Rounded.Person,
            errorText = uiState.nameError,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
            maxLength = 60,
            testTag = "signup_name_input",
        )

        Spacer(modifier = Modifier.height(16.dp))

        SoulmateTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = stringResource(id = R.string.field_email_label),
            placeholder = stringResource(id = R.string.field_email_placeholder),
            leadingIcon = Icons.Rounded.Email,
            errorText = uiState.emailError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            testTag = "signup_email_input",
        )

        Spacer(modifier = Modifier.height(16.dp))

        SoulmateTextField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = stringResource(id = R.string.field_password_label),
            placeholder = stringResource(id = R.string.field_password_placeholder),
            leadingIcon = Icons.Rounded.Lock,
            errorText = uiState.passwordError,
            helperText = stringResource(id = R.string.field_password_hint),
            isPassword = true,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onNextClick()
                },
            ),
            testTag = "signup_password_input",
        )

        Spacer(modifier = Modifier.height(28.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_next),
            onClick = {
                focusManager.clearFocus()
                onNextClick()
            },
            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "signup_next_button",
        )
    }
}
