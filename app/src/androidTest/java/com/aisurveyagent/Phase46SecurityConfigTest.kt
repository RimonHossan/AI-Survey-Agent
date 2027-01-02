package com.aisurveyagent

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase46SecurityConfigTest {

    @Test
    fun rm11_cleartextTrafficIsDisabledByNetworkSecurityConfig() {
        val policy = NetworkSecurityPolicy.getInstance()
        assertFalse(
            "Cleartext HTTP traffic must be disabled globally",
            policy.isCleartextTrafficPermitted
        )
    }

    @Test
    fun rm11_backupIsDisabledAndServicesAreNotExported() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val pkgInfo = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_SERVICES or PackageManager.GET_ACTIVITIES
        )

        val appFlags = pkgInfo.applicationInfo?.flags ?: 0
        assertFalse(
            "FLAG_ALLOW_BACKUP must be disabled",
            (appFlags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        )

        val services = pkgInfo.services.orEmpty()
        assertTrue("Expected declared services in manifest", services.size >= 3)
        services.forEach { service ->
            assertFalse(
                "Service ${service.name} must not be exported",
                service.exported
            )
        }
    }
}
