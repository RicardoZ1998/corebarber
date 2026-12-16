import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, query } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Cargando, EstadoBadge, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { dinero, ESTADOS, fecha, hora } from '../../utils/format.js';
import { accionesDisponibles, ACTIVOS, puedeGestionar } from './acciones.js';

export default function Turnos() {
  const { usuario, esPersonal, esAdmin, esCliente } = useAuth();
  const [filtros, setFiltros] = useState({ fecha: '', barberoId: '', estado: '' });
  const [mensaje, setMensaje] = useState(null);
  const [error, setError] = useState(null);

  const { data: barberos } = useApi(() => (esPersonal ? api.get('/api/barberos') : Promise.resolve([])), []);
  const { data: turnos, loading, error: errorCarga, reload } = useApi(
    () => api.get('/api/turnos' + query(filtros)),
    [filtros.fecha, filtros.barberoId, filtros.estado],
  );

  const cambiarEstado = async (turno, accion) => {
    if (accion.estado === 'CANCELADO' && !confirm('¿Seguro que desea cancelar este turno?')) return;
    setError(null);
    try {
      await api.patch(`/api/turnos/${turno.id}/estado`, { estado: accion.estado });
      setMensaje(`Turno #${turno.id} marcado como ${ESTADOS[accion.estado].toLowerCase()}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  const eliminar = async (turno) => {
    if (!confirm(`¿Eliminar definitivamente el turno #${turno.id}?`)) return;
    setError(null);
    try {
      await api.del(`/api/turnos/${turno.id}`);
      setMensaje(`Turno #${turno.id} eliminado`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  const filtro = (campo) => (e) => setFiltros({ ...filtros, [campo]: e.target.value });

  return (
    <>
      <PageHeader
        titulo={esCliente ? 'Mis turnos' : 'Turnos'}
        subtitulo={esCliente ? 'Historial y próximas citas' : 'Agenda de la barbería'}
      >
        <Link to="/turnos/nuevo" className="btn btn-primary">
          + Nuevo turno
        </Link>
      </PageHeader>

      <div className="filters card">
        {esPersonal && (
          <>
            <label>
              Fecha
              <input type="date" value={filtros.fecha} onChange={filtro('fecha')} />
            </label>
            <label>
              Barbero
              <select value={filtros.barberoId} onChange={filtro('barberoId')}>
                <option value="">Todos</option>
                {barberos?.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.nombreCompleto}
                  </option>
                ))}
              </select>
            </label>
          </>
        )}
        <label>
          Estado
          <select value={filtros.estado} onChange={filtro('estado')}>
            <option value="">Todos</option>
            {Object.entries(ESTADOS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </select>
        </label>
        {(filtros.fecha || filtros.barberoId || filtros.estado) && (
          <button className="btn btn-ghost" onClick={() => setFiltros({ fecha: '', barberoId: '', estado: '' })}>
            Limpiar filtros
          </button>
        )}
      </div>

      <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
      <Alerta onClose={() => setError(null)}>{error || errorCarga}</Alerta>

      {loading ? (
        <Cargando />
      ) : !turnos?.length ? (
        <Vacio>No hay turnos con los filtros seleccionados.</Vacio>
      ) : (
        <Tabla columnas={['#', 'Fecha', 'Hora', ...(esCliente ? [] : ['Cliente']), 'Barbero', 'Servicio', 'Precio', 'Estado', 'Acciones']}>
          {turnos.map((t) => (
            <tr key={t.id}>
              <td className="muted">{t.id}</td>
              <td className="nowrap">{fecha(t.fecha)}</td>
              <td className="nowrap">
                {hora(t.horaInicio)} - {hora(t.horaFin)}
              </td>
              {!esCliente && (
                <td>
                  {t.clienteNombre}
                  <div className="muted small">{t.clienteTelefono}</div>
                </td>
              )}
              <td>{t.barberoNombre}</td>
              <td>{t.servicioNombre}</td>
              <td>{dinero(t.precio)}</td>
              <td>
                <EstadoBadge estado={t.estado} />
              </td>
              <td>
                <div className="actions">
                  <Link to={`/turnos/${t.id}`} className="btn btn-sm btn-ghost">
                    Ver
                  </Link>
                  {ACTIVOS.includes(t.estado) && (esCliente || puedeGestionar(t, usuario)) && (
                    <Link to={`/turnos/${t.id}/editar`} className="btn btn-sm btn-ghost">
                      Editar
                    </Link>
                  )}
                  {accionesDisponibles(t, usuario).map((a) => (
                    <button key={a.estado} className={`btn btn-sm ${a.clase}`} onClick={() => cambiarEstado(t, a)}>
                      {a.label}
                    </button>
                  ))}
                  {esAdmin && (
                    <button className="btn btn-sm btn-danger" onClick={() => eliminar(t)}>
                      Eliminar
                    </button>
                  )}
                </div>
              </td>
            </tr>
          ))}
        </Tabla>
      )}
    </>
  );
}
