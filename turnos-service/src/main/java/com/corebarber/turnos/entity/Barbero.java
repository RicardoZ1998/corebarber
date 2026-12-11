package com.corebarber.turnos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "barbero")
@Getter
@Setter
@NoArgsConstructor
public class Barbero {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombres;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(nullable = false, length = 20)
    private String telefono;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(length = 120)
    private String especialidad;

    private Integer aniosExperiencia;

    @Column(nullable = false)
    private boolean activo = true;

    @OneToMany(mappedBy = "barbero", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<HorarioBarbero> horarios = new ArrayList<>();

    @OneToMany(mappedBy = "barbero")
    private List<Turno> turnos = new ArrayList<>();

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }
}
