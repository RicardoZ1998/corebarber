export const ACTIVOS = ['PENDIENTE', 'CONFIRMADO'];

const ACCIONES_PERSONAL = {
  PENDIENTE: [
    { estado: 'CONFIRMADO', label: 'Confirmar', clase: 'btn-success' },
    { estado: 'CANCELADO', label: 'Cancelar', clase: 'btn-danger-ghost' },
  ],
  CONFIRMADO: [
    { estado: 'COMPLETADO', label: 'Completar', clase: 'btn-success' },
    { estado: 'NO_ASISTIO', label: 'No asistió', clase: 'btn-ghost' },
    { estado: 'CANCELADO', label: 'Cancelar', clase: 'btn-danger-ghost' },
  ],
};

/** El administrador gestiona cualquier turno; un barbero, solo los suyos; el cliente no gestiona (solo cancela). */
export function puedeGestionar(turno, usuario) {
  if (usuario.rol === 'ADMIN') return true;
  return usuario.rol === 'BARBERO' && usuario.referenciaId === turno.barberoId;
}

export function accionesDisponibles(turno, usuario) {
  if (usuario.rol === 'CLIENTE') {
    return ACTIVOS.includes(turno.estado) ? [{ estado: 'CANCELADO', label: 'Cancelar', clase: 'btn-danger-ghost' }] : [];
  }
  return puedeGestionar(turno, usuario) ? (ACCIONES_PERSONAL[turno.estado] ?? []) : [];
}
