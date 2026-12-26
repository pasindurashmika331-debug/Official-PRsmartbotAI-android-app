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
private const val TOKEN_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val DEBUG_SECRET_FROM_INTENT_KEY = "smartbot_debug_token_from_intent"
private const val RECAPTCHA_MIGRATED_KEY = "smartbot_appcheck_recaptcha_migrated_v2"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PENDING_PLACEHOLDER_PREFIX = "recaptcha-site-key-pending"

@Volatile
private var installedProviderKey: String? = null

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val targetKey = "debug:$debugToken"
                // Synchronous commit ensures secret is persisted before DebugAppCheckProviderFactory reads it.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .putBoolean(DEBUG_SECRET_FROM_INTENT_KEY, true)
                    .commit()
                if (installedProviderKey != targetKey) {
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance(),
                        true,
                    )
                    installedProviderKey = targetKey
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with intent debug token.")
                }
                return
            }

            // Preserve a previously provisioned emulator debug token across relaunches without extras,
            // while ignoring random auto-generated UUIDs created on standalone real devices.
            val persistedToken = debugPrefs.getString(DEBUG_SECRET_KEY, null)
            val hasProvisionedDebugToken =
                debugPrefs.getBoolean(DEBUG_SECRET_FROM_INTENT_KEY, false) &&
                    !persistedToken.isNullOrEmpty()
            if (hasProvisionedDebugToken) {
                val targetKey = "debug:$persistedToken"
                if (installedProviderKey != targetKey) {
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance(),
                        true,
                    )
                    installedProviderKey = targetKey
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with persisted intent debug token.")
                }
                return
            }
        }

        // Release builds AND sideloaded debug APKs installed directly on real phones (no intent debug token):
        // attest using the provisioned reCAPTCHA Enterprise site key so real devices get valid App Check tokens.
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId != 0) {
            val siteKey = context.getString(resId).trim()
            if (siteKey.isNotEmpty() && !siteKey.startsWith(PENDING_PLACEHOLDER_PREFIX)) {
                val targetKey = "recaptcha:$siteKey"
                if (installedProviderKey != targetKey) {
                    // One-time cleanup of any stale debug secret or cached token from older APK installs/backups.
                    if (!debugPrefs.getBoolean(RECAPTCHA_MIGRATED_KEY, false)) {
                        debugPrefs.edit()
                            .remove(DEBUG_SECRET_KEY)
                            .remove(DEBUG_SECRET_FROM_INTENT_KEY)
                            .putBoolean(RECAPTCHA_MIGRATED_KEY, true)
                            .commit()
                        context.getSharedPreferences(
                            "$TOKEN_STORE_PREFIX$persistenceKey",
                            Context.MODE_PRIVATE
                        ).edit().clear().commit()
                        Log.d(TAG, "Cleared stale cached App Check state during migration to reCAPTCHA.")
                    }
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                        true,
                    )
                    installedProviderKey = targetKey
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with auto-refresh enabled.")
                }
                return
            } else {
                Log.e(TAG, "recaptcha_site_key resource string is blank or pending placeholder.")
            }
        } else {
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }

        if (BuildConfig.DEBUG && installedProviderKey != "debug:fallback") {
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
                true,
            )
            installedProviderKey = "debug:fallback"
            Log.w(TAG, "Fallback: DebugAppCheckProviderFactory installed without intent token.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Directly requests an App Check token so callers receive the real underlying exception
 * (e.g. reCAPTCHA attestation or network failure) instead of Firebase AI Logic's generic
 * "Firebase App Check token is invalid." message produced by dummy error tokens.
 */
suspend fun refreshAppCheckToken(forceRefresh: Boolean): Result<String> =
    suspendCancellableCoroutine { continuation ->
        try {
            val task = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh)
            task.addOnSuccessListener { token ->
                if (continuation.isActive) {
                    val value = token?.token.orEmpty()
                    if (value.isNotBlank()) {
                        continuation.resume(Result.success(value))
                    } else {
                        continuation.resume(
                            Result.failure(IllegalStateException("App Check returned an empty token."))
                        )
                    }
                }
            }
            task.addOnFailureListener { exception ->
                if (continuation.isActive) {
                    Log.e(TAG, "App Check token fetch failed (forceRefresh=$forceRefresh)", exception)
                    continuation.resume(Result.failure(exception))
                }
            }
        } catch (e: Exception) {
            if (continuation.isActive) {
                Log.e(TAG, "App Check token call threw synchronously", e)
                continuation.resume(Result.failure(e))
            }
        }
    }

