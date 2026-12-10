# Persona C · Backend Firebase / SQLite Cloud

Las rutas `vp2-*` se generan localmente en `dist/` como funciones autocontenidas. La carpeta `legacy/` queda como referencia y no debe confundirse con rutas seguras para producción.

## Preparación

Desde la raíz del repositorio:

```powershell
pnpm exec node backend/sqlitecloud/tests/build-functions.test.js
pnpm exec node backend/sqlitecloud/scripts/build-functions.js
```

## Staging manual

1. Respaldar `vamospues_db.db`, verificar que restaura y crear una copia aislada como `vamospues_auth_test.db`.
2. En Studio seleccionar la copia, revisar tablas, conteos y FKs. Aplicar `sql/001_roles.sql` solo si `rol` no existe; comprobar integridad después.
3. Configurar una identidad de ejecución de mínimo privilegio. No usar `admin` ni credenciales compartidas.
4. Crear las funciones generadas bajo nombres staging, asociadas exclusivamente a la copia de prueba. Mantener privadas hasta revisar permisos, TLS y logs.
5. Crear cuentas ficticias en Firebase `vamospues-7f22f`; probar con `{firebaseToken,datos}`. No guardar tokens, contraseñas ni claves en archivos, Swagger, capturas o logs.

La verificación de firma no informa por sí sola de revocación o deshabilitación inmediata de cuentas. Si el runtime no permite comprobarlo, producción queda pendiente de aceptar/documentar esa ventana residual. No desplegar rutas de negocio hasta verificar la autorización de ejecución y cerrar cualquier ruta legacy pública que permita escritura o bypass.

El reset `sql/003_test_reset.sql` es destructivo y solo para la base de prueba aprobada. Nunca ejecutar automáticamente ni en la base principal.
