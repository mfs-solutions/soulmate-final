package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthUiState
import com.example.ui.components.AuthBottomLink
import com.example.ui.components.AuthScreenScaffold
import com.example.ui.components.SoulmatePrimaryButton
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignupDetailsScreen(
    uiState: AuthUiState,
    onGenderSelected: (String) -> Unit,
    onDateOfBirthChange: (String) -> Unit,
    onNextClick: () -> Unit,
    onAlreadyHaveAccountClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var genderExpanded by remember { mutableStateOf(false) }

    val genderOptions = listOf(
        stringResource(id = R.string.gender_male),
        stringResource(id = R.string.gender_female),
        stringResource(id = R.string.gender_transmen),
        stringResource(id = R.string.gender_transwomen),
        stringResource(id = R.string.gender_prefer_not_to_say),
    )

    AuthScreenScaffold(
        title = stringResource(id = R.string.details_title),
        subtitle = stringResource(id = R.string.details_subtitle),
        stepLabel = "STEP 3 OF 4",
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
        Column(modifier = Modifier.fillMaxWidth()) {
            ExposedDropdownMenuBox(
                expanded = genderExpanded,
                onExpandedChange = { genderExpanded = !genderExpanded },
            ) {
                OutlinedTextField(
                    value = uiState.gender,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(id = R.string.field_gender_label)) },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.field_gender_placeholder),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Wc,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderExpanded)
                    },
                    isError = uiState.genderError != null,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        errorContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = EmeraldGreen,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        errorBorderColor = CoralRose,
                        focusedLabelColor = EmeraldGreen,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        errorLabelColor = CoralRose,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("gender_dropdown"),
                )

                ExposedDropdownMenu(
                    expanded = genderExpanded,
                    onDismissRequest = { genderExpanded = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                ) {
                    genderOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                onGenderSelected(option)
                                genderExpanded = false
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(visible = uiState.genderError != null) {
                Text(
                    text = uiState.genderError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralRose,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        val dobFieldValue = TextFieldValue(
            text = uiState.dateOfBirth,
            selection = TextRange(uiState.dateOfBirth.length),
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = dobFieldValue,
                onValueChange = { next ->
                    onDateOfBirthChange(next.text)
                },
                label = { Text(stringResource(id = R.string.field_dob_label)) },
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.field_dob_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Cake,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                isError = uiState.dateOfBirthError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        onNextClick()
                    },
                ),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    errorContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = EmeraldGreen,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    errorBorderColor = CoralRose,
                    focusedLabelColor = EmeraldGreen,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    errorLabelColor = CoralRose,
                    cursorColor = EmeraldGreen,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dob_input"),
            )

            AnimatedVisibility(visible = uiState.dateOfBirthError != null) {
                Text(
                    text = uiState.dateOfBirthError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralRose,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                )
            }

            if (uiState.dateOfBirthError == null) {
                Text(
                    text = stringResource(id = R.string.field_dob_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        SoulmatePrimaryButton(
            text = stringResource(id = R.string.action_next),
            onClick = {
                focusManager.clearFocus()
                onNextClick()
            },
            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "details_next_button",
        )
    }
}
