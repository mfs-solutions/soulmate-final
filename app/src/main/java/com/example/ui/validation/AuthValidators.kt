package com.example.ui.validation

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AuthValidators {

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )
    private val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{5,40}$")
    private val DOB_REGEX = Regex("^(\\d{2})/(\\d{2})/(\\d{4})$")

    fun validateName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Full name is required."
            trimmed.length < 2 -> "Name must be at least 2 characters."
            trimmed.length > 60 -> "Name cannot exceed 60 characters."
            else -> null
        }
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address (e.g. name@domain.com)."
            else -> null
        }
    }

    fun validateStrongPassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 8 -> "Password must be at least 8 characters."
            !password.any { it.isUpperCase() } -> "Include at least one uppercase letter."
            !password.any { it.isLowerCase() } -> "Include at least one lowercase letter."
            !password.any { it.isDigit() } -> "Include at least one number."
            else -> null
        }
    }

    fun validateLoginPassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isEmpty() -> "Please confirm your password."
            password != confirmPassword -> "Passwords do not match."
            else -> null
        }
    }

    fun validateOtp(otp: String): String? {
        return when {
            otp.length != 6 || !otp.all { it.isDigit() } -> "Enter the complete 6-digit code."
            else -> null
        }
    }

    fun validateGender(gender: String): String? {
        return if (gender.isBlank()) "Please select a gender option." else null
    }

    fun validateDateOfBirth(dob: String): String? {
        val trimmed = dob.trim()
        if (trimmed.isEmpty()) return "Date of birth is required."
        if (!DOB_REGEX.matches(trimmed)) {
            return "Enter date of birth in DD/MM/YYYY format."
        }
        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
            isLenient = false
        }
        val parsedDate = try {
            formatter.parse(trimmed)
        } catch (_: Exception) {
            null
        } ?: return "Enter a valid calendar date (DD/MM/YYYY)."

        val dobCal = Calendar.getInstance().apply { time = parsedDate }
        val today = Calendar.getInstance()
        if (dobCal.after(today)) {
            return "Date of birth cannot be in the future."
        }

        var age = today.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < dobCal.get(Calendar.DAY_OF_YEAR)) {
            age--
        }
        return when {
            age < 18 -> "You must be at least 18 years old to join Soulmate."
            age > 120 -> "Please enter a valid birth year."
            else -> null
        }
    }

    fun sanitizeUsernameInput(raw: String): String {
        return raw.replace(' ', '_').take(40)
    }

    fun validateUsername(username: String): String? {
        return when {
            username.isEmpty() -> "Username is required."
            username.contains(' ') -> "Spaces are not allowed. Use _ instead."
            username.length < 5 -> "Username must be at least 5 characters."
            username.length > 40 -> "Username cannot exceed 40 characters."
            !USERNAME_REGEX.matches(username) ->
                "Only letters, numbers, and underscores (_) are allowed."
            else -> null
        }
    }

    fun validateIdentifier(identifier: String): String? {
        val trimmed = identifier.trim()
        return when {
            trimmed.isEmpty() -> "Email or username is required."
            trimmed.contains('@') -> validateEmail(trimmed)
            else -> validateUsername(trimmed)
        }
    }

    fun formatDobDigits(input: String): String {
        val digits = input.filter { it.isDigit() }.take(8)
        return buildString {
            digits.forEachIndexed { index, ch ->
                if (index == 2 || index == 4) append('/')
                append(ch)
            }
        }
    }
}
