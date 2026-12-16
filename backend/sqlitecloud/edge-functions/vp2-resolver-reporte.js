const motivo = vp2Text(datos.motivo, 500);
if (!vp2Id(datos.id) || !["DESCARTAR", "RESOLVER"].includes(datos.accion) || !motivo) {
    return vp2Result(400, "INVALID_DATA", "Acción y motivo de resolución requeridos");
}
const [reporte] = await connection.sql("SELECT estado FROM reportes WHERE id = ?", datos.id);
if (!reporte) return vp2Result(404, "REPORT_NOT_FOUND", "Reporte inexistente");
if (reporte.estado !== "PENDIENTE") return vp2Result(409, "INVALID_STATE", "El reporte ya fue atendido");
const [resultado] = await connection.sql(`
    UPDATE reportes SET estado = ?, resueltoPor = ?, resueltoEn = ?, motivoResolucion = ?
    WHERE id = ? AND estado = 'PENDIENTE' RETURNING id, estado
`, datos.accion === "DESCARTAR" ? "DESCARTADO" : "RESUELTO", auth.uid, new Date().toISOString(), motivo, datos.id);
if (!resultado) throw new Error("Resolución inconsistente");
return vp2Result(200, "UPDATED", "Reporte actualizado", resultado);
