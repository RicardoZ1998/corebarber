import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { ROLES } from '../utils/format.js';

const MENU = [
  { to: '/', label: 'Inicio', icono: '🏠', roles: ['ADMIN', 'BARBERO', 'CLIENTE'], end: true },
  { to: '/turnos', label: 'Turnos', icono: '📅', roles: ['ADMIN', 'BARBERO'] },
  { to: '/turnos', label: 'Mis turnos', icono: '📅', roles: ['CLIENTE'] },
  { to: '/turnos/nuevo', label: 'Reservar turno', icono: '✂️', roles: ['ADMIN', 'BARBERO', 'CLIENTE'] },
  { to: '/clientes', label: 'Clientes', icono: '👥', roles: ['ADMIN', 'BARBERO'] },
  { to: '/barberos', label: 'Barberos', icono: '💈', roles: ['ADMIN', 'BARBERO'] },
  { to: '/servicios', label: 'Servicios', icono: '🧔', roles: ['ADMIN'] },
  { to: '/inventario', label: 'Inventario', icono: '📦', roles: ['ADMIN', 'BARBERO'] },
  { to: '/usuarios', label: 'Usuarios', icono: '🔐', roles: ['ADMIN'] },
  { to: '/perfil', label: 'Mi perfil', icono: '👤', roles: ['CLIENTE'] },
];

export default function Layout() {
  const { usuario, logout } = useAuth();
  const navigate = useNavigate();
  const [abierto, setAbierto] = useState(false);

  const salir = () => {
    logout();
    navigate('/login');
  };

  const items = MENU.filter((m) => m.roles.includes(usuario.rol));

  return (
    <div className="app">
      <aside className={`sidebar ${abierto ? 'open' : ''}`}>
        <div className="brand">
          <span className="brand-logo">💈</span>
          <div>
            <strong>CoreBarber</strong>
            <small>Barbería masculina</small>
          </div>
        </div>
        <nav>
          {items.map((item) => (
            <NavLink
              key={item.label}
              to={item.to}
              end={item.end || item.to === '/turnos'}
              className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
              onClick={() => setAbierto(false)}
            >
              <span className="nav-icon">{item.icono}</span>
              {item.label}
            </NavLink>
          ))}
        </nav>
      </aside>

      <div className="main">
        <header className="topbar">
          <button className="btn-icon menu-toggle" onClick={() => setAbierto(!abierto)} aria-label="Menú">
            ☰
          </button>
          <div className="topbar-user">
            <div className="avatar">{usuario.username.slice(0, 1).toUpperCase()}</div>
            <div>
              <strong>{usuario.username}</strong>
              <small>{ROLES[usuario.rol]}</small>
            </div>
            <button className="btn btn-ghost" onClick={salir}>
              Cerrar sesión
            </button>
          </div>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
      {abierto && <div className="backdrop" onClick={() => setAbierto(false)} />}
    </div>
  );
}
