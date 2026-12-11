import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Badge, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { fecha, ROLES } from '../../utils/format.js';

const COLOR_ROL = { ADMIN: 'dorado', BARBERO: 'azul', CLIENTE: 'gris' };

export default function Usuarios() {
  const [error, setError] = useState(null);
  const { data: usuarios, loading, reload } = useApi(() => api.get('/api/usuarios'), []);

  const eliminar = async (u) => {
    if (!confirm(`¿Eliminar el usuario ${u.username}?`)) return;
    setError(null);
    try {
      await api.del(`/api/usuarios/${u.id}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <>
      <PageHeader titulo="Usuarios" subtitulo="Cuentas de acceso al sistema">
        <Link to="/usuarios/nuevo" className="btn btn-primary">
          + Nuevo usuario
        </Link>
      </PageHeader>

      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {loading ? (
        <Cargando />
      ) : !usuarios?.length ? (
        <Vacio>No hay usuarios.</Vacio>
      ) : (
        <Tabla columnas={['Usuario', 'Email', 'Rol', 'Referencia', 'Estado', 'Creado', 'Acciones']}>
          {usuarios.map((u) => (
            <tr key={u.id}>
              <td>
                <strong>{u.username}</strong>
              </td>
              <td>{u.email}</td>
              <td>
                <Badge color={COLOR_ROL[u.rol]}>{ROLES[u.rol]}</Badge>
              </td>
              <td className="muted">{u.referenciaId ? `${u.rol === 'BARBERO' ? 'Barbero' : 'Cliente'} #${u.referenciaId}` : '-'}</td>
              <td>{u.activo ? <Badge color="verde">Activo</Badge> : <Badge>Inactivo</Badge>}</td>
              <td>{fecha(u.fechaCreacion, { dateStyle: 'medium' })}</td>
              <td>
                <div className="actions">
                  <Link to={`/usuarios/${u.id}`} className="btn btn-sm btn-ghost">
                    Editar
                  </Link>
                  <button className="btn btn-sm btn-danger" onClick={() => eliminar(u)}>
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
