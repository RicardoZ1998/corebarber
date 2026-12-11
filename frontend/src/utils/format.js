const moneda = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });

export const dinero = (valor) => (valor == null ? '-' : moneda.format(valor));

export const hora = (valor) => (valor ? String(valor).slice(0, 5) : '-');

export function hoyISO() {
  const d = new Date();
  d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
  return d.toISOString().slice(0, 10);
}

export function fecha(valor, opciones = { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' }) {
  if (!valor) return '-';
  const [y, m, d] = String(valor).slice(0, 10).split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString('es-CO', opciones);
}

export function fechaHora(valor) {
  if (!valor) return '-';
  return new Date(valor).toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' });
}

export const DIAS = {
  MONDAY: 'Lunes',
  TUESDAY: 'Martes',
  WEDNESDAY: 'Miércoles',
  THURSDAY: 'Jueves',
  FRIDAY: 'Viernes',
  SATURDAY: 'Sábado',
  SUNDAY: 'Domingo',
};

export const ESTADOS = {
  PENDIENTE: 'Pendiente',
  CONFIRMADO: 'Confirmado',
  COMPLETADO: 'Completado',
  CANCELADO: 'Cancelado',
  NO_ASISTIO: 'No asistió',
};

export const CATEGORIAS = {
  CABELLO: 'Cabello',
  BARBA: 'Barba',
  AFEITADO: 'Afeitado',
  CUIDADO_PIEL: 'Cuidado de la piel',
  HERRAMIENTAS: 'Herramientas',
  OTROS: 'Otros',
};

export const ROLES = {
  ADMIN: 'Administrador',
  BARBERO: 'Barbero',
  CLIENTE: 'Cliente',
};
