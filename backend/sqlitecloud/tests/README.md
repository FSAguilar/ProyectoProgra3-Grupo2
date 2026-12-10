# Pruebas locales de C5.0

Requieren Node 24 o compatible con `node:sqlite`. Desde la raíz del repositorio:

```powershell
node backend/sqlitecloud/scripts/build-functions.js
node backend/sqlitecloud/scripts/build-functions.js --check
node --test backend/sqlitecloud/tests/*.test.js
```

La suite comprueba que los 23 artefactos correspondan al generador y se puedan compilar sin dependencias de archivos en el runtime. Las pruebas de comportamiento ejecutan artefactos con una clave RSA sintética, un servicio de claves simulado y SQLite en memoria inicializado desde `legacy/schema.json`. El reset de prueba solo afecta filas sintéticas de esa base en memoria.

Estas pruebas no alcanzan el gateway de SQLite Cloud ni Firebase. El [inventario de despliegue](../DEPLOY.md) documenta las comprobaciones de staging pendientes.
