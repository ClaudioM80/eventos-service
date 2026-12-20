package com.duoc.eventos_service.controller;

import com.duoc.eventos_service.model.Compra;
import com.duoc.eventos_service.model.Evento;
import com.duoc.eventos_service.model.Ticket;
import com.duoc.eventos_service.repository.CompraRepository;
import com.duoc.eventos_service.repository.EventoRepository;
import com.duoc.eventos_service.repository.TicketRepository;
import com.duoc.eventos_service.service.AwsS3Service;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api")
public class EventoController {

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private CompraRepository compraRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private AwsS3Service awsS3Service;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    private final String BUCKET_NAME = "eventos-cm-2026";

    @GetMapping("/eventos")
    public List<Evento> listarEventos() {
        return eventoRepository.findAll();
    }

    @PostMapping("/eventos")
    public ResponseEntity<?> agregarEvento(@RequestBody Evento evento) {
        try {
            Evento guardado = eventoRepository.save(evento);
            return ResponseEntity.ok(guardado);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @PostMapping("/compras")
    public ResponseEntity<?> comprarEntradas(@RequestBody CompraRequest request) {
        try {
            Evento evento = eventoRepository.findById(request.getEventoId())
                    .orElseThrow(() -> new RuntimeException("Evento no encontrado"));

            double total = evento.getPrecio() * request.getCantidad();

            Compra compra = new Compra();
            compra.setEvento(evento);
            compra.setCantidad(request.getCantidad());
            compra.setPrecioUnitario(evento.getPrecio());
            compra.setPrecioTotal(total);

            compraRepository.save(compra);
            return ResponseEntity.ok(compra);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    static class CompraRequest {
        private Long eventoId;
        private Integer cantidad;

        public Long getEventoId() { return eventoId; }
        public void setEventoId(Long eventoId) { this.eventoId = eventoId; }
        public Integer getCantidad() { return cantidad; }
        public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
    }

    @GetMapping("/resumen/descargar/{idCompra}")
    public ResponseEntity<ByteArrayResource> descargarResumen(@PathVariable Long idCompra, Principal principal) {
        Compra compra = compraRepository.findById(idCompra)
                .orElseThrow(() -> new RuntimeException("Compra no encontrada con ID: " + idCompra));

        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Document document = new Document();
            PdfWriter.getInstance(document, baos);
            document.open();
            document.add(new Paragraph("=== TICKET DE COMPRA ==="));
            document.add(new Paragraph("ID Compra: " + compra.getId()));
            document.add(new Paragraph("Evento: " + compra.getEvento().getNombre()));
            document.add(new Paragraph("Cantidad de entradas: " + compra.getCantidad()));
            document.add(new Paragraph("Precio unitario: $" + compra.getPrecioUnitario()));
            document.add(new Paragraph("Total pagado: $" + compra.getPrecioTotal()));
            document.add(new Paragraph("¡Gracias por tu compra!"));
            document.close();
            byte[] pdfBytes = baos.toByteArray();

            String fileName = "ticket_" + idCompra + ".pdf";
            String usuarioReal = (principal != null) ? principal.getName() : "invitado";
            String s3Key = "evento" + compra.getEvento().getId() + "/" + usuarioReal + "/" + fileName;

            MultipartFile multipartFile = new MockMultipartFile(fileName, fileName, "application/pdf", pdfBytes);
            awsS3Service.upload(BUCKET_NAME, s3Key, multipartFile);

            ByteArrayResource resource = new ByteArrayResource(pdfBytes);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + fileName)
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(resource);

        } catch (Exception e) {
            throw new RuntimeException("Error generando y subiendo el PDF: " + e.getMessage(), e);
        }
    }

    @GetMapping("/test-seguro")
    @PreAuthorize("hasRole('consulta')")
    public String probarSeguridad() {
        return "¡Acceso concedido! Tienes el rol de consulta.";
    }

    @PutMapping("/eventos/{id}")
    public ResponseEntity<?> actualizarEvento(@PathVariable Long id, @RequestBody Evento eventoActualizado) {
        try {
            Evento evento = eventoRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Evento no encontrado"));

            evento.setNombre(eventoActualizado.getNombre());
            evento.setPrecio(eventoActualizado.getPrecio());

            return ResponseEntity.ok(eventoRepository.save(evento));
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @DeleteMapping("/eventos/{id}")
    public ResponseEntity<?> eliminarEvento(@PathVariable Long id) {
        try {
            if (!eventoRepository.existsById(id)) {
                return ResponseEntity.status(404).body("Evento no encontrado");
            }
            eventoRepository.deleteById(id);
            return ResponseEntity.ok("Evento eliminado correctamente");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/resumen/usuario")
    public ResponseEntity<?> listarTicketsPorUsuario(Principal principal) {
        String usuarioReal = (principal != null) ? principal.getName() : "invitado";
        return ResponseEntity.ok("Listando tickets del usuario: " + usuarioReal);
    }

    @GetMapping("/eventos/{id}/estadisticas")
    public ResponseEntity<?> estadisticasEvento(@PathVariable Long id) {
        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Evento no encontrado"));

        long totalCompras = compraRepository.findAll().stream()
                .filter(c -> c.getEvento().getId().equals(id))
                .count();

        return ResponseEntity.ok("El evento " + evento.getNombre() + " tiene " + totalCompras + " compras realizadas.");
    }

    // ==========================================
    // ENDPOINT PRODUCTOR (Asíncrono)
    // ==========================================
    @PostMapping("/tickets/procesar/{idCompra}")
    public ResponseEntity<?> solicitarTicketAsincrono(@PathVariable Long idCompra, Principal principal) {
        try {
            Compra compra = compraRepository.findById(idCompra)
                    .orElseThrow(() -> new RuntimeException("Compra no encontrada con ID: " + idCompra));

            String usuarioReal = (principal != null) ? principal.getName() : "invitado";

            Map<String, Object> mensaje = new HashMap<>();
            mensaje.put("idCompra", idCompra);
            mensaje.put("usuario", usuarioReal);
            mensaje.put("eventoId", compra.getEvento().getId());
            mensaje.put("nombreEvento", compra.getEvento().getNombre());
            mensaje.put("cantidad", compra.getCantidad());
            mensaje.put("precioUnitario", compra.getPrecioUnitario());
            mensaje.put("precioTotal", compra.getPrecioTotal());

            rabbitTemplate.convertAndSend(
                    com.duoc.eventos_service.config.RabbitMQConfig.EXCHANGE_NAME,
                    com.duoc.eventos_service.config.RabbitMQConfig.ROUTING_KEY,
                    mensaje
            );

            return ResponseEntity.ok("Solicitud de ticket recibida. El PDF se está generando en segundo plano.");

        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error al solicitar el ticket: " + e.getMessage());
        }
    }

    // ==========================================
    // CRUD TICKETS (Fix #5 - profesor)
    // ==========================================

    @GetMapping("/tickets")
    public List<Ticket> listarTickets() {
        return ticketRepository.findAll();
    }

    @GetMapping("/tickets/{id}")
    public ResponseEntity<?> obtenerTicket(@PathVariable Long id) {
        Optional<Ticket> opt = ticketRepository.findById(id);
        if (opt.isPresent()) {
            return ResponseEntity.ok(opt.get());
        }
        return ResponseEntity.status(404).body("Ticket no encontrado");
    }

    @PostMapping("/tickets")
    public ResponseEntity<?> crearTicket(@RequestBody Ticket ticket) {
        try {
            return ResponseEntity.ok(ticketRepository.save(ticket));
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @PutMapping("/tickets/{id}")
    public ResponseEntity<?> actualizarTicket(@PathVariable Long id, @RequestBody Ticket ticketActualizado) {
        Optional<Ticket> opt = ticketRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.status(404).body("Ticket no encontrado");
        }
        try {
            Ticket ticket = opt.get();
            if (ticketActualizado.getUsuario() != null) ticket.setUsuario(ticketActualizado.getUsuario());
            if (ticketActualizado.getNombreEvento() != null) ticket.setNombreEvento(ticketActualizado.getNombreEvento());
            if (ticketActualizado.getCantidad() != null) ticket.setCantidad(ticketActualizado.getCantidad());
            if (ticketActualizado.getPrecioTotal() != null) ticket.setPrecioTotal(ticketActualizado.getPrecioTotal());
            if (ticketActualizado.getEstado() != null) ticket.setEstado(ticketActualizado.getEstado());
            return ResponseEntity.ok(ticketRepository.save(ticket));
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @DeleteMapping("/tickets/{id}")
    public ResponseEntity<?> eliminarTicket(@PathVariable Long id) {
        try {
            if (!ticketRepository.existsById(id)) {
                return ResponseEntity.status(404).body("Ticket no encontrado");
            }
            ticketRepository.deleteById(id);
            return ResponseEntity.ok("Ticket eliminado correctamente");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }
}