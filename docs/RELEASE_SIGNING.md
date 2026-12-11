# Firma de release de VamosPues

VamosPues 0.2.5 tiene código de versión 2 e identificador `com.upb.vamospues`. El AAB firmado se entrega al docente. El APK firmado se usa en Firebase App Distribution para la distribución privada.

## Configuración local

Usa el keystore oficial del equipo con el alias `vamospues-release`. Copia [la plantilla](../keystore.properties.example) a `keystore.properties` en la raíz y completa `storeFile`, `storePassword`, `keyAlias` y `keyPassword`. En Windows usa barras `/` en la ruta. `storeFile` acepta una ruta absoluta o relativa a la raíz. Si un valor contiene una barra invertida literal, escápala como `\\` según el formato de Java Properties.

Guarda el keystore fuera del repositorio con una copia de respaldo cifrada y acceso restringido. Custodia las contraseñas en el gestor de secretos del equipo. Mantén fuera de Git el archivo privado de propiedades, el keystore y las credenciales de distribución. Ejecuta Gradle desde una cuenta de confianza, ya que la configuración de firma usa credenciales locales.

## Compilación

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintRelease
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:bundleRelease
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :app:help --task appDistributionUploadRelease
```

| Salida | Ruta desde la raíz |
|---|---|
| AAB para el docente | `app/build/outputs/bundle/release/app-release.aab` |
| APK para Firebase App Distribution | `app/build/outputs/apk/release/app-release.apk` |
| Mapeo de R8 | `app/build/outputs/mapping/release/mapping.txt` |

## Verificación

Ejecuta estos comandos con las herramientas del JDK, Android SDK Build Tools y bundletool. Sustituye la ruta del ejemplo por la del keystore oficial. `keytool -list` pide la contraseña en la terminal.

```powershell
keytool -list -v -keystore 'C:/ruta/privada/vamospues-release.jks' -alias vamospues-release
jarsigner -verify app/build/outputs/bundle/release/app-release.aab
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | Select-String '^package:'
java -jar bundletool.jar dump manifest --bundle=app/build/outputs/bundle/release/app-release.aab
```

Comprueba que `jarsigner` verifique el AAB y que `apksigner` verifique el APK. Compara las tres huellas SHA-256 ignorando mayúsculas y separadores. Comprueba en los manifiestos `com.upb.vamospues`, `versionName=0.2.5` y `versionCode=2`.

Release fija `MODO_DEMO=false`. R8 está habilitado con `packageScope = setOf("androidx.**")` y `android.r8.gradual.support=true`. Conserva el `mapping.txt` de cada compilación distribuida junto con los artefactos y la referencia del código fuente.

## FD-04-FIX: arranque de release con R8

El APK anterior fallaba al inicializar `Dispatchers.Main` desde `VamosPuesDependencias`. El error `IllegalAccessError` indicaba que `ut1` extendía una clase inaccesible, `kotlin.sequences.d`. El identificador del mapeo del APK afectado empieza por `6743f9d0`. Retrace identificó las clases y el acceso involucrados.

| Símbolo en Logcat | Símbolo original |
|---|---|
| `kotlin.sequences.d` | `kotlin.sequences.SequencesKt__SequenceBuilderKt` |
| `ut1` | `kotlin.sequences.SequencesKt___SequencesJvmKt` |
| `bz0.<clinit>` | `kotlinx.coroutines.internal.MainDispatcherLoader.<clinit>`, con `loadMainDispatcher` en el marco |
| `kotlinx.coroutines.t.c` | `kotlinx.coroutines.Dispatchers.getMain` |

La reproducción con el APK anterior y la prueba con el alcance reducido muestran que excluir `kotlin.**` y `kotlinx.**` elimina el fallo de arranque observado. R8 sigue ejecutándose sobre AndroidX con AGP 9.5.1. La primera configuración probada pasó, por lo que no hizo falta desactivar la optimización ni agregar reglas `keep`.

1. `.\gradlew.bat :app:clean :app:assembleRelease` terminó correctamente y ejecutó `:app:minifyReleaseWithR8`.
2. ADB instaló el APK release sobre el anterior en el dispositivo físico modelo `24069PC21G`. El arranque en frío dejó `MainActivity` en primer plano con el proceso vivo tras 12 segundos. El búfer de crashes de Logcat no registró un fallo nuevo de la app durante la prueba.
3. `.\gradlew.bat :app:bundleRelease` terminó correctamente. `jarsigner`, `keytool` y `apksigner` verificaron los artefactos y la coincidencia de SHA-256 con el almacén oficial. `bundletool` y `aapt2` confirmaron el identificador `com.upb.vamospues` y la versión 0.2.5 (2).

## Firebase Console y futuras versiones

1. En la configuración general de Firebase, comprueba que la app Android registrada sea `com.upb.vamospues`. Registra las huellas oficiales SHA-1 y SHA-256 si la configuración de los servicios de Firebase en uso las requiere.
2. Abre App Distribution y verifica los grupos `vamospues-team` y `vamospues-docente` y sus destinatarios autorizados. Sube manualmente el APK verificado al grupo del equipo. Prueba la instalación, el inicio de sesión y las consultas principales antes de agregar al docente. Sigue la [guía de distribución](FIREBASE_APP_DISTRIBUTION.md).
3. Para una actualización, conserva el identificador y la llave oficial, incrementa `versionCode`, actualiza las notas y vuelve a compilar y verificar. Conserva una copia privada de cada entrega oficial y de su mapeo.

Referencias de [R8 gradual](https://developer.android.com/topic/performance/app-optimization/optimize-specified-packages), [verificación con apksigner](https://developer.android.com/tools/apksigner) y [distribución desde Firebase Console](https://firebase.google.com/docs/app-distribution/android/distribute-console).
