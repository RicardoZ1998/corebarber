import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { Alerta, Campo, Cargando, PageHeader } from '../../components/ui.jsx';

const VACIO = { nombres: '', apellidos: '', telefono: '', email: '', fechaNacimiento: '' };

export default function ClienteForm({ perfil = false }) {
  const params = useParams();
  const { usuario } = useAuth();
  const id = perfil ? usuario.referenciaId : params.id;
  const navigate = useNavigate();
  const [form, setForm] = useState(VACIO);
  const [cargando, setCargando] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});
  const [mensaje, setMensaje] = useState(null);

  useEffect(() => {
    if (!id) return;
    api
      .get(`/api/clientes/${id}`)
      .then((c) =>
        setForm({
          nombres: c.nombres,
          apellidos: c.apellidos,
          telefono: c.telefono,
          email: c.email,
          fechaNacimiento: c.fechaNacimiento ?? '',
        }),
      )
      .catch((e) => setError(e.message))
      .finally(() => setCargando(false));
  }, [id]);

  const cambiar = (campo) => (e) => setForm({ ...form, [campo]: e.target.value });

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    setErrores({});
    const body = { ...form, fechaNacimiento: form.fechaNacimiento || null };
    try {
      if (id) {
        await api.put(`/api/clientes/${id}`, body);
      } else {
        await api.post('/api/clientes', body);
      }
      if (perfil) {
        setMensaje('Datos actualizados');
      } else {
        navigate('/clientes');
      }
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    }
  };

  if (cargando) return <Cargando />;

  return (
    <>
      <PageHeader
        titulo={perfil ? 'Mi perfil' : id ? 'Editar cliente' : 'Nuevo cliente'}
        subtitulo={perfil ? 'Mantén tus datos de contacto actualizados' : 'Formulario de registro de cliente'}
      />
      <form className="card form narrow" onSubmit={enviar}>
        <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
        <Alerta onClose={() => setError(null)}>{error}</Alerta>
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
          <Campo label="Fecha de nacimiento" error={errores.fechaNacimiento}>
            <input type="date" value={form.fechaNacimiento} onChange={cambiar('fechaNacimiento')} />
          </Campo>
        </div>
        <div className="form-actions">
          {!perfil && (
            <Link to="/clientes" className="btn btn-ghost">
              Cancelar
            </Link>
          )}
          <button className="btn btn-primary">Guardar</button>
        </div>
      </form>
    </>
  );
}
