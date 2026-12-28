package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Centralizes Google UMP privacy consent and Google Mobile Ads (AdMob) SDK initialization.
 * Ad requests are gated behind [canRequestAds] for Play Store / EEA / UK compliance.
 */
object AdMobManager {
    private const val TAG = "AdMobManager"

    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"

    private val initialized = AtomicBoolean(false)
    private val consentRequested = AtomicBoolean(false)
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val _consentStatusLabel = MutableStateFlow("Checking privacy consent…")
    val consentStatusLabel: StateFlow<String> = _consentStatusLabel.asStateFlow()

    /**
     * Runs Google UMP consent check on app startup, then initializes MobileAds when eligible.
     * Safe in offline field environments and Robolectric unit tests.
     */
    fun requestConsentAndInitialize(activity: Activity) {
        if (!consentRequested.compareAndSet(false, true)) {
            if (_canRequestAds.value) {
                initializeAsync(activity.applicationContext)
            }
            return
        }

        val appContext = activity.applicationContext
        runCatching {
            val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()

            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    if (activity.isFinishing || activity.isDestroyed) {
                        syncConsentFlags(consentInfo, appContext)
                        return@requestConsentInfoUpdate
                    }
                    runCatching {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { loadError ->
                            if (loadError != null) {
                                Log.w(TAG, "UMP form error: ${loadError.message}")
                            }
                            syncConsentFlags(consentInfo, appContext)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "UMP consent form skipped: ${err.message}")
                        syncConsentFlags(consentInfo, appContext)
                    }
                },
                { requestError ->
                    Log.w(TAG, "UMP consent update skipped: ${requestError.message}")
                    syncConsentFlags(consentInfo, appContext)
                }
            )

            // If cached consent already permits ads, start SDK promptly
            if (consentInfo.canRequestAds()) {
                _canRequestAds.value = true
                _consentStatusLabel.value = consentLabelFor(consentInfo)
                initializeAsync(appContext)
            }
        }.onFailure { err ->
            consentRequested.set(false)
            Log.w(TAG, "UMP unavailable in this environment: ${err.message}")
            _canRequestAds.value = false
            _consentStatusLabel.value = "Consent pending (offline / unavailable)"
        }
    }

    private fun syncConsentFlags(consentInfo: ConsentInformation, appContext: Context) {
        val allowed = runCatching { consentInfo.canRequestAds() }.getOrDefault(false)
        _canRequestAds.value = allowed
        _privacyOptionsRequired.value = runCatching {
            consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        }.getOrDefault(false)
        _consentStatusLabel.value = consentLabelFor(consentInfo)
        if (allowed) {
            initializeAsync(appContext)
        }
    }

    private fun consentLabelFor(info: ConsentInformation): String = when (info.consentStatus) {
        ConsentInformation.ConsentStatus.OBTAINED -> "Consent obtained"
        ConsentInformation.ConsentStatus.NOT_REQUIRED -> "Consent not required in region"
        ConsentInformation.ConsentStatus.REQUIRED -> "Consent required"
        else -> if (info.canRequestAds()) "Ready (cached consent)" else "Checking privacy consent…"
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: (String?) -> Unit = {}) {
        if (activity.isFinishing || activity.isDestroyed) {
            onDismissed("Privacy form unavailable right now.")
            return
        }
        runCatching {
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity.applicationContext)
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                syncConsentFlags(consentInfo, activity.applicationContext)
                onDismissed(formError?.message)
            }
        }.onFailure { err ->
            onDismissed(err.message ?: "Privacy form unavailable right now.")
        }
    }

    fun initializeAsync(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        initScope.launch {
            runCatching {
                MobileAds.initialize(appContext) { status ->
                    Log.d(TAG, "MobileAds initialized with ${status.adapterStatusMap.size} adapter(s).")
                }
            }.onFailure { err ->
                initialized.set(false)
                Log.w(TAG, "MobileAds initialization skipped: ${err.message}")
            }
        }
    }

    fun resolveBannerAdUnitId(): String {
        val configured = BuildConfig.ADMOB_BANNER_AD_UNIT_ID.trim()
        return if (configured.isNotEmpty()) configured else TEST_BANNER_AD_UNIT_ID
    }

    fun isUsingTestBannerId(): Boolean = resolveBannerAdUnitId() == TEST_BANNER_AD_UNIT_ID

    fun isUsingTestAppId(): Boolean {
        val appId = BuildConfig.ADMOB_APP_ID.trim()
        return appId.isEmpty() || appId == TEST_APP_ID
    }
}
