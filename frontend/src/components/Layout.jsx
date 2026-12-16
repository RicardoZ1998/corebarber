import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { ROLES } from '../utils/format.js';
import Icono from './Icono.jsx';

const MENU = [
  { to: '/', label: 'Inicio', icono: 'home', roles: ['ADMIN', 'BARBERO', 'CLIENTE'], end: true },
  { to: '/turnos', label: 'Turnos', icono: 'calendar_month', roles: ['ADMIN', 'BARBERO'] },
  { to: '/turnos', label: 'Mis turnos', icono: 'calendar_month', roles: ['CLIENTE'] },
  { to: '/turnos/nuevo', label: 'Reservar turno', icono: 'event_available', roles: ['ADMIN', 'BARBERO', 'CLIENTE'] },
  { to: '/clientes', label: 'Clientes', icono: 'group', roles: ['ADMIN', 'BARBERO'] },
  { to: '/barberos', label: 'Barberos', icono: 'face', roles: ['ADMIN', 'BARBERO'] },
  { to: '/servicios', label: 'Servicios', icono: 'content_cut', roles: ['ADMIN'] },
  { to: '/inventario', label: 'Inventario', icono: 'inventory_2', roles: ['ADMIN', 'BARBERO'] },
  { to: '/usuarios', label: 'Usuarios', icono: 'manage_accounts', roles: ['ADMIN'] },
  { to: '/perfil', label: 'Mi perfil', icono: 'person', roles: ['CLIENTE'] },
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
          <span className="brand-logo"><Icono nombre="content_cut" /></span>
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
              <Icono nombre={item.icono} className="nav-icon" />
              {item.label}
            </NavLink>
          ))}
        </nav>
      </aside>

      <div className="main">
        <header className="topbar">
          <button className="btn-icon menu-toggle" onClick={() => setAbierto(!abierto)} aria-label="Menú">
            <Icono nombre="menu" />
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
