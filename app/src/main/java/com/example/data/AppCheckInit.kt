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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS = "mind_space_appcheck_meta"
private const val META_DEBUG_TOKEN_INJECTED = "debug_token_injected"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val REFRESH_TIMEOUT_MS = 12_000L

@Volatile
private var activeProviderLabel: String = "Uninitialized"

data class AppCheckStatus(
    val ok: Boolean,
    val provider: String,
    val message: String,
    val tokenLength: Int = 0
)

private fun readRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    val key = context.getString(resId).trim()
    return key.takeIf { it.isNotBlank() && it != "recaptcha-site-key-pending-publish" }
}

private fun installRecaptchaProvider(context: Context): Boolean {
    val siteKey = readRecaptchaSiteKey(context)
    if (siteKey == null) {
        Log.e(TAG, "recaptcha_site_key missing, blank, or pending publish.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
    activeProviderLabel = "reCAPTCHA Enterprise"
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
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit required before DebugAppCheckProviderFactory initializes.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(META_DEBUG_TOKEN_INJECTED, true)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                activeProviderLabel = "Debug Token (Injected)"
                Log.d(TAG, "App Check debug secret configured from Intent.")
            } else {
                val hasSavedSecret = !debugPrefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
                val flaggedInjected = metaPrefs.getBoolean(META_DEBUG_TOKEN_INJECTED, false)
                if (flaggedInjected && hasSavedSecret) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                    activeProviderLabel = "Debug Token (Cached)"
                    Log.d(TAG, "Reusing previously injected AI Studio App Check debug token.")
                } else {
                    if (flaggedInjected && !hasSavedSecret) {
                        // Clear stale flag restored from backup/reinstall so we don't send an unregistered random secret.
                        metaPrefs.edit().putBoolean(META_DEBUG_TOKEN_INJECTED, false).commit()
                        Log.w(TAG, "Cleared stale debug_token_injected flag (secret missing).")
                    }
                    Log.i(TAG, "Standalone APK launch detected; installing reCAPTCHA App Check.")
                    if (!installRecaptchaProvider(context)) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        FirebaseAppCheck.getInstance().setTokenAutoRefreshEnabled(true)
                        activeProviderLabel = "Debug Fallback (No Site Key)"
                        Log.w(TAG, "Fell back to DebugAppCheckProviderFactory because reCAPTCHA site key was unavailable.")
                    }
                }
            }
        } else {
            if (!installRecaptchaProvider(context)) {
                activeProviderLabel = "Missing reCAPTCHA Key"
            }
        }
    } catch (e: Exception) {
        activeProviderLabel = "Init Error"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Non-blocking warm-up so reCAPTCHA Enterprise starts minting a valid attestation token
 * right on launch instead of racing the user's first message.
 */
fun prewarmAppCheckToken() {
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "App Check token pre-warmed successfully ($activeProviderLabel).")
                } else {
                    Log.w(TAG, "App Check pre-warm failed ($activeProviderLabel)", task.exception)
                }
            }
    } catch (e: Exception) {
        Log.w(TAG, "App Check pre-warm skipped", e)
    }
}

/**
 * Forces Firebase App Check to mint a fresh attestation token with a bounded timeout.
 */
suspend fun forceRefreshAppCheckTokenDetailed(): AppCheckStatus {
    val result = withTimeoutOrNull(REFRESH_TIMEOUT_MS) {
        suspendCancellableCoroutine<AppCheckStatus> { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(true)
                    .addOnCompleteListener { task ->
                        if (cont.isActive) {
                            if (task.isSuccessful) {
                                val tokenLen = task.result?.token?.length ?: 0
                                Log.d(TAG, "App Check token force-refreshed (len=$tokenLen, provider=$activeProviderLabel).")
                                cont.resume(
                                    AppCheckStatus(
                                        ok = tokenLen > 0,
                                        provider = activeProviderLabel,
                                        message = if (tokenLen > 0) "Valid token minted" else "Empty token returned",
                                        tokenLength = tokenLen
                                    )
                                )
                            } else {
                                val err = task.exception?.localizedMessage ?: "Attestation rejected"
                                Log.w(TAG, "App Check forced refresh failed: $err", task.exception)
                                cont.resume(
                                    AppCheckStatus(
                                        ok = false,
                                        provider = activeProviderLabel,
                                        message = err
                                    )
                                )
                            }
                        }
                    }
            } catch (e: Exception) {
                Log.w(TAG, "App Check forced refresh threw exception", e)
                if (cont.isActive) {
                    cont.resume(
                        AppCheckStatus(
                            ok = false,
                            provider = activeProviderLabel,
                            message = e.localizedMessage ?: "App Check error"
                        )
                    )
                }
            }
        }
    }
    return result ?: AppCheckStatus(
        ok = false,
        provider = activeProviderLabel,
        message = "Token refresh timed out after 12s. Check internet & Automatic Date/Time."
    )
}

suspend fun forceRefreshAppCheckToken(): Boolean = forceRefreshAppCheckTokenDetailed().ok

fun getCurrentAppCheckProvider(): String = activeProviderLabel
