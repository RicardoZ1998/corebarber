import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Campo, Cargando, PageHeader } from '../../components/ui.jsx';
import { ROLES } from '../../utils/format.js';

const VACIO = { username: '', email: '', password: '', rol: 'BARBERO', referenciaId: '', activo: true };

export default function UsuarioForm() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [form, setForm] = useState(VACIO);
  const [cargando, setCargando] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});

  const { data: referencias } = useApi(async () => {
    const [barberos, clientes] = await Promise.all([api.get('/api/barberos'), api.get('/api/clientes')]);
    return { BARBERO: barberos, CLIENTE: clientes };
  }, []);

  useEffect(() => {
    if (!id) return;
    api
      .get(`/api/usuarios/${id}`)
      .then((u) => setForm({ ...u, password: '', referenciaId: u.referenciaId ?? '' }))
      .catch((e) => setError(e.message))
      .finally(() => setCargando(false));
  }, [id]);

  const cambiar = (campo) => (e) =>
    setForm({ ...form, [campo]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    setErrores({});
    const body = {
      username: form.username,
      email: form.email,
      password: form.password || null,
      rol: form.rol,
      referenciaId: form.rol === 'ADMIN' || !form.referenciaId ? null : Number(form.referenciaId),
      activo: form.activo,
    };
    try {
      if (id) await api.put(`/api/usuarios/${id}`, body);
      else await api.post('/api/usuarios', body);
      navigate('/usuarios');
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    }
  };

  if (cargando) return <Cargando />;

  const opciones = referencias?.[form.rol] ?? [];

  return (
    <>
      <PageHeader titulo={id ? 'Editar usuario' : 'Nuevo usuario'} />
      <form className="card form narrow" onSubmit={enviar}>
        <Alerta onClose={() => setError(null)}>{error}</Alerta>
        <div className="grid-2">
          <Campo label="Usuario" error={errores.username}>
            <input value={form.username} onChange={cambiar('username')} required minLength={4} />
          </Campo>
          <Campo label="Email" error={errores.email}>
            <input type="email" value={form.email} onChange={cambiar('email')} required />
          </Campo>
          <Campo label={id ? 'Nueva contraseña' : 'Contraseña'} error={errores.password} ayuda={id ? 'Dejar vacío para no cambiarla' : null}>
            <input type="password" value={form.password} onChange={cambiar('password')} required={!id} minLength={6} />
          </Campo>
          <Campo label="Rol" error={errores.rol}>
            <select value={form.rol} onChange={(e) => setForm({ ...form, rol: e.target.value, referenciaId: '' })}>
              {Object.entries(ROLES).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </select>
          </Campo>
          {form.rol !== 'ADMIN' && (
            <Campo label={form.rol === 'BARBERO' ? 'Barbero asociado' : 'Cliente asociado'} error={errores.referenciaId}>
              <select value={form.referenciaId} onChange={cambiar('referenciaId')} required>
                <option value="">Seleccione...</option>
                {opciones.map((o) => (
                  <option key={o.id} value={o.id}>
                    {o.nombreCompleto} · {o.email}
                  </option>
                ))}
              </select>
            </Campo>
          )}
        </div>
        <label className="checkbox">
          <input type="checkbox" checked={form.activo} onChange={cambiar('activo')} /> Usuario activo
        </label>
        <div className="form-actions">
          <Link to="/usuarios" className="btn btn-ghost">
            Cancelar
          </Link>
          <button className="btn btn-primary">Guardar</button>
        </div>
      </form>
    </>
  );
}
