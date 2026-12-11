import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, tokenStorage } from '../api/client.js';

const USER_KEY = 'cb_usuario';
const AuthContext = createContext(null);

function usuarioGuardado() {
  try {
    return tokenStorage.get() ? JSON.parse(localStorage.getItem(USER_KEY)) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [usuario, setUsuario] = useState(usuarioGuardado);

  const guardarSesion = useCallback((respuesta) => {
    tokenStorage.set(respuesta.token);
    localStorage.setItem(USER_KEY, JSON.stringify(respuesta.usuario));
    setUsuario(respuesta.usuario);
    return respuesta.usuario;
  }, []);

  const logout = useCallback(() => {
    tokenStorage.clear();
    localStorage.removeItem(USER_KEY);
    setUsuario(null);
  }, []);

  useEffect(() => {
    window.addEventListener('cb:sesion-expirada', logout);
    return () => window.removeEventListener('cb:sesion-expirada', logout);
  }, [logout]);

  const value = useMemo(() => {
    const rol = usuario?.rol;
    return {
      usuario,
      esAdmin: rol === 'ADMIN',
      esBarbero: rol === 'BARBERO',
      esCliente: rol === 'CLIENTE',
      esPersonal: rol === 'ADMIN' || rol === 'BARBERO',
      tieneRol: (...roles) => roles.includes(rol),
      login: async (username, password) => guardarSesion(await api.post('/api/auth/login', { username, password })),
      registrar: async (datos) => guardarSesion(await api.post('/api/auth/register', datos)),
      logout,
    };
  }, [usuario, guardarSesion, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
