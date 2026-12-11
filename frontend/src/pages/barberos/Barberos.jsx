import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Badge, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { DIAS, hora } from '../../utils/format.js';

export default function Barberos() {
  const { esAdmin } = useAuth();
  const [error, setError] = useState(null);
  const { data: barberos, loading, reload } = useApi(() => api.get('/api/barberos'), []);

  const eliminar = async (b) => {
    if (!confirm(`¿Eliminar al barbero ${b.nombreCompleto}?`)) return;
    setError(null);
    try {
      await api.del(`/api/barberos/${b.id}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <>
      <PageHeader titulo="Barberos" subtitulo="Equipo de la barbería y sus horarios de atención">
        {esAdmin && (
          <Link to="/barberos/nuevo" className="btn btn-primary">
            + Nuevo barbero
          </Link>
        )}
      </PageHeader>

      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {loading ? (
        <Cargando />
      ) : !barberos?.length ? (
        <Vacio>No hay barberos registrados.</Vacio>
      ) : (
        <Tabla columnas={['Nombre', 'Especialidad', 'Experiencia', 'Contacto', 'Horario', 'Estado', ...(esAdmin ? ['Acciones'] : [])]}>
          {barberos.map((b) => (
            <tr key={b.id}>
              <td>
                <strong>{b.nombreCompleto}</strong>
              </td>
              <td>{b.especialidad || '-'}</td>
              <td>{b.aniosExperiencia != null ? `${b.aniosExperiencia} años` : '-'}</td>
              <td>
                {b.telefono}
                <div className="muted small">{b.email}</div>
              </td>
              <td className="small">
                {b.horarios.length === 0
                  ? <span className="muted">Sin horario</span>
                  : b.horarios.map((h) => (
                      <div key={h.id}>
                        {DIAS[h.diaSemana].slice(0, 3)} {hora(h.horaInicio)}-{hora(h.horaFin)}
                      </div>
                    ))}
              </td>
              <td>{b.activo ? <Badge color="verde">Activo</Badge> : <Badge>Inactivo</Badge>}</td>
              {esAdmin && (
                <td>
                  <div className="actions">
                    <Link to={`/barberos/${b.id}`} className="btn btn-sm btn-ghost">
                      Editar
                    </Link>
                    <button className="btn btn-sm btn-danger" onClick={() => eliminar(b)}>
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
