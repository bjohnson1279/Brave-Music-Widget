package com.bravemusicwidget

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CarMediaServiceTest {
    private val app = RuntimeEnvironment.getApplication()

    @Suppress("DEPRECATION")
    private fun trusted(name: String, system: Boolean, callerUid: Int = 20_001): Boolean {
        shadowOf(app.packageManager).installPackage(
            PackageInfo().apply {
                packageName = name
                signatures = arrayOf(Signature("abcd"))
                applicationInfo = ApplicationInfo().apply {
                    packageName = name
                    uid = 20_001
                    flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0
                }
            },
        )
        shadowOf(app.packageManager).setPackagesForUid(20_001, name)
        shadowOf(app.packageManager).setPackagesForUid(20_002, "com.example.other")
        return CarMediaService.isTrusted(app, name, callerUid)
    }

    private val auto = "com.google.android.projection.gearhead"

    @Test fun `Android Auto may connect`() = assertEquals(true, trusted(auto, system = true))
    @Test fun `an app using Android Auto's name may not`() = assertEquals(false, trusted(auto, system = false))
    @Test fun `a caller lying about its name may not`() = assertEquals(false, trusted(auto, system = true, callerUid = 20_002))
    @Test fun `other apps may not, even preinstalled ones`() = assertEquals(false, trusted("com.example.player", system = true))
}
