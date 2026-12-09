package com.example.vamospues.data

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VamosPuesWiringTest {
    @Test
    fun debugExponeEntradaDeCredencialYComparteUnaSesionRemota() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val launcher = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        val actividades = context.packageManager.queryIntentActivities(launcher, 0)
        assertTrue(actividades.any { it.activityInfo.name == "com.example.vamospues.VamosPuesCredentialActivity" })

        val dependencias = VamosPuesDependencias.obtener(context)
        assertTrue(dependencias.lobbyRepository is RemoteLobbyRepository)
        assertTrue(dependencias.identidadesDePrueba is IdentidadPruebaRemota)
        assertSame(dependencias.identidadesDePrueba, dependencias.identidadLocal)
        assertNull(dependencias.identidadLocal.obtenerUsuarioActual())
    }
}
