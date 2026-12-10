# VamosPues 0.2.5 — plan de pruebas de release

## Datos de la compilación

- Application ID: `com.upb.vamospues`
- Version name: `0.2.5`
- Version code: `2`
- Distribución: APK privado mediante Firebase App Distribution
- Requisito: `MODO_DEMO=false` en release

## Preparación

1. Usar un dispositivo Android 7.0 o superior autorizado.
2. Confirmar que el APK esté firmado con el keystore oficial y que el certificado coincida con Firebase.
3. Usar cuentas Firebase de prueba y la base SQLite Cloud de staging antes de tocar producción.
4. No guardar tokens, contraseñas, API keys ni respaldos de base en el repositorio.

## Pruebas automatizadas

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintRelease
./gradlew :app:assembleDebug
```

Registrar el resultado real de cada comando. Las pruebas con MockWebServer validan transporte, envelopes, mappers, errores HTTP, token ausente y ausencia de reenvío automático; no sustituyen las pruebas reales de Firebase o SQLite Cloud.

## Matriz manual

| Área | Caso | Resultado esperado |
|---|---|---|
| Instalación | Instalar APK en dispositivo limpio | Instala y abre sin actividad de credencial DEBUG |
| Identidad | Registrar cuenta Firebase | La cuenta se crea y la app solicita/completa el perfil |
| Identidad | Cerrar y volver a abrir | La sesión se restaura y se consulta `vp2-me` |
| Identidad | Logout y cambio de cuenta | Se limpia el grafo protegido y no aparecen datos de la cuenta anterior |
| Perfil | Perfil inexistente | Se muestra completar perfil; se crea como `USUARIO/ACTIVA/0` |
| Perfil | Token ausente, inválido o de otro proyecto | Backend responde 401 y la app no ejecuta operaciones protegidas |
| Autorización | Rol insuficiente, cuenta inactiva o recurso ajeno | Backend responde 403 y la UI no ofrece un bypass |
| Lobbies | Crear, consultar y actualizar lobby | Actor derivado de Firebase; no se acepta actor falsificado en `datos` |
| Participación | Solicitar, cancelar y resolver participación | Se respetan cupos, propiedad y transiciones del backend |
| Moderación | Revisor aprueba/rechaza; usuario normal intenta revisar | Revisor autorizado funciona; usuario normal recibe 403 |
| Red | Sin conexión durante lectura y escritura | Error recuperable; ningún POST se reenvía automáticamente |
| Room | Cerrar y abrir la app | Solo se conserva la caché prevista, sin contraseñas ni tokens |
| Servicios | Geoapify, feriados y QR | Funcionan con claves restringidas y no reciben tokens Firebase |
| Demo | APK release | No aparece selector de identidad ni modo demo |
| Actualización | Instalar sobre versión anterior firmada igual | Actualiza sin error y conserva datos compatibles |

## Evidencia mínima

Guardar fuera de GitHub: APK, SHA-256, commit de origen, certificado de firma, `mapping.txt` si existe y matriz de resultados. No guardar credenciales ni tokens en la evidencia.

## Bloqueos de distribución

No distribuir si falla autenticación, autorización, firma, instalación, aislamiento de demo, protección de tokens o cualquier operación que permita alterar actor, rol o karma desde el cliente.
