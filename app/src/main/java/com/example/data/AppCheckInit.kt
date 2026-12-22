package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS = "mind_space_appcheck_meta"
private const val META_DEBUG_TOKEN_INJECTED = "debug_token_injected"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private fun installRecaptchaProvider(context: Context): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with auto-refresh enabled.")
    return true
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val metaPrefs = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit required before DebugAppCheckProviderFactory initializes.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(META_DEBUG_TOKEN_INJECTED, true)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                Log.d(TAG, "App Check debug secret configured from Intent.")
            } else if (metaPrefs.getBoolean(META_DEBUG_TOKEN_INJECTED, false)) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                Log.d(TAG, "Reusing previously injected AI Studio App Check debug token.")
            } else {
                Log.i(TAG, "Standalone APK launch detected (no debug token); installing reCAPTCHA App Check.")
                if (!installRecaptchaProvider(context)) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                    Log.w(TAG, "Fell back to DebugAppCheckProviderFactory because reCAPTCHA site key was unavailable.")
                }
            }
        } else {
            installRecaptchaProvider(context)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Forces Firebase App Check to mint a fresh attestation token (recovers cleanly
 * when a long-lived session hits an expired or invalid App Check token).
 */
suspend fun forceRefreshAppCheckToken(): Boolean = suspendCancellableCoroutine { cont ->
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(true)
            .addOnCompleteListener { task ->
                if (cont.isActive) {
                    if (!task.isSuccessful) {
                        Log.w(TAG, "App Check forced refresh failed", task.exception)
                    } else {
                        Log.d(TAG, "App Check token force-refreshed successfully.")
                    }
                    cont.resume(task.isSuccessful)
                }
            }
    } catch (e: Exception) {
        Log.w(TAG, "App Check forced refresh threw exception", e)
        if (cont.isActive) cont.resume(false)
    }
}
