import { ESTADOS } from '../utils/format.js';
import Icono from './Icono.jsx';

export function PageHeader({ titulo, subtitulo, children }) {
  return (
    <div className="page-header">
      <div>
        <h1>{titulo}</h1>
        {subtitulo && <p className="muted">{subtitulo}</p>}
      </div>
      {children && <div className="page-actions">{children}</div>}
    </div>
  );
}

export function Alerta({ tipo = 'error', children, onClose }) {
  if (!children) return null;
  return (
    <div className={`alert alert-${tipo}`} role="alert">
      <span>{children}</span>
      {onClose && (
        <button type="button" className="alert-close" onClick={onClose} aria-label="Cerrar">
          <Icono nombre="close" />
        </button>
      )}
    </div>
  );
}

export function Cargando({ texto = 'Cargando...' }) {
  return <div className="loading">{texto}</div>;
}

export function Vacio({ children }) {
  return <div className="empty">{children}</div>;
}

export function EstadoBadge({ estado }) {
  return <span className={`badge badge-${estado.toLowerCase()}`}>{ESTADOS[estado] ?? estado}</span>;
}

export function Badge({ color = 'gris', children }) {
  return <span className={`badge badge-${color}`}>{children}</span>;
}

export function Campo({ label, error, children, ayuda }) {
  return (
    <label className={`field ${error ? 'field-error' : ''}`}>
      <span className="field-label">{label}</span>
      {children}
      {ayuda && !error && <small className="muted">{ayuda}</small>}
      {error && <small className="error-text">{error}</small>}
    </label>
  );
}

export function Tabla({ columnas, children }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {columnas.map((c) => (
              <th key={c}>{c}</th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  );
}
