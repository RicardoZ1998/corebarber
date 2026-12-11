package com.corebarber.auth.controller;

import com.corebarber.auth.dto.UsuarioDto;
import com.corebarber.auth.service.UsuarioService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    public List<UsuarioDto.Response> listar() {
        return usuarioService.listar();
    }

    @GetMapping("/{id}")
    public UsuarioDto.Response obtener(@PathVariable Long id) {
        return usuarioService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto.Response crear(@Valid @RequestBody UsuarioDto.Request request) {
        return usuarioService.crear(request);
    }

    @PutMapping("/{id}")
    public UsuarioDto.Response actualizar(@PathVariable Long id, @Valid @RequestBody UsuarioDto.Request request,
                                          @Parameter(hidden = true)
                                          @RequestHeader(value = "X-User-Id", required = false) Long usuarioActualId) {
        return usuarioService.actualizar(id, request, usuarioActualId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id,
                         @Parameter(hidden = true)
                         @RequestHeader(value = "X-User-Id", required = false) Long usuarioActualId) {
        usuarioService.eliminar(id, usuarioActualId);
    }
}
