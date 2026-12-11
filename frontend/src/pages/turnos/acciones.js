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

export function accionesDisponibles(turno, esPersonal) {
  if (esPersonal) return ACCIONES_PERSONAL[turno.estado] ?? [];
  return ACTIVOS.includes(turno.estado) ? [{ estado: 'CANCELADO', label: 'Cancelar', clase: 'btn-danger-ghost' }] : [];
}
