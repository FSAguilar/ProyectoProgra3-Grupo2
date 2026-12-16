if (!vp2Id(datos.id)) return vp2Result(400, "MISSING_PARAMS", "Reporte requerido");
const [reporte] = await connection.sql(`
    SELECT id, tipo, referencia, evidencia, motivo, detalle, creadoEn, estado, resueltoEn, motivoResolucion
    FROM reportes WHERE id = ?
`, datos.id);
if (!reporte) return vp2Result(404, "REPORT_NOT_FOUND", "Reporte inexistente");
return vp2Result(200, "OK", "Reporte consultado", reporte);
