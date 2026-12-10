# Pruebas C1

La prueba estática verifica que las funciones usan el autenticador común y que el contrato exige `datos`, proyecto, issuer y RS256.

Desde `backend/sqlitecloud/` ejecutar:

```powershell
pnpm exec node tests/vp2-contract.test.js
pnpm exec node scripts/build-functions.js
```

La carpeta `dist/` contiene los JS autocontenidos para pegar en Edge Functions. Las pruebas con tokens reales son manuales y deben ejecutarse únicamente contra una base aislada de SQLite Cloud.

Matriz mínima manual: token ausente/falso/expirado/otro proyecto/firma alterada (`401`); perfil inexistente (`404`); nombre inválido (`400`); usuario activo válido (`200`); aprovisionamiento repetido (`200`); rol o actor falsificado ignorado; cuenta restringida sin operaciones protegidas (`403` según la función protegida).
