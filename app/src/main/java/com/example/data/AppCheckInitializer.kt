package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            // Priority: explicit intent extra (adb override) > fixed token from the
            // debug source set (registered in the Firebase console) > SDK-generated
            // token (unregistered, will fail server verification).
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                ?: readDebugTokenResource(context)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE,
                )
                // Synchronous commit() is mandatory before DebugAppCheckProviderFactory initializes.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured.")
            } else {
                Log.d(TAG, "DebugAppCheckProviderFactory will generate/load default debug token.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
        } else {
            val siteKey = context.getString(R.string.recaptcha_site_key)
            require(siteKey.isNotBlank()) { "recaptcha_site_key resource string is blank." }
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey),
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Reads the fixed App Check debug token shipped in the debug source set
 * (app/src/debug/res/values/app_check_debug.xml). Returns null in release
 * builds, where that resource does not exist.
 */
private fun readDebugTokenResource(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "appcheck_debug_token",
        "string",
        context.packageName,
    )
    if (resId == 0) return null
    return try {
        context.getString(resId).trim().takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to read appcheck_debug_token resource", e)
        null
    }
}
