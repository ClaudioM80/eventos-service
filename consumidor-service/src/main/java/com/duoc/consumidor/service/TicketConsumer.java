package com.duoc.consumidor.service;

import com.duoc.consumidor.config.RabbitMQConfig;
import com.duoc.consumidor.dto.TicketMessage;
import com.duoc.consumidor.model.Ticket;
import com.duoc.consumidor.repository.TicketRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Service
public class TicketConsumer {

    @Autowired
    private AwsS3Service awsS3Service;

    @Autowired
    private TicketRepository ticketRepository;

    private final String BUCKET_NAME = "eventos-cm-2026";
    private final ObjectMapper objectMapper;

    public TicketConsumer() {
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    public void recibirMensaje(Message message) {
        System.out.println("=========================================");
        System.out.println("📥 MENSAJE RECIBIDO EN EL CONSUMIDOR");

        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        System.out.println("📄 Payload crudo recibido: " + json);

        try {
            // 1. Parsear JSON a DTO
            TicketMessage mensaje = objectMapper.readValue(json, TicketMessage.class);
            System.out.println("Compra ID: " + mensaje.getIdCompra());

            // 2. Generar PDF
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Document document = new Document();
            PdfWriter.getInstance(document, baos);
            document.open();
            document.add(new Paragraph("=== TICKET DE COMPRA ==="));
            document.add(new Paragraph("ID Compra: " + mensaje.getIdCompra()));
            document.add(new Paragraph("Evento: " + mensaje.getNombreEvento()));
            document.add(new Paragraph("Cantidad de entradas: " + mensaje.getCantidad()));
            document.add(new Paragraph("Total pagado: $" + mensaje.getPrecioTotal()));
            document.add(new Paragraph("¡Gracias por tu compra!"));
            document.close();
            byte[] pdfBytes = baos.toByteArray();

            // 3. Preparar archivo para S3
            String fileName = "ticket_" + mensaje.getIdCompra() + ".pdf";
            String s3Key = "evento" + mensaje.getEventoId() + "/" + mensaje.getUsuario() + "/" + fileName;
            MultipartFile multipartFile = new MockMultipartFile(fileName, fileName, "application/pdf", pdfBytes);

            // 4. Subir a S3
            awsS3Service.upload(BUCKET_NAME, s3Key, multipartFile);
            System.out.println("☁️  PDF subido a S3: " + s3Key);

            // 5. Persistir en BD
            Ticket ticket = new Ticket();
            ticket.setIdCompra(mensaje.getIdCompra() != null ? mensaje.getIdCompra().longValue() : null);
            ticket.setUsuario(mensaje.getUsuario());
            ticket.setEventoId(mensaje.getEventoId() != null ? mensaje.getEventoId().longValue() : null);
            ticket.setNombreEvento(mensaje.getNombreEvento());
            ticket.setCantidad(mensaje.getCantidad());
            ticket.setPrecioTotal(mensaje.getPrecioTotal());
            ticket.setS3Key(s3Key);
            ticket.setEstado("PROCESADO");
            ticket.setFechaProcesado(LocalDateTime.now());
            Ticket guardado = ticketRepository.save(ticket);

            System.out.println("💾 Ticket persistido en BD con ID: " + guardado.getId());
            System.out.println("✅ Ticket procesado exitosamente. PDF: " + fileName + " (" + pdfBytes.length + " bytes)");

        } catch (JsonProcessingException e) {
            System.err.println("❌ JSON inválido en el mensaje: " + e.getOriginalMessage());
            throw new AmqpRejectAndDontRequeueException("Payload JSON inválido", e);
        } catch (Exception e) {
            System.err.println("❌ Error procesando el ticket: " + e.getMessage());
            e.printStackTrace();
            throw new AmqpRejectAndDontRequeueException("Fallo al procesar el ticket", e);
        }
    }
}