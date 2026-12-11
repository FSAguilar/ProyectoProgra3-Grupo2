package com.upb.vamospues.data

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.upb.vamospues.Config
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VamosPuesWiringTest {
    @Test
    fun launcherSoloExponeLaAppYElModoRealUsaElCoordinador() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
        val actividades = context.packageManager.queryIntentActivities(launcher, 0)
        assertFalse(actividades.any { it.activityInfo.name == "com.upb.vamospues.VamosPuesCredentialActivity" })

        val dependencias = VamosPuesDependencias.obtener(context)
        if (!Config.MODO_DEMO) {
            assertTrue(dependencias.lobbyRepository is RemoteLobbyRepository)
            assertSame(dependencias.sesionRepository, dependencias.identidadLocal)
        }
    }
}
