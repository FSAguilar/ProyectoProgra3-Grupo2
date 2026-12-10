# Firebase App Distribution — VamosPues

Distribución privada del APK release de VamosPues al equipo y al docente, **sin Google Play**.

| Dato | Valor |
|---|---|
| Proyecto Firebase | `vamospues-7f22f` (el mismo de Firebase Authentication) |
| Aplicación Android | `com.upb.vamospues` |
| Versión a distribuir | 0.2.5 (versionCode 2) |
| Formato | APK firmado con la llave oficial (ver `docs/RELEASE_SIGNING.md` cuando exista) |
| Plugin Gradle | `com.google.firebase.appdistribution` 5.3.1 (opcional) |

> App Distribution solo **distribuye compilaciones**. No reemplaza Firebase Authentication, Room, SQLite Cloud ni las Edge Functions, y no se agrega ningún SDK a la app.
>
> Se usa APK porque distribuir AAB por Firebase requiere vincular la app con Google Play.

## 1. Requisitos previos (una sola vez)

1. **Permisos en el proyecto Firebase.** La persona que crea grupos o sube releases debe ser *Owner*/*Editor* de `vamospues-7f22f` o tener el rol **Firebase App Distribution Admin**. Si no aparece App Distribution en la consola, pedir acceso al propietario del proyecto.
2. **APK firmado y verificado.** Nunca distribuir `app-release-unsigned.apk` ni un APK firmado con la llave debug. Antes de subir:

   ```powershell
   .\gradlew.bat :app:assembleRelease
   apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
   ```

   La huella SHA-256 debe coincidir con la del keystore oficial.

## 2. Configuración en Firebase Console

1. Abrir https://console.firebase.google.com/ y seleccionar **vamospues-7f22f**.
2. En el menú lateral, abrir **App Distribution** (o buscarlo con el buscador de la consola) y elegir la aplicación Android `com.upb.vamospues`. Pulsar **Get started** si aparece.
3. Pestaña **Testers & Groups → Add group**. Crear:

   | Nombre del grupo | Alias esperado | Uso |
   |---|---|---|
   | vamospues-team | `vamospues-team` | Los cuatro integrantes; recibe primero cada release |
   | vamospues-docente | `vamospues-docente` | Docente; se agrega tras validar la instalación en el equipo |
   | vamospues-testers (opcional) | `vamospues-testers` | Testers adicionales autorizados |

   Gradle usa el **alias**, no el nombre visible. Después de crear cada grupo, comprobar su alias en la consola. Si no coincide con la tabla, usar el alias real en `--groups`.
4. Añadir a cada grupo únicamente correos autorizados. Los testers deben usar una cuenta Google con ese mismo correo.
5. **Los correos de testers se gestionan solo en la consola**: no se escriben en Gradle ni en el repositorio.

## 3. Distribución por consola (opción recomendada)

1. App Distribution → **Releases** → arrastrar el APK firmado (`app/build/outputs/apk/release/app-release.apk`, compilado desde `main`).
2. Seleccionar el grupo `vamospues-team`.
3. En las notas de versión, pegar el contenido de `distribution/release-notes.txt`, ajustado a los resultados reales de las pruebas.
4. **Distribute**. Cuando el equipo confirme la instalación, abrir el mismo release y agregar el grupo `vamospues-docente`.

La consola no requiere CLI, credenciales locales ni cambios en el proyecto.

## 4. Distribución por Gradle (opcional)

### 4.1. Qué está configurado

- `gradle/libs.versions.toml`: versión `firebaseAppDistribution = "5.3.1"` y alias `firebase-appdistribution`.
- `build.gradle.kts` (raíz): plugin declarado con `apply false`.
- `app/build.gradle.kts`: plugin aplicado y bloque `firebaseAppDistribution` **dentro de `buildTypes.release`**, después de `optimization {}`:

  ```kotlin
  firebaseAppDistribution {
      artifactType = "APK"
      groups = "vamospues-team"
      releaseNotesFile = rootProject.file("distribution/release-notes.txt").path
  }
  ```

  Al integrar la firma (FD-04), conservar este bloque junto a `optimization {}` y `signingConfig`.

- No hay `serviceCredentialsFile`, `testers` ni correos en el código.
- **La subida nunca se ejecuta al compilar**: `appDistributionUploadRelease` solo corre si se invoca explícitamente. Tampoco compila el APK por sí sola: sube el que ya exista en `app/build/outputs/apk/release/`.

### 4.2. Autenticación de la herramienta

Esta autenticación es la de **la persona que sube** a Firebase. No tiene relación con el login de los usuarios de la app (Firebase Authentication). Usar una de estas dos opciones, que no dejan secretos en el repositorio:

**Opción 1 — Firebase CLI (por defecto del plugin)**

```powershell
npm install -g firebase-tools   # o el binario standalone para Windows
firebase login
firebase projects:list          # debe aparecer vamospues-7f22f
```

**Opción 2 — Application Default Credentials (plugin ≥ 5.3.0)**

```powershell
gcloud auth application-default login
```

**No se recomienda:**
- `FIREBASE_TOKEN` / `firebase login:ci`: la Firebase CLI lo marca como obsoleto.
- Una cuenta de servicio con clave JSON: solo si fuese imprescindible. En ese caso, guardar el archivo **fuera del repositorio**, apuntar a él con la variable `GOOGLE_APPLICATION_CREDENTIALS` y nunca con `serviceCredentialsFile` en Gradle. Si una clave se expone, revocarla de inmediato.

Después de cambiar variables de entorno, ejecutar `.\gradlew.bat --stop`.

### 4.3. Subida

Solo después de verificar la firma (sección 1) y de autorizar los destinatarios.

Primera fase, solo el equipo (usa los valores de `app/build.gradle.kts`):

```powershell
.\gradlew.bat :app:assembleRelease :app:appDistributionUploadRelease
```

Segunda fase, equipo y docente. La opción va justo después de la tarea a la que aplica:

```powershell
.\gradlew.bat :app:appDistributionUploadRelease --groups="vamospues-team,vamospues-docente"
```

Otras opciones útiles por línea de comandos: `--releaseNotes="..."`, `--releaseNotesFile=<ruta absoluta>` y `--artifactPath=<ruta absoluta al APK>`. Se pueden listar con:

```powershell
.\gradlew.bat :app:help --task appDistributionUploadRelease
```

La segunda fase sube el APK de nuevo. Si se quiere un único release con ambos grupos, es más simple agregar el grupo del docente desde la consola, como en la sección 3.

Si la subida falla por la caché de configuración (`org.gradle.configuration-cache=true` en `gradle.properties`), repetirla con `--no-configuration-cache`.

## 5. Instalación por testers y docente

1. Abrir el correo de invitación de Firebase App Distribution y aceptarlo con la cuenta Google invitada.
2. Desde el teléfono, entrar a https://appdistribution.firebase.google.com/, seleccionar VamosPues 0.2.5 y descargar el APK.
3. Permitir la instalación desde esa fuente cuando Android lo pida. No eludir restricciones del dispositivo ni de su administrador.
4. Si el teléfono tiene una versión **debug** de VamosPues, Android rechazará la instalación porque las firmas son distintas. Desinstalar la debug antes, sabiendo que se borran sus datos locales.

Requisito: Android 7.0 (API 24) o superior.

## 6. Actualizaciones

- Mismo `applicationId` (`com.upb.vamospues`) y **la misma llave de firma** en todas las versiones.
- `versionCode` estrictamente mayor que el último distribuido. Ejemplo futuro, no aplicar ahora: 0.2.6 / 3.
- Actualizar `distribution/release-notes.txt` y repetir pruebas, firma y distribución.
- Firebase es un servicio de pruebas: según su documentación, los releases caducan a los 150 días. Conservar de forma privada cada APK oficial, su SHA-256, el `mapping.txt` y el commit de origen.

## 7. Problemas frecuentes

| Problema | Qué revisar |
|---|---|
| App Distribution no aparece en la consola | Permisos del usuario en `vamospues-7f22f` |
| `Could not find credentials` o 401/403 al subir | `firebase login` / ADC realizado con una cuenta con permisos; `.\gradlew.bat --stop` |
| Grupo no encontrado | Alias real del grupo en la consola |
| Error de caché de configuración en la subida | Repetir con `--no-configuration-cache` |
| Se subió un APK sin firmar o antiguo | La tarea sube lo que hay en `build/outputs`: ejecutar antes `assembleRelease` y verificar con `apksigner` |
| El tester no puede instalar | Firma distinta a la instalada (debug), `versionCode` menor o restricción del dispositivo |
| `:app:tasks --all` falla con "Compose Preview failed" | Error previo del proyecto, ajeno a App Distribution; usar `:app:help --task appDistributionUploadRelease` |

## Referencias

- [Distribuir con Firebase Console](https://firebase.google.com/docs/app-distribution/android/distribute-console)
- [Distribuir con Gradle](https://firebase.google.com/docs/app-distribution/android/distribute-gradle)
- [Notas de versión de Firebase Android](https://firebase.google.com/support/release-notes/android)
