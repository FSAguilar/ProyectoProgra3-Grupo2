package com.example.vamospues.data.local.location

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocationDatabaseMigrationTest {
    @Test
    fun migrarDeUnoADosConservaIdsMetadataYAtribucion() {
        val instrumentacion = InstrumentationRegistry.getInstrumentation()
        val contexto = instrumentacion.targetContext
        val archivo = "location-migration-test.db"
        val schemaPath = "${LocationDatabase::class.java.canonicalName}/1.json"
        val esquemaV1 = instrumentacion.context.assets.open(schemaPath)
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }

        contexto.deleteDatabase(archivo)
        try {
            contexto.openOrCreateDatabase(archivo, Context.MODE_PRIVATE, null).use { db ->
                val tablas = esquemaV1.getJSONArray("entities")
                for (i in 0 until tablas.length()) {
                    val tabla = tablas.getJSONObject(i)
                    val nombre = tabla.getString("tableName")
                    db.execSQL(tabla.getString("createSql").replace("\${TABLE_NAME}", nombre))
                    val indices = tabla.getJSONArray("indices")
                    for (j in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", nombre))
                    }
                }
                val preparacion = esquemaV1.getJSONArray("setupQueries")
                for (i in 0 until preparacion.length()) {
                    db.execSQL(preparacion.getString(i))
                }
                db.execSQL(
                    """
                    INSERT INTO location_cache
                        (queryKey, placeId, formatted, latitude, longitude, position, cachedAt, attribution)
                    VALUES ('consulta', 'id-original', 'Plaza Murillo', -16.4956, -68.1336, 0, 10, '© OpenStreetMap contributors')
                    """.trimIndent(),
                )
                db.execSQL("INSERT INTO location_cache_state VALUES ('consulta', 10, 1), ('vacia', 20, 1)")
                db.version = 1
            }

            val base = Room.databaseBuilder(contexto, LocationDatabase::class.java, archivo)
                .addMigrations(LocationDatabase.MIGRATION_1_2)
                .build()
            try {
                val db = base.openHelper.writableDatabase
                assertEquals(2, db.version)
                db.query("SELECT placeId, providerPlaceId, attribution FROM location_cache").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("id-original", cursor.getString(0))
                    assertEquals("id-original", cursor.getString(1))
                    assertEquals("© OpenStreetMap contributors", cursor.getString(2))
                }
                db.query("SELECT cachedAt, fullySynced FROM location_cache_state WHERE queryKey = 'vacia'")
                    .use { cursor ->
                        assertTrue(cursor.moveToFirst())
                        assertEquals(20L, cursor.getLong(0))
                        assertEquals(1, cursor.getInt(1))
                    }
            } finally {
                base.close()
            }
        } finally {
            contexto.deleteDatabase(archivo)
        }
    }
}
