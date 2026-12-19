package com.duoc.consumidor.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.Serializable;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true) // <-- ESTO ES LA MAGIA: ignora datos extra
public class TicketMessage implements Serializable {
    private Integer idCompra;
    private String usuario;
    private Integer eventoId;
    private String nombreEvento;
    private Integer cantidad;
    private Double precioUnitario; // <-- Agregamos el campo que faltaba
    private Double precioTotal;
}