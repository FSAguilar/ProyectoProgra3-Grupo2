package com.example.vamospues

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.vamospues.data.remote.vamospues.common.VamosPuesDebugCredential
import com.example.vamospues.ui.theme.MyApplicationTheme

class VamosPuesCredentialActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var entrada by remember { mutableStateOf("") }
                    var invalida by remember { mutableStateOf(false) }
                    var configurada by remember {
                        mutableStateOf(VamosPuesDebugCredential.obtener() != null)
                    }

                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Credencial DEBUG", style = MaterialTheme.typography.headlineSmall)
                        Text(if (configurada) "Credencial activa en memoria" else "Sin credencial activa")
                        OutlinedTextField(
                            value = entrada,
                            onValueChange = {
                                entrada = it
                                invalida = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Token Bearer") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation(),
                            isError = invalida,
                            supportingText = { if (invalida) Text("Formato de token inválido") },
                        )
                        Button(
                            enabled = entrada.isNotBlank(),
                            onClick = {
                                invalida = !VamosPuesDebugCredential.guardar(entrada)
                                if (!invalida) {
                                    entrada = ""
                                    configurada = true
                                }
                            },
                        ) { Text("Activar") }
                        TextButton(
                            enabled = configurada,
                            onClick = {
                                VamosPuesDebugCredential.borrar()
                                entrada = ""
                                invalida = false
                                configurada = false
                            },
                        ) { Text("Borrar credencial") }
                        Button(onClick = ::irAVamosPues) { Text("Ir a VamosPues") }
                    }
                }
            }
        }
    }

    private fun irAVamosPues() {
        val destino = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        startActivity(destino)
        finish()
    }
}
