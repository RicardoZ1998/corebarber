import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { Alerta, Campo } from '../components/ui.jsx';
import Icono from '../components/Icono.jsx';

const INICIAL = { nombres: '', apellidos: '', telefono: '', email: '', username: '', password: '', confirmar: '' };

export default function Registro() {
  const { registrar } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState(INICIAL);
  const [error, setError] = useState(null);
  const [errores, setErrores] = useState({});
  const [enviando, setEnviando] = useState(false);

  const cambiar = (campo) => (e) => setForm({ ...form, [campo]: e.target.value });

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    setErrores({});
    if (form.password !== form.confirmar) {
      setErrores({ confirmar: 'Las contraseñas no coinciden' });
      return;
    }
    setEnviando(true);
    try {
      const { confirmar, ...datos } = form;
      await registrar(datos);
      navigate('/turnos/nuevo', { replace: true });
    } catch (err) {
      setError(err.message);
      setErrores(err.errors || {});
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card wide">
        <div className="auth-brand">
          <span className="brand-logo big"><Icono nombre="content_cut" /></span>
          <h1>Crea tu cuenta</h1>
          <p className="muted">Reserva tu corte en segundos</p>
        </div>

        <form onSubmit={enviar} className="form">
          <Alerta onClose={() => setError(null)}>{error}</Alerta>
          <div className="grid-2">
            <Campo label="Nombres" error={errores.nombres}>
              <input value={form.nombres} onChange={cambiar('nombres')} required />
            </Campo>
            <Campo label="Apellidos" error={errores.apellidos}>
              <input value={form.apellidos} onChange={cambiar('apellidos')} required />
            </Campo>
            <Campo label="Teléfono" error={errores.telefono}>
              <input value={form.telefono} onChange={cambiar('telefono')} required placeholder="3001234567" />
            </Campo>
            <Campo label="Email" error={errores.email}>
              <input type="email" value={form.email} onChange={cambiar('email')} required />
            </Campo>
            <Campo label="Usuario" error={errores.username}>
              <input value={form.username} onChange={cambiar('username')} required minLength={4} />
            </Campo>
            <span />
            <Campo label="Contraseña" error={errores.password}>
              <input type="password" value={form.password} onChange={cambiar('password')} required minLength={6} />
            </Campo>
            <Campo label="Confirmar contraseña" error={errores.confirmar}>
              <input type="password" value={form.confirmar} onChange={cambiar('confirmar')} required />
            </Campo>
          </div>
          <button className="btn btn-primary btn-block" disabled={enviando}>
            {enviando ? 'Creando cuenta...' : 'Registrarme'}
          </button>
        </form>

        <p className="center muted">
          ¿Ya tienes cuenta? <Link to="/login">Inicia sesión</Link>
        </p>
      </div>
    </div>
  );
}
