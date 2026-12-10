package com.upb.vamospues.ui.navigation

import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario

/**
 * Visibilidad de la cola de revisión en la interfaz. Solo refleja el perfil privado validado de la
 * sesión: el servidor vuelve a comprobar rol y estado en cada operación y es quien decide.
 */
fun Usuario.puedeAccederRevision(): Boolean =
    estado == EstadoCuenta.ACTIVA && (rol == RolUsuario.REVISOR || rol == RolUsuario.ADMINISTRADOR)
