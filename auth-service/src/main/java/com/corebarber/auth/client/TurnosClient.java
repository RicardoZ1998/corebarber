package com.corebarber.auth.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "turnos-service")
public interface TurnosClient {

    @PostMapping("/api/clientes")
    ClienteResponse crearCliente(@RequestBody ClienteRequest request);

    /** Compensación del registro: deshace la creación del cliente si no se pudo crear el usuario. */
    @DeleteMapping("/api/clientes/{id}")
    void eliminarCliente(@PathVariable("id") Long id);

    record ClienteRequest(String nombres, String apellidos, String telefono, String email) {
    }

    record ClienteResponse(Long id, String nombreCompleto, String email) {
    }
}
