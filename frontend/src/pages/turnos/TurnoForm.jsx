import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, query } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Campo, Cargando, PageHeader, Vacio } from '../../components/ui.jsx';
import { dinero, fecha as formatoFecha, hora, hoyISO } from '../../utils/format.js';

export default function TurnoForm() {
  const { id } = useParams();
  const editando = Boolean(id);
  const navigate = useNavigate();
  const { esCliente, esBarbero } = useAuth();

  const [form, setForm] = useState({ clienteId: '', servicioId: '', barberoId: '', fecha: hoyISO(), horaInicio: '', observaciones: '' });
  const [original, setOriginal] = useState(null);
  const [horas, setHoras] = useState(null);
  const [error, setError] = useState(null);
  const [enviando, setEnviando] = useState(false);

  const { data: catalogos, loading } = useApi(async () => {
    const [servicios, barberos, clientes, turno] = await Promise.all([
      api.get('/api/servicios?activos=true'),
      api.get('/api/barberos?activos=true'),
      esCliente ? Promise.resolve([]) : api.get('/api/clientes'),
      editando ? api.get(`/api/turnos/${id}`) : Promise.resolve(null),
    ]);
    return { servicios, barberos, clientes, turno };
  }, [id]);

  useEffect(() => {
    const t = catalogos?.turno;
    if (t) {
      setOriginal(t);
      setForm({
        clienteId: String(t.clienteId),
        servicioId: String(t.servicioId),
        barberoId: String(t.barberoId),
        fecha: t.fecha,
        horaInicio: hora(t.horaInicio),
        observaciones: t.observaciones ?? '',
      });
    }
  }, [catalogos]);

  useEffect(() => {
    const { barberoId, servicioId, fecha } = form;
    if (!barberoId || !servicioId || !fecha) {
      setHoras(null);
      return;
    }
    let vigente = true;
    api
      .get('/api/turnos/disponibilidad' + query({ barberoId, servicioId, fecha }))
      .then((d) => {
        if (!vigente) return;
        let lista = d.horas.map(hora);
        const mismoSlot = original && String(original.barberoId) === barberoId && original.fecha === fecha;
        if (mismoSlot && !lista.includes(hora(original.horaInicio))) {
          lista = [...lista, hora(original.horaInicio)].sort();
        }
        setHoras(lista);
      })
      .catch((e) => vigente && setError(e.message));
    return () => {
      vigente = false;
    };
  }, [form.barberoId, form.servicioId, form.fecha, original]);

  const cambiar = (campo) => (e) => {
    const valor = e.target.value;
    setForm((f) => ({ ...f, [campo]: valor, ...(campo !== 'observaciones' && campo !== 'clienteId' ? { horaInicio: '' } : {}) }));
  };

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    if (!form.horaInicio) {
      setError('Seleccione una hora disponible');
      return;
    }
    setEnviando(true);
    const body = {
      clienteId: form.clienteId ? Number(form.clienteId) : null,
      servicioId: Number(form.servicioId),
      barberoId: Number(form.barberoId),
      fecha: form.fecha,
      horaInicio: form.horaInicio,
      observaciones: form.observaciones || null,
    };
    try {
      const turno = editando ? await api.put(`/api/turnos/${id}`, body) : await api.post('/api/turnos', body);
      navigate(`/turnos/${turno.id}`, { state: { mensaje: editando ? 'Turno actualizado' : '¡Turno reservado con éxito!' } });
    } catch (err) {
      setError(err.message);
    } finally {
      setEnviando(false);
    }
  };

  if (loading || !catalogos) return <Cargando />;

  const servicio = catalogos.servicios.find((s) => String(s.id) === form.servicioId);
  const barbero = catalogos.barberos.find((b) => String(b.id) === form.barberoId);

  return (
    <>
      <PageHeader titulo={editando ? `Editar turno #${id}` : 'Reservar turno'} subtitulo="Elige servicio, barbero, fecha y hora" />

      <form className="card form" onSubmit={enviar}>
        <Alerta onClose={() => setError(null)}>{error}</Alerta>

        {!esCliente && (
          <Campo label="Cliente">
            <select value={form.clienteId} onChange={cambiar('clienteId')} required>
              <option value="">Seleccione un cliente</option>
              {catalogos.clientes.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nombreCompleto} · {c.telefono}
                </option>
              ))}
            </select>
          </Campo>
        )}

        <div className="field">
          <span className="field-label">1. Servicio</span>
          <div className="option-grid">
            {catalogos.servicios.map((s) => (
              <button
                type="button"
                key={s.id}
                className={`option ${form.servicioId === String(s.id) ? 'selected' : ''}`}
                onClick={() => cambiar('servicioId')({ target: { value: String(s.id) } })}
              >
                <strong>{s.nombre}</strong>
                <span className="muted small">{s.duracionMinutos} min</span>
                <span className="price">{dinero(s.precio)}</span>
              </button>
            ))}
          </div>
        </div>

        <div className="grid-2">
          <Campo label="2. Barbero">
            <select value={form.barberoId} onChange={cambiar('barberoId')} required disabled={esBarbero && editando}>
              <option value="">Seleccione un barbero</option>
              {catalogos.barberos.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.nombreCompleto} {b.especialidad ? `· ${b.especialidad}` : ''}
                </option>
              ))}
            </select>
          </Campo>
          <Campo label="3. Fecha">
            <input type="date" min={hoyISO()} value={form.fecha} onChange={cambiar('fecha')} required />
          </Campo>
        </div>

        <div className="field">
          <span className="field-label">4. Hora disponible</span>
          {!form.servicioId || !form.barberoId ? (
            <Vacio>Seleccione servicio y barbero para ver la disponibilidad.</Vacio>
          ) : horas === null ? (
            <Cargando texto="Consultando disponibilidad..." />
          ) : horas.length === 0 ? (
            <Vacio>
              {barbero?.nombreCompleto} no tiene horas disponibles el {formatoFecha(form.fecha)}. Pruebe otra fecha o barbero.
            </Vacio>
          ) : (
            <div className="slots">
              {horas.map((h) => (
                <button
                  type="button"
                  key={h}
                  className={`slot ${form.horaInicio === h ? 'selected' : ''}`}
                  onClick={() => setForm((f) => ({ ...f, horaInicio: h }))}
                >
                  {h}
                </button>
              ))}
            </div>
          )}
        </div>

        <Campo label="Observaciones (opcional)">
          <textarea
            rows={2}
            maxLength={255}
            value={form.observaciones}
            onChange={cambiar('observaciones')}
            placeholder="Ej: fade bajo, dejar largo arriba"
          />
        </Campo>

        {servicio && barbero && form.horaInicio && (
          <div className="resumen">
            <strong>Resumen:</strong> {servicio.nombre} con {barbero.nombreCompleto}, {formatoFecha(form.fecha)} a las{' '}
            {form.horaInicio} ({servicio.duracionMinutos} min) · <span className="price">{dinero(servicio.precio)}</span>
          </div>
        )}

        <div className="form-actions">
          <Link to="/turnos" className="btn btn-ghost">
            Cancelar
          </Link>
          <button className="btn btn-primary" disabled={enviando}>
            {enviando ? 'Guardando...' : editando ? 'Guardar cambios' : 'Confirmar reserva'}
          </button>
        </div>
      </form>
    </>
  );
}
