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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
fun UsernameScreen(
    uiState: AuthUiState,
    onUsernameChange: (String) -> Unit,
    onNextClick: () -> Unit,
    onAlreadyHaveAccountClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    AuthScreenScaffold(
        title = stringResource(id = R.string.username_title),
        subtitle = stringResource(id = R.string.username_subtitle),
        stepLabel = "STEP 4 OF 4",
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
            value = uiState.username,
            onValueChange = onUsernameChange,
            label = stringResource(id = R.string.field_username_label),
            placeholder = stringResource(id = R.string.field_username_placeholder),
            leadingIcon = Icons.Rounded.AlternateEmail,
            errorText = uiState.usernameError,
            helperText = stringResource(id = R.string.field_username_hint),
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
            maxLength = 40,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onNextClick()
                },
            ),
            testTag = "username_input",
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "${uiState.username.length} / 40",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_next),
            onClick = {
                focusManager.clearFocus()
                onNextClick()
            },
            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "username_next_button",
        )
    }
}
