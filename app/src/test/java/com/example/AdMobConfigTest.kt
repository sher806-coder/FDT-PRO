package com.example

import com.example.ads.AdMobManager
import org.junit.Assert.assertTrue
import org.junit.Test

class AdMobConfigTest {

    @Test
    fun buildConfig_exposesValidAdMobDefaults() {
        val appId = BuildConfig.ADMOB_APP_ID
        val bannerId = AdMobManager.resolveBannerAdUnitId()

        assertTrue("ADMOB_APP_ID must follow ca-app-pub-...~... format", appId.startsWith("ca-app-pub-") && appId.contains("~"))
        assertTrue("ADMOB_BANNER_AD_UNIT_ID must follow ca-app-pub-.../... format", bannerId.startsWith("ca-app-pub-") && bannerId.contains("/"))
    }
}
