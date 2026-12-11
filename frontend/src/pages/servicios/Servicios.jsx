import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Badge, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { dinero } from '../../utils/format.js';

export default function Servicios() {
  const [error, setError] = useState(null);
  const { data: servicios, loading, reload } = useApi(() => api.get('/api/servicios'), []);

  const eliminar = async (s) => {
    if (!confirm(`¿Eliminar el servicio "${s.nombre}"?`)) return;
    setError(null);
    try {
      await api.del(`/api/servicios/${s.id}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <>
      <PageHeader titulo="Servicios" subtitulo="Catálogo de cortes y servicios de la barbería">
        <Link to="/servicios/nuevo" className="btn btn-primary">
          + Nuevo servicio
        </Link>
      </PageHeader>

      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {loading ? (
        <Cargando />
      ) : !servicios?.length ? (
        <Vacio>No hay servicios registrados.</Vacio>
      ) : (
        <Tabla columnas={['Servicio', 'Descripción', 'Duración', 'Precio', 'Estado', 'Acciones']}>
          {servicios.map((s) => (
            <tr key={s.id}>
              <td>
                <strong>{s.nombre}</strong>
              </td>
              <td className="muted">{s.descripcion || '-'}</td>
              <td>{s.duracionMinutos} min</td>
              <td className="price">{dinero(s.precio)}</td>
              <td>{s.activo ? <Badge color="verde">Activo</Badge> : <Badge>Inactivo</Badge>}</td>
              <td>
                <div className="actions">
                  <Link to={`/servicios/${s.id}`} className="btn btn-sm btn-ghost">
                    Editar
                  </Link>
                  <button className="btn btn-sm btn-danger" onClick={() => eliminar(s)}>
                    Eliminar
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </Tabla>
      )}
    </>
  );
}
