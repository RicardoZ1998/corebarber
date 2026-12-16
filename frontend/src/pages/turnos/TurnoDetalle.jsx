import { useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Campo, Cargando, EstadoBadge, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { dinero, ESTADOS, fecha, fechaHora, hora } from '../../utils/format.js';
import { accionesDisponibles, ACTIVOS, puedeGestionar } from './acciones.js';
import Icono from '../../components/Icono.jsx';

export default function TurnoDetalle() {
  const { id } = useParams();
  const location = useLocation();
  const { usuario, esPersonal, esCliente } = useAuth();
  const [mensaje, setMensaje] = useState(location.state?.mensaje ?? null);
  const [error, setError] = useState(null);
  const [venta, setVenta] = useState({ productoId: '', cantidad: 1 });

  const { data: turno, setData: setTurno, loading, error: errorCarga } = useApi(() => api.get(`/api/turnos/${id}`), [id]);
  const {
    data: ventas,
    loading: cargandoVentas,
    error: errorVentas,
    reload: recargarVentas,
  } = useApi(() => api.get(`/api/turnos/${id}/productos`), [id]);
  const { data: productos, reload: recargarProductos } = useApi(
    () => (esPersonal ? api.get('/api/productos') : Promise.resolve([])),
    [esPersonal],
  );

  const cambiarEstado = async (accion) => {
    if (accion.estado === 'CANCELADO' && !confirm('¿Seguro que desea cancelar este turno?')) return;
    setError(null);
    try {
      setTurno(await api.patch(`/api/turnos/${id}/estado`, { estado: accion.estado }));
      setMensaje(`Turno marcado como ${ESTADOS[accion.estado].toLowerCase()}`);
    } catch (e) {
      setError(e.message);
    }
  };

  const registrarVenta = async (e) => {
    e.preventDefault();
    setError(null);
    try {
      const mov = await api.post(`/api/turnos/${id}/productos`, {
        productoId: Number(venta.productoId),
        cantidad: Number(venta.cantidad),
      });
      setMensaje(`Venta registrada: ${mov.cantidad} × ${mov.productoNombre}`);
      setVenta({ productoId: '', cantidad: 1 });
      recargarVentas();
      recargarProductos();
    } catch (err) {
      setError(err.message);
    }
  };

  if (loading) return <Cargando />;
  if (!turno) return <Alerta>{errorCarga}</Alerta>;

  const totalVentas = (ventas ?? []).reduce((s, v) => s + Number(v.total), 0);
  const puedeVender = esPersonal && puedeGestionar(turno, usuario) && !['CANCELADO', 'NO_ASISTIO'].includes(turno.estado);

  return (
    <>
      <PageHeader titulo={`Turno #${turno.id}`} subtitulo={`${fecha(turno.fecha)} · ${hora(turno.horaInicio)} - ${hora(turno.horaFin)}`}>
        <Link to="/turnos" className="btn btn-ghost">
          <Icono nombre="arrow_back" /> Volver
        </Link>
        {ACTIVOS.includes(turno.estado) && (esCliente || puedeGestionar(turno, usuario)) && (
          <Link to={`/turnos/${turno.id}/editar`} className="btn btn-ghost">
            Editar
          </Link>
        )}
        {accionesDisponibles(turno, usuario).map((a) => (
          <button key={a.estado} className={`btn ${a.clase}`} onClick={() => cambiarEstado(a)}>
            {a.label}
          </button>
        ))}
      </PageHeader>

      <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      <div className="grid-2 gap-lg">
        <section className="card">
          <h2>Detalle</h2>
          <dl className="details">
            <dt>Estado</dt>
            <dd>
              <EstadoBadge estado={turno.estado} />
            </dd>
            <dt>Cliente</dt>
            <dd>
              {turno.clienteNombre} <span className="muted">· {turno.clienteTelefono}</span>
            </dd>
            <dt>Barbero</dt>
            <dd>{turno.barberoNombre}</dd>
            <dt>Servicio</dt>
            <dd>
              {turno.servicioNombre} <span className="muted">({turno.duracionMinutos} min)</span>
            </dd>
            <dt>Precio servicio</dt>
            <dd className="price">{dinero(turno.precio)}</dd>
            <dt>Observaciones</dt>
            <dd>{turno.observaciones || <span className="muted">Sin observaciones</span>}</dd>
            <dt>Reservado el</dt>
            <dd>{fechaHora(turno.fechaCreacion)}</dd>
          </dl>
        </section>

        <section className="card">
          <h2>Productos vendidos</h2>
          {cargandoVentas ? (
            <Cargando />
          ) : errorVentas ? (
            <Alerta tipo="warning">
              No se pudieron consultar los productos vendidos ({errorVentas}).
            </Alerta>
          ) : !ventas?.length ? (
            <Vacio>No se han registrado productos en este turno.</Vacio>
          ) : (
            <Tabla columnas={['Producto', 'Cant.', 'Total']}>
              {ventas.map((v) => (
                <tr key={v.id}>
                  <td>{v.productoNombre}</td>
                  <td>{v.cantidad}</td>
                  <td>{dinero(v.total)}</td>
                </tr>
              ))}
            </Tabla>
          )}
          <div className="total">
            {errorVentas ? (
              <>
                Precio del servicio: <strong className="price">{dinero(turno.precio)}</strong>
                <small className="muted"> (total del turno no disponible)</small>
              </>
            ) : (
              <>
                Total del turno: <strong className="price">{dinero(Number(turno.precio) + totalVentas)}</strong>
              </>
            )}
          </div>

          {puedeVender && (
            <form className="inline-form" onSubmit={registrarVenta}>
              <Campo label="Agregar producto">
                <select value={venta.productoId} onChange={(e) => setVenta({ ...venta, productoId: e.target.value })} required>
                  <option value="">Seleccione...</option>
                  {productos
                    ?.filter((p) => p.activo)
                    .map((p) => (
                      <option key={p.id} value={p.id} disabled={p.stock === 0}>
                        {p.nombre} · {dinero(p.precio)} · stock {p.stock}
                      </option>
                    ))}
                </select>
              </Campo>
              <Campo label="Cantidad">
                <input
                  type="number"
                  min={1}
                  value={venta.cantidad}
                  onChange={(e) => setVenta({ ...venta, cantidad: e.target.value })}
                  required
                />
              </Campo>
              <button className="btn btn-primary">Registrar venta</button>
            </form>
          )}
        </section>
      </div>
    </>
  );
}
