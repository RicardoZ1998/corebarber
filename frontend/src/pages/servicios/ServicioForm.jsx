import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { Alerta, Campo, Cargando, PageHeader } from '../../components/ui.jsx';

const VACIO = { nombre: '', descripcion: '', precio: '', duracionMinutos: 30, activo: true };

export default function ServicioForm() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [form, setForm] = useState(VACIO);
  const [cargando, setCargando] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});

  useEffect(() => {
    if (!id) return;
    api
      .get(`/api/servicios/${id}`)
      .then((s) => setForm({ ...s, descripcion: s.descripcion ?? '' }))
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
      nombre: form.nombre,
      descripcion: form.descripcion || null,
      precio: Number(form.precio),
      duracionMinutos: Number(form.duracionMinutos),
      activo: form.activo,
    };
    try {
      if (id) await api.put(`/api/servicios/${id}`, body);
      else await api.post('/api/servicios', body);
      navigate('/servicios');
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    }
  };

  if (cargando) return <Cargando />;

  return (
    <>
      <PageHeader titulo={id ? 'Editar servicio' : 'Nuevo servicio'} />
      <form className="card form narrow" onSubmit={enviar}>
        <Alerta onClose={() => setError(null)}>{error}</Alerta>
        <Campo label="Nombre" error={errores.nombre}>
          <input value={form.nombre} onChange={cambiar('nombre')} required placeholder="Ej: Fade / Degradado" />
        </Campo>
        <Campo label="Descripción" error={errores.descripcion}>
          <textarea rows={2} value={form.descripcion} onChange={cambiar('descripcion')} maxLength={255} />
        </Campo>
        <div className="grid-2">
          <Campo label="Precio (COP)" error={errores.precio}>
            <input type="number" min={1} step={500} value={form.precio} onChange={cambiar('precio')} required />
          </Campo>
          <Campo label="Duración (minutos)" error={errores.duracionMinutos}>
            <input type="number" min={10} max={240} step={5} value={form.duracionMinutos} onChange={cambiar('duracionMinutos')} required />
          </Campo>
        </div>
        <label className="checkbox">
          <input type="checkbox" checked={form.activo} onChange={cambiar('activo')} /> Disponible para reservas
        </label>
        <div className="form-actions">
          <Link to="/servicios" className="btn btn-ghost">
            Cancelar
          </Link>
          <button className="btn btn-primary">Guardar</button>
        </div>
      </form>
    </>
  );
}
