package com.corebarber.inventario.service;

import com.corebarber.inventario.dto.MovimientoDto;
import com.corebarber.inventario.dto.ProductoDto;
import com.corebarber.inventario.entity.CategoriaProducto;
import com.corebarber.inventario.entity.MovimientoInventario;
import com.corebarber.inventario.entity.Producto;
import com.corebarber.inventario.entity.TipoMovimiento;
import com.corebarber.inventario.exception.RecursoNoEncontradoException;
import com.corebarber.inventario.exception.ReglaNegocioException;
import com.corebarber.inventario.repository.MovimientoRepository;
import com.corebarber.inventario.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProductoService")
class ProductoServiceTest {

    @Mock ProductoRepository productoRepository;
    @Mock MovimientoRepository movimientoRepository;
    @InjectMocks ProductoService service;

    Producto aceite;

    @BeforeEach
    void preparar() {
        aceite = producto(4L, "Aceite para barba", 10, 3, true);
        when(productoRepository.findById(4L)).thenReturn(Optional.of(aceite));
        when(productoRepository.findByIdParaActualizar(4L)).thenReturn(Optional.of(aceite));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movimientoRepository.save(any(MovimientoInventario.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Producto producto(Long id, String nombre, int stock, int minimo, boolean activo) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setCategoria(CategoriaProducto.BARBA);
        p.setPrecio(new BigDecimal("48000"));
        p.setStock(stock);
        p.setStockMinimo(minimo);
        p.setActivo(activo);
        return p;
    }

    private ProductoDto.Request solicitud(String nombre, Integer stock) {
        return new ProductoDto.Request(nombre, "Marca", CategoriaProducto.BARBA, null, new BigDecimal("48000"), stock, 3, null);
    }

    private MovimientoDto.Request mov(TipoMovimiento tipo, int cantidad) {
        return new MovimientoDto.Request(tipo, cantidad, "motivo", null);
    }

    // ------------------------------------------------------------------ movimientos

    @Test
    @DisplayName("una salida descuenta el stock y congela el precio unitario del momento")
    void salidaDescuenta() {
        var r = service.registrarMovimiento(4L, new MovimientoDto.Request(TipoMovimiento.SALIDA, 4, "Venta en turno #1", 1L));

        assertThat(aceite.getStock()).isEqualTo(6);
        assertThat(r.cantidad()).isEqualTo(4);
        assertThat(r.precioUnitario()).isEqualByComparingTo("48000");
        assertThat(r.total()).isEqualByComparingTo("192000");
        assertThat(r.turnoId()).isEqualTo(1L);

        aceite.setPrecio(new BigDecimal("99999")); // un cambio posterior de precio no altera lo ya vendido
        assertThat(r.precioUnitario()).isEqualByComparingTo("48000");
    }

    @Test
    @DisplayName("una entrada suma al stock")
    void entradaSuma() {
        service.registrarMovimiento(4L, mov(TipoMovimiento.ENTRADA, 5));

        assertThat(aceite.getStock()).isEqualTo(15);
    }

    @Test
    @DisplayName("se puede vender todo el stock, pero no más")
    void limiteDeStock() {
        service.registrarMovimiento(4L, mov(TipoMovimiento.SALIDA, 10));
        assertThat(aceite.getStock()).isZero();

        assertThatThrownBy(() -> service.registrarMovimiento(4L, mov(TipoMovimiento.SALIDA, 1)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Stock insuficiente");
    }

    @Test
    @DisplayName("una salida mayor al stock se rechaza sin tocar el stock ni registrar el movimiento")
    void stockInsuficiente() {
        assertThatThrownBy(() -> service.registrarMovimiento(4L, mov(TipoMovimiento.SALIDA, 11)))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getMessage()).contains("Disponible: 10");
                });
        assertThat(aceite.getStock()).isEqualTo(10);
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("un producto inactivo no se vende, pero sí admite entradas")
    void productoInactivo() {
        aceite.setActivo(false);

        assertThatThrownBy(() -> service.registrarMovimiento(4L, mov(TipoMovimiento.SALIDA, 1)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("inactivo");
        service.registrarMovimiento(4L, mov(TipoMovimiento.ENTRADA, 1));
        assertThat(aceite.getStock()).isEqualTo(11);
    }

    @Test
    @DisplayName("los movimientos bloquean la fila del producto para que ventas simultáneas no pasen del stock")
    void usaBloqueoPesimista() {
        service.registrarMovimiento(4L, mov(TipoMovimiento.SALIDA, 1));

        verify(productoRepository).findByIdParaActualizar(4L);
    }

    @Test
    @DisplayName("un producto inexistente da 404")
    void inexistente() {
        when(productoRepository.findByIdParaActualizar(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrarMovimiento(99L, mov(TipoMovimiento.SALIDA, 1)))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ------------------------------------------------------------------ crear / actualizar / eliminar

    @Test
    @DisplayName("el stock inicial se registra como una entrada, para que el historial cuadre")
    void stockInicial() {
        var r = service.crear(solicitud("Cera nueva", 8));

        assertThat(r.stock()).isEqualTo(8);
        var movimiento = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(movimiento.capture());
        assertThat(movimiento.getValue().getTipo()).isEqualTo(TipoMovimiento.ENTRADA);
        assertThat(movimiento.getValue().getCantidad()).isEqualTo(8);
        assertThat(movimiento.getValue().getMotivo()).isEqualTo("Stock inicial");
    }

    @Test
    @DisplayName("sin stock inicial no se crea ningún movimiento")
    void sinStockInicial() {
        assertThat(service.crear(solicitud("Cera nueva", null)).stock()).isZero();
        assertThat(service.crear(solicitud("Cera nueva 2", 0)).stock()).isZero();

        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("rechaza un nombre repetido (409)")
    void nombreRepetido() {
        when(productoRepository.existsByNombreIgnoreCase("Aceite para barba")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(solicitud("Aceite para barba", 1)))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("actualizar un producto no modifica su stock (solo los movimientos lo hacen)")
    void actualizarNoTocaElStock() {
        var r = service.actualizar(4L, new ProductoDto.Request("Aceite premium", "Marca", CategoriaProducto.BARBA, null,
                new BigDecimal("50000"), 9999, 2, false));

        assertThat(r.stock()).isEqualTo(10);
        assertThat(r.nombre()).isEqualTo("Aceite premium");
        assertThat(r.activo()).isFalse();
    }

    @Test
    @DisplayName("no se elimina un producto con ventas registradas; sin ventas sí")
    void eliminar() {
        when(movimientoRepository.existsByProductoIdAndTurnoIdIsNotNull(4L)).thenReturn(true);
        assertThatThrownBy(() -> service.eliminar(4L))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).contains("desactivarlo");
                });
        verify(productoRepository, never()).delete(any());

        when(movimientoRepository.existsByProductoIdAndTurnoIdIsNotNull(4L)).thenReturn(false);
        service.eliminar(4L);
        verify(productoRepository).delete(aceite);
    }

    // ------------------------------------------------------------------ consultas

    @Test
    @DisplayName("marca el producto como bajo stock cuando llega al mínimo")
    void bajoStock() {
        assertThat(service.obtener(4L).bajoStock()).isFalse();

        aceite.setStock(3);
        assertThat(service.obtener(4L).bajoStock()).as("stock igual al mínimo").isTrue();
        aceite.setStock(0);
        assertThat(service.obtener(4L).bajoStock()).isTrue();
    }

    @Test
    @DisplayName("el listado elige la consulta según los filtros")
    void listados() {
        when(productoRepository.findBajoStock()).thenReturn(List.of(aceite));
        when(productoRepository.buscar("aceite")).thenReturn(List.of(aceite));
        when(productoRepository.findAll(any(Sort.class))).thenReturn(List.of(aceite));

        assertThat(service.listar(null, true)).hasSize(1);
        verify(productoRepository).findBajoStock();
        assertThat(service.listar(" aceite ", false)).hasSize(1);
        verify(productoRepository).buscar("aceite");
        assertThat(service.listar("  ", false)).hasSize(1);
        verify(productoRepository).findAll(any(Sort.class));
    }

    @Test
    @DisplayName("sin turnoId lista los últimos movimientos; con turnoId, solo los de ese turno")
    void movimientosPorTurno() {
        when(movimientoRepository.findByTurnoIdOrderByFechaDesc(3L)).thenReturn(List.of());
        when(movimientoRepository.findTop100ByOrderByFechaDesc()).thenReturn(List.of());

        service.movimientos(3L);
        service.movimientos(null);

        verify(movimientoRepository).findByTurnoIdOrderByFechaDesc(3L);
        verify(movimientoRepository).findTop100ByOrderByFechaDesc();
    }
}
