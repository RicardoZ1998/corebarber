import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { Alerta, Campo, Cargando, PageHeader } from '../../components/ui.jsx';
import { CATEGORIAS } from '../../utils/format.js';

const VACIO = { nombre: '', marca: '', categoria: 'CABELLO', descripcion: '', precio: '', stock: 0, stockMinimo: 5, activo: true };

export default function ProductoForm() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [form, setForm] = useState(VACIO);
  const [cargando, setCargando] = useState(Boolean(id));
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});

  useEffect(() => {
    if (!id) return;
    api
      .get(`/api/productos/${id}`)
      .then((p) => setForm({ ...p, marca: p.marca ?? '', descripcion: p.descripcion ?? '' }))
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
      marca: form.marca || null,
      categoria: form.categoria,
      descripcion: form.descripcion || null,
      precio: Number(form.precio),
      stock: Number(form.stock),
      stockMinimo: Number(form.stockMinimo),
      activo: form.activo,
    };
    try {
      if (id) await api.put(`/api/productos/${id}`, body);
      else await api.post('/api/productos', body);
      navigate('/inventario');
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    }
  };

  if (cargando) return <Cargando />;

  return (
    <>
      <PageHeader titulo={id ? 'Editar producto' : 'Nuevo producto'} />
      <form className="card form narrow" onSubmit={enviar}>
        <Alerta onClose={() => setError(null)}>{error}</Alerta>
        <div className="grid-2">
          <Campo label="Nombre" error={errores.nombre}>
            <input value={form.nombre} onChange={cambiar('nombre')} required />
          </Campo>
          <Campo label="Marca" error={errores.marca}>
            <input value={form.marca} onChange={cambiar('marca')} />
          </Campo>
          <Campo label="Categoría" error={errores.categoria}>
            <select value={form.categoria} onChange={cambiar('categoria')}>
              {Object.entries(CATEGORIAS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </select>
          </Campo>
          <Campo label="Precio de venta (COP)" error={errores.precio}>
            <input type="number" min={1} step={500} value={form.precio} onChange={cambiar('precio')} required />
          </Campo>
          {id ? (
            <Campo label="Stock actual" ayuda="Se modifica registrando movimientos">
              <input value={form.stock} disabled />
            </Campo>
          ) : (
            <Campo label="Stock inicial" error={errores.stock}>
              <input type="number" min={0} value={form.stock} onChange={cambiar('stock')} />
            </Campo>
          )}
          <Campo label="Stock mínimo" error={errores.stockMinimo}>
            <input type="number" min={0} value={form.stockMinimo} onChange={cambiar('stockMinimo')} required />
          </Campo>
        </div>
        <Campo label="Descripción" error={errores.descripcion}>
          <textarea rows={2} value={form.descripcion} onChange={cambiar('descripcion')} maxLength={255} />
        </Campo>
        <label className="checkbox">
          <input type="checkbox" checked={form.activo} onChange={cambiar('activo')} /> Activo (disponible para la venta)
        </label>
        <div className="form-actions">
          <Link to="/inventario" className="btn btn-ghost">
            Cancelar
          </Link>
          <button className="btn btn-primary">Guardar</button>
        </div>
      </form>
    </>
  );
}
