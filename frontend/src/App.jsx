import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout.jsx';
import RutaProtegida from './components/RutaProtegida.jsx';
import { useAuth } from './auth/AuthContext.jsx';
import Login from './pages/Login.jsx';
import Registro from './pages/Registro.jsx';
import Inicio from './pages/Inicio.jsx';
import Turnos from './pages/turnos/Turnos.jsx';
import TurnoForm from './pages/turnos/TurnoForm.jsx';
import TurnoDetalle from './pages/turnos/TurnoDetalle.jsx';
import Clientes from './pages/clientes/Clientes.jsx';
import ClienteForm from './pages/clientes/ClienteForm.jsx';
import Barberos from './pages/barberos/Barberos.jsx';
import BarberoForm from './pages/barberos/BarberoForm.jsx';
import Servicios from './pages/servicios/Servicios.jsx';
import ServicioForm from './pages/servicios/ServicioForm.jsx';
import Productos from './pages/inventario/Productos.jsx';
import ProductoForm from './pages/inventario/ProductoForm.jsx';
import Movimientos from './pages/inventario/Movimientos.jsx';
import Usuarios from './pages/usuarios/Usuarios.jsx';
import UsuarioForm from './pages/usuarios/UsuarioForm.jsx';

export default function App() {
  const { usuario } = useAuth();

  return (
    <Routes>
      <Route path="/login" element={usuario ? <Navigate to="/" replace /> : <Login />} />
      <Route path="/registro" element={usuario ? <Navigate to="/" replace /> : <Registro />} />

      <Route element={<RutaProtegida />}>
        <Route element={<Layout />}>
          <Route index element={<Inicio />} />
          <Route path="turnos" element={<Turnos />} />
          <Route path="turnos/nuevo" element={<TurnoForm />} />
          <Route path="turnos/:id" element={<TurnoDetalle />} />
          <Route path="turnos/:id/editar" element={<TurnoForm />} />

          <Route element={<RutaProtegida roles={['CLIENTE']} />}>
            <Route path="perfil" element={<ClienteForm perfil />} />
          </Route>

          <Route element={<RutaProtegida roles={['ADMIN', 'BARBERO']} />}>
            <Route path="clientes" element={<Clientes />} />
            <Route path="barberos" element={<Barberos />} />
            <Route path="inventario" element={<Productos />} />
            <Route path="inventario/:id/movimientos" element={<Movimientos />} />
          </Route>

          <Route element={<RutaProtegida roles={['ADMIN']} />}>
            <Route path="clientes/nuevo" element={<ClienteForm />} />
            <Route path="clientes/:id" element={<ClienteForm />} />
            <Route path="barberos/nuevo" element={<BarberoForm />} />
            <Route path="barberos/:id" element={<BarberoForm />} />
            <Route path="servicios" element={<Servicios />} />
            <Route path="servicios/nuevo" element={<ServicioForm />} />
            <Route path="servicios/:id" element={<ServicioForm />} />
            <Route path="inventario/nuevo" element={<ProductoForm />} />
            <Route path="inventario/:id" element={<ProductoForm />} />
            <Route path="usuarios" element={<Usuarios />} />
            <Route path="usuarios/nuevo" element={<UsuarioForm />} />
            <Route path="usuarios/:id" element={<UsuarioForm />} />
          </Route>
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
