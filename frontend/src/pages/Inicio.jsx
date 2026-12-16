import { Link } from 'react-router-dom';
import { api, query } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useApi } from '../hooks/useApi.js';
import { Cargando, EstadoBadge, PageHeader, Vacio } from '../components/ui.jsx';
import { dinero, fecha, hora, hoyISO } from '../utils/format.js';
import Icono from '../components/Icono.jsx';

export default function Inicio() {
  const { usuario, esPersonal, esCliente, esBarbero } = useAuth();

  const { data, loading } = useApi(async () => {
    const hoy = hoyISO();
    const [servicios, turnos, bajoStock] = await Promise.all([
      api.get('/api/servicios?activos=true'),
      esCliente
        ? api.get('/api/turnos')
        : api.get('/api/turnos' + query({ fecha: hoy, barberoId: esBarbero ? usuario.referenciaId : null })),
      esPersonal ? api.get('/api/productos?bajoStock=true') : Promise.resolve([]),
    ]);
    return { servicios, turnos, bajoStock };
  }, [usuario.id]);

  if (loading || !data) return <Cargando />;

  const proximos = esCliente
    ? data.turnos.filter((t) => ['PENDIENTE', 'CONFIRMADO'].includes(t.estado) && t.fecha >= hoyISO())
        .sort((a, b) => (a.fecha + a.horaInicio).localeCompare(b.fecha + b.horaInicio))
    : [...data.turnos].sort((a, b) => a.horaInicio.localeCompare(b.horaInicio));

  const contar = (estado) => data.turnos.filter((t) => t.estado === estado).length;

  return (
    <>
      <PageHeader
        titulo={`Hola, ${usuario.username}`}
        subtitulo={esCliente ? 'Bienvenido a CoreBarber. Reserva tu próximo corte.' : `Resumen del día · ${fecha(hoyISO())}`}
      >
        <Link to="/turnos/nuevo" className="btn btn-primary">
          <Icono nombre="event_available" /> Reservar turno
        </Link>
      </PageHeader>

      {esPersonal && (
        <div className="stats">
          <div className="stat">
            <span className="stat-value">{data.turnos.length}</span>
            <span className="stat-label">Turnos hoy</span>
          </div>
          <div className="stat">
            <span className="stat-value">{contar('PENDIENTE')}</span>
            <span className="stat-label">Pendientes</span>
          </div>
          <div className="stat">
            <span className="stat-value">{contar('CONFIRMADO')}</span>
            <span className="stat-label">Confirmados</span>
          </div>
          <div className="stat">
            <span className="stat-value">{contar('COMPLETADO')}</span>
            <span className="stat-label">Completados</span>
          </div>
          <div className={`stat ${data.bajoStock.length ? 'stat-alert' : ''}`}>
            <span className="stat-value">{data.bajoStock.length}</span>
            <span className="stat-label">Productos con bajo stock</span>
          </div>
        </div>
      )}

      <div className="grid-2 gap-lg">
        <section className="card">
          <h2>{esCliente ? 'Mis próximos turnos' : 'Agenda de hoy'}</h2>
          {proximos.length === 0 ? (
            <Vacio>{esCliente ? 'No tienes turnos próximos.' : 'No hay turnos para hoy.'}</Vacio>
          ) : (
            <ul className="list">
              {proximos.slice(0, 8).map((t) => (
                <li key={t.id}>
                  <Link to={`/turnos/${t.id}`} className="list-item">
                    <div>
                      <strong>
                        {esCliente && `${fecha(t.fecha, { weekday: 'short', day: 'numeric', month: 'short' })} · `}
                        {hora(t.horaInicio)}
                      </strong>{' '}
                      {t.servicioNombre}
                      <div className="muted small">
                        {esCliente ? `con ${t.barberoNombre}` : `${t.clienteNombre} · ${t.barberoNombre}`}
                      </div>
                    </div>
                    <EstadoBadge estado={t.estado} />
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="card">
          <h2>Nuestros servicios</h2>
          <ul className="list">
            {data.servicios.map((s) => (
              <li key={s.id} className="list-item">
                <div>
                  <strong>{s.nombre}</strong>
                  <div className="muted small">
                    {s.descripcion} · {s.duracionMinutos} min
                  </div>
                </div>
                <span className="price">{dinero(s.precio)}</span>
              </li>
            ))}
          </ul>
        </section>

        {esPersonal && data.bajoStock.length > 0 && (
          <section className="card">
            <h2 className="titulo-aviso">
              <Icono nombre="warning" /> Productos por reabastecer
            </h2>
            <ul className="list">
              {data.bajoStock.map((p) => (
                <li key={p.id} className="list-item">
                  <div>
                    <strong>{p.nombre}</strong>
                    <div className="muted small">{p.marca}</div>
                  </div>
                  <span className="badge badge-rojo">
                    {p.stock} / mín. {p.stockMinimo}
                  </span>
                </li>
              ))}
            </ul>
          </section>
        )}
      </div>
    </>
  );
}
