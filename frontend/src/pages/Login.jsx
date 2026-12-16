import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { Alerta, Campo } from '../components/ui.jsx';
import Icono from '../components/Icono.jsx';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ username: '', password: '' });
  const [error, setError] = useState(null);
  const [enviando, setEnviando] = useState(false);

  const enviar = async (e) => {
    e.preventDefault();
    setError(null);
    setEnviando(true);
    try {
      await login(form.username, form.password);
      navigate(location.state?.desde || '/', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-brand">
          <span className="brand-logo big"><Icono nombre="content_cut" /></span>
          <h1>CoreBarber</h1>
          <p className="muted">Gestión de turnos para barbería masculina</p>
        </div>

        <form onSubmit={enviar} className="form">
          <Alerta onClose={() => setError(null)}>{error}</Alerta>
          <Campo label="Usuario">
            <input
              autoFocus
              value={form.username}
              onChange={(e) => setForm({ ...form, username: e.target.value })}
              required
            />
          </Campo>
          <Campo label="Contraseña">
            <input
              type="password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              required
            />
          </Campo>
          <button className="btn btn-primary btn-block" disabled={enviando}>
            {enviando ? 'Ingresando...' : 'Ingresar'}
          </button>
        </form>

        <p className="center muted">
          ¿No tienes cuenta? <Link to="/registro">Regístrate y reserva tu turno</Link>
        </p>

      </div>
    </div>
  );
}
