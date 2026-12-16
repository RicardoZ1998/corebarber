import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { Alerta, Campo, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { DIAS, hora } from '../../utils/format.js';
import Icono from '../../components/Icono.jsx';

const VACIO = { nombres: '', apellidos: '', telefono: '', email: '', especialidad: '', aniosExperiencia: '', activo: true };
const HORARIO_VACIO = { diaSemana: 'MONDAY', horaInicio: '09:00', horaFin: '18:00' };

export default function BarberoForm() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState(VACIO);
  const [horarios, setHorarios] = useState([]);
  const [nuevoHorario, setNuevoHorario] = useState(HORARIO_VACIO);
  const [cargando, setCargando] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});
  const [mensaje, setMensaje] = useState(location.state?.mensaje ?? null);

  useEffect(() => {
    if (!id) return;
    api
      .get(`/api/barberos/${id}`)
      .then((b) => {
        setForm({
          nombres: b.nombres,
          apellidos: b.apellidos,
          telefono: b.telefono,
          email: b.email,
          especialidad: b.especialidad ?? '',
          aniosExperiencia: b.aniosExperiencia ?? '',
          activo: b.activo,
        });
        setHorarios(b.horarios);
      })
      .catch((e) => setError(e.message))
      .finally(() => setCargando(false));
  }, [id]);

  const cambiar = (campo) => (e) =>
    setForm({ ...form, [campo]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    setErrores({});
    const body = { ...form, aniosExperiencia: form.aniosExperiencia === '' ? null : Number(form.aniosExperiencia) };
    try {
      if (id) {
        await api.put(`/api/barberos/${id}`, body);
        setMensaje('Barbero actualizado');
      } else {
        const creado = await api.post('/api/barberos', body);
        navigate(`/barberos/${creado.id}`, {
          replace: true,
          state: { mensaje: 'Barbero creado. Ahora configure su horario de atención.' },
        });
      }
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    }
  };

  const recargarHorarios = async () => setHorarios(await api.get(`/api/barberos/${id}/horarios`));

  const diasLibres = Object.keys(DIAS).filter((d) => !horarios.some((h) => h.diaSemana === d));

  const agregarHorario = async (e) => {
    e.preventDefault();
    setError(null);
    const diaSemana = diasLibres.includes(nuevoHorario.diaSemana) ? nuevoHorario.diaSemana : diasLibres[0];
    try {
      await api.post(`/api/barberos/${id}/horarios`, { ...nuevoHorario, diaSemana });
      await recargarHorarios();
      setNuevoHorario(HORARIO_VACIO);
    } catch (err) {
      setError(err.message);
    }
  };

  const eliminarHorario = async (h) => {
    setError(null);
    try {
      await api.del(`/api/barberos/${id}/horarios/${h.id}`);
      await recargarHorarios();
    } catch (err) {
      setError(err.message);
    }
  };

  if (cargando) return <Cargando />;

  return (
    <>
      <PageHeader titulo={id ? 'Editar barbero' : 'Nuevo barbero'} subtitulo="Datos del barbero y horario semanal">
        <Link to="/barberos" className="btn btn-ghost">
          <Icono nombre="arrow_back" /> Volver
        </Link>
      </PageHeader>

      <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      <div className="grid-2 gap-lg">
        <form className="card form" onSubmit={enviar}>
          <h2>Datos</h2>
          <div className="grid-2">
            <Campo label="Nombres" error={errores.nombres}>
              <input value={form.nombres} onChange={cambiar('nombres')} required />
            </Campo>
            <Campo label="Apellidos" error={errores.apellidos}>
              <input value={form.apellidos} onChange={cambiar('apellidos')} required />
            </Campo>
            <Campo label="Teléfono" error={errores.telefono}>
              <input value={form.telefono} onChange={cambiar('telefono')} required />
            </Campo>
            <Campo label="Email" error={errores.email}>
              <input type="email" value={form.email} onChange={cambiar('email')} required />
            </Campo>
            <Campo label="Especialidad" error={errores.especialidad}>
              <input value={form.especialidad} onChange={cambiar('especialidad')} placeholder="Ej: Fades, barba" />
            </Campo>
            <Campo label="Años de experiencia" error={errores.aniosExperiencia}>
              <input type="number" min={0} max={60} value={form.aniosExperiencia} onChange={cambiar('aniosExperiencia')} />
            </Campo>
          </div>
          <label className="checkbox">
            <input type="checkbox" checked={form.activo} onChange={cambiar('activo')} /> Activo (recibe reservas)
          </label>
          <div className="form-actions">
            <button className="btn btn-primary">Guardar</button>
          </div>
        </form>

        <section className="card">
          <h2>Horario de atención</h2>
          {!id ? (
            <Vacio>Guarde el barbero para configurar su horario.</Vacio>
          ) : (
            <>
              {horarios.length === 0 ? (
                <Vacio>Sin horario: el barbero no recibirá reservas.</Vacio>
              ) : (
                <Tabla columnas={['Día', 'Desde', 'Hasta', '']}>
                  {horarios.map((h) => (
                    <tr key={h.id}>
                      <td>{DIAS[h.diaSemana]}</td>
                      <td>{hora(h.horaInicio)}</td>
                      <td>{hora(h.horaFin)}</td>
                      <td>
                        <button className="btn btn-sm btn-danger-ghost" onClick={() => eliminarHorario(h)}>
                          Quitar
                        </button>
                      </td>
                    </tr>
                  ))}
                </Tabla>
              )}
              {diasLibres.length > 0 && (
                <form className="inline-form" onSubmit={agregarHorario}>
                  <Campo label="Día">
                    <select
                      value={diasLibres.includes(nuevoHorario.diaSemana) ? nuevoHorario.diaSemana : diasLibres[0]}
                      onChange={(e) => setNuevoHorario({ ...nuevoHorario, diaSemana: e.target.value })}
                    >
                      {diasLibres.map((d) => (
                        <option key={d} value={d}>
                          {DIAS[d]}
                        </option>
                      ))}
                    </select>
                  </Campo>
                  <Campo label="Desde">
                    <input
                      type="time"
                      value={nuevoHorario.horaInicio}
                      onChange={(e) => setNuevoHorario({ ...nuevoHorario, horaInicio: e.target.value })}
                      required
                    />
                  </Campo>
                  <Campo label="Hasta">
                    <input
                      type="time"
                      value={nuevoHorario.horaFin}
                      onChange={(e) => setNuevoHorario({ ...nuevoHorario, horaFin: e.target.value })}
                      required
                    />
                  </Campo>
                  <button className="btn btn-primary">Agregar</button>
                </form>
              )}
            </>
          )}
        </section>
      </div>
    </>
  );
}
