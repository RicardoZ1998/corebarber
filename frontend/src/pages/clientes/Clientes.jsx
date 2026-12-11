import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, query } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { fecha } from '../../utils/format.js';

export default function Clientes() {
  const { esAdmin } = useAuth();
  const [busqueda, setBusqueda] = useState('');
  const [q, setQ] = useState('');
  const [error, setError] = useState(null);
  const [mensaje, setMensaje] = useState(null);
  const { data: clientes, loading, reload } = useApi(() => api.get('/api/clientes' + query({ q })), [q]);

  const eliminar = async (c) => {
    if (!confirm(`¿Eliminar al cliente ${c.nombreCompleto}?`)) return;
    setError(null);
    try {
      await api.del(`/api/clientes/${c.id}`);
      setMensaje('Cliente eliminado');
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <>
      <PageHeader titulo="Clientes" subtitulo="Clientes registrados en la barbería">
        {esAdmin && (
          <Link to="/clientes/nuevo" className="btn btn-primary">
            + Nuevo cliente
          </Link>
        )}
      </PageHeader>

      <form
        className="filters card"
        onSubmit={(e) => {
          e.preventDefault();
          setQ(busqueda);
        }}
      >
        <input
          className="grow"
          placeholder="Buscar por nombre, email o teléfono..."
          value={busqueda}
          onChange={(e) => setBusqueda(e.target.value)}
        />
        <button className="btn btn-ghost">Buscar</button>
      </form>

      <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {loading ? (
        <Cargando />
      ) : !clientes?.length ? (
        <Vacio>No se encontraron clientes.</Vacio>
      ) : (
        <Tabla columnas={['#', 'Nombre', 'Teléfono', 'Email', 'Nacimiento', 'Registro', ...(esAdmin ? ['Acciones'] : [])]}>
          {clientes.map((c) => (
            <tr key={c.id}>
              <td className="muted">{c.id}</td>
              <td>{c.nombreCompleto}</td>
              <td>{c.telefono}</td>
              <td>{c.email}</td>
              <td>{c.fechaNacimiento ? fecha(c.fechaNacimiento, { dateStyle: 'medium' }) : '-'}</td>
              <td>{fecha(c.fechaRegistro, { dateStyle: 'medium' })}</td>
              {esAdmin && (
                <td>
                  <div className="actions">
                    <Link to={`/clientes/${c.id}`} className="btn btn-sm btn-ghost">
                      Editar
                    </Link>
                    <button className="btn btn-sm btn-danger" onClick={() => eliminar(c)}>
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
