import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, query } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Badge, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { CATEGORIAS, dinero } from '../../utils/format.js';

export default function Productos() {
  const { esAdmin } = useAuth();
  const [busqueda, setBusqueda] = useState('');
  const [filtros, setFiltros] = useState({ q: '', bajoStock: false });
  const [error, setError] = useState(null);
  const { data: productos, loading, reload } = useApi(
    () => api.get('/api/productos' + query({ q: filtros.q, bajoStock: filtros.bajoStock || null })),
    [filtros.q, filtros.bajoStock],
  );

  const eliminar = async (p) => {
    if (!confirm(`¿Eliminar el producto "${p.nombre}"?`)) return;
    setError(null);
    try {
      await api.del(`/api/productos/${p.id}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <>
      <PageHeader titulo="Inventario" subtitulo="Productos de cuidado masculino a la venta">
        {esAdmin && (
          <Link to="/inventario/nuevo" className="btn btn-primary">
            + Nuevo producto
          </Link>
        )}
      </PageHeader>

      <form
        className="filters card"
        onSubmit={(e) => {
          e.preventDefault();
          setFiltros({ ...filtros, q: busqueda });
        }}
      >
        <input
          className="grow"
          placeholder="Buscar por nombre o marca..."
          value={busqueda}
          onChange={(e) => setBusqueda(e.target.value)}
        />
        <button className="btn btn-ghost">Buscar</button>
        <label className="checkbox">
          <input
            type="checkbox"
            checked={filtros.bajoStock}
            onChange={(e) => setFiltros({ ...filtros, bajoStock: e.target.checked })}
          />
          Solo bajo stock
        </label>
      </form>

      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {loading ? (
        <Cargando />
      ) : !productos?.length ? (
        <Vacio>No hay productos.</Vacio>
      ) : (
        <Tabla columnas={['Producto', 'Categoría', 'Precio', 'Stock', 'Estado', ...(esAdmin ? ['Acciones'] : [])]}>
          {productos.map((p) => (
            <tr key={p.id}>
              <td>
                <strong>{p.nombre}</strong>
                <div className="muted small">{p.marca}</div>
              </td>
              <td>{CATEGORIAS[p.categoria]}</td>
              <td className="price">{dinero(p.precio)}</td>
              <td>
                <Badge color={p.bajoStock ? 'rojo' : 'verde'}>{p.stock}</Badge>
                <span className="muted small"> mín. {p.stockMinimo}</span>
              </td>
              <td>{p.activo ? <Badge color="verde">Activo</Badge> : <Badge>Inactivo</Badge>}</td>
              {esAdmin && (
                <td>
                  <div className="actions">
                    <Link to={`/inventario/${p.id}/movimientos`} className="btn btn-sm btn-ghost">
                      Movimientos
                    </Link>
                    <Link to={`/inventario/${p.id}`} className="btn btn-sm btn-ghost">
                      Editar
                    </Link>
                    <button className="btn btn-sm btn-danger" onClick={() => eliminar(p)}>
                      Eliminar
                    </button>
                  </div>
                </td>
              )}
            </tr>
          ))}
        </Tabla>
      )}
    </>
  );
}
