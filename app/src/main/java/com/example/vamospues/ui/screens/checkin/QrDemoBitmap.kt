package com.example.vamospues.ui.screens.checkin

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor

/** Patrón visual local para demo y previews. No codifica asistencia ni datos de un lobby. */
internal fun crearBitmapDemoQr(variante: Int = 0): Bitmap {
    val tamano = 21
    val escala = 10
    val bitmap = Bitmap.createBitmap(tamano * escala, tamano * escala, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(AndroidColor.WHITE)
    for (y in 0 until tamano) {
        for (x in 0 until tamano) {
            val esBordeFinder = (x < 7 && y < 7) || (x >= tamano - 7 && y < 7) || (x < 7 && y >= tamano - 7)
            val esPatron = if (esBordeFinder) {
                val fx = if (x >= tamano - 7) x - (tamano - 7) else x
                val fy = if (y >= tamano - 7) y - (tamano - 7) else y
                fx == 0 || fx == 6 || fy == 0 || fy == 6 || (fx in 2..4 && fy in 2..4)
            } else {
                (x * 3 + y * 5 + variante) % 3 == 0
            }
            if (esPatron) {
                for (dy in 0 until escala) {
                    for (dx in 0 until escala) {
                        bitmap.setPixel(x * escala + dx, y * escala + dy, AndroidColor.BLACK)
                    }
                }
            }
        }
    }
    return bitmap
}
