import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useApi } from '../../hooks/useApi.js';
import { Alerta, Badge, Campo, Cargando, PageHeader, Tabla, Vacio } from '../../components/ui.jsx';
import { dinero, fechaHora } from '../../utils/format.js';
import Icono from '../../components/Icono.jsx';

export default function Movimientos() {
  const { id } = useParams();
  const { esAdmin } = useAuth();
  const [form, setForm] = useState({ tipo: 'ENTRADA', cantidad: 1, motivo: '' });
  const [error, setError] = useState(null);
  const [mensaje, setMensaje] = useState(null);

  const { data, loading, reload } = useApi(async () => {
    const [producto, movimientos] = await Promise.all([
      api.get(`/api/productos/${id}`),
      api.get(`/api/productos/${id}/movimientos`),
    ]);
    return { producto, movimientos };
  }, [id]);

  const registrar = async (e) => {
    e.preventDefault();
    setError(null);
    try {
      await api.post(`/api/productos/${id}/movimientos`, {
        tipo: form.tipo,
        cantidad: Number(form.cantidad),
        motivo: form.motivo || null,
      });
      setMensaje('Movimiento registrado');
      setForm({ tipo: 'ENTRADA', cantidad: 1, motivo: '' });
      reload();
    } catch (err) {
      setError(err.message);
    }
  };

  if (loading || !data) return <Cargando />;
  const { producto, movimientos } = data;

  return (
    <>
      <PageHeader titulo={producto.nombre} subtitulo={`Stock actual: ${producto.stock} · mínimo ${producto.stockMinimo}`}>
        <Link to="/inventario" className="btn btn-ghost">
          <Icono nombre="arrow_back" /> Volver
        </Link>
      </PageHeader>

      <Alerta tipo="success" onClose={() => setMensaje(null)}>{mensaje}</Alerta>
      <Alerta onClose={() => setError(null)}>{error}</Alerta>

      {esAdmin && (
        <form className="card inline-form" onSubmit={registrar}>
          <Campo label="Tipo">
            <select value={form.tipo} onChange={(e) => setForm({ ...form, tipo: e.target.value })}>
              <option value="ENTRADA">Entrada (compra / reposición)</option>
              <option value="SALIDA">Salida (venta / uso / pérdida)</option>
            </select>
          </Campo>
          <Campo label="Cantidad">
            <input type="number" min={1} value={form.cantidad} onChange={(e) => setForm({ ...form, cantidad: e.target.value })} required />
          </Campo>
          <Campo label="Motivo">
            <input value={form.motivo} onChange={(e) => setForm({ ...form, motivo: e.target.value })} placeholder="Ej: Compra a proveedor" />
          </Campo>
          <button className="btn btn-primary">Registrar</button>
        </form>
      )}

      {!movimientos.length ? (
        <Vacio>Sin movimientos registrados.</Vacio>
      ) : (
        <Tabla columnas={['Fecha', 'Tipo', 'Cantidad', 'Precio unit.', 'Total', 'Motivo']}>
          {movimientos.map((m) => (
            <tr key={m.id}>
              <td>{fechaHora(m.fecha)}</td>
              <td>
                <Badge color={m.tipo === 'ENTRADA' ? 'verde' : 'azul'}>{m.tipo}</Badge>
              </td>
              <td>{m.tipo === 'ENTRADA' ? '+' : '-'}{m.cantidad}</td>
              <td>{dinero(m.precioUnitario)}</td>
              <td>{dinero(m.total)}</td>
              <td>
                {m.turnoId ? <Link to={`/turnos/${m.turnoId}`}>{m.motivo}</Link> : m.motivo || <span className="muted">-</span>}
              </td>
            </tr>
          ))}
        </Tabla>
      )}
    </>
  );
}
