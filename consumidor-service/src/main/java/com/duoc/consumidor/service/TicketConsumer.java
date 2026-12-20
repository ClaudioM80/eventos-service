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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Service
public class TicketConsumer {

    private static final Logger log = LoggerFactory.getLogger(TicketConsumer.class);

    private final AwsS3Service awsS3Service;
    private final TicketRepository ticketRepository;
    private final ObjectMapper objectMapper;

    @Value("${aws.s3.bucket:eventos-cm-2026}")
    private String bucketName;

    public TicketConsumer(AwsS3Service awsS3Service, TicketRepository ticketRepository) {
        this.awsS3Service = awsS3Service;
        this.ticketRepository = ticketRepository;
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @RabbitListener(
            queues = RabbitMQConfig.QUEUE_NAME,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void recibirMensaje(Message message) {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("Mensaje recibido en consumidor. Payload: {}", json);

        try {
            TicketMessage mensaje = objectMapper.readValue(json, TicketMessage.class);
            byte[] pdfBytes = generarPdf(mensaje);

            String fileName = "ticket_" + mensaje.getIdCompra() + ".pdf";
            String s3Key = "evento" + mensaje.getEventoId() + "/" + mensaje.getUsuario() + "/" + fileName;
            MultipartFile multipartFile = new MockMultipartFile(fileName, fileName, "application/pdf", pdfBytes);

            awsS3Service.upload(bucketName, s3Key, multipartFile);
            log.info("PDF subido a S3: {}", s3Key);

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
            log.info("Ticket persistido en BD con ID: {} ({} bytes)", guardado.getId(), pdfBytes.length);

        } catch (JsonProcessingException e) {
            log.error("JSON inválido en el mensaje: {}", e.getOriginalMessage(), e);
            throw new AmqpRejectAndDontRequeueException("Payload JSON inválido", e);
        } catch (Exception e) {
            log.error("Error procesando el ticket: {}", e.getMessage(), e);
            throw new AmqpRejectAndDontRequeueException("Fallo al procesar el ticket", e);
        }
    }

    private byte[] generarPdf(TicketMessage mensaje) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, baos);
            document.open();
            document.add(new Paragraph("=== TICKET DE COMPRA ==="));
            document.add(new Paragraph("ID Compra: " + mensaje.getIdCompra()));
            document.add(new Paragraph("Evento: " + mensaje.getNombreEvento()));
            document.add(new Paragraph("Cantidad de entradas: " + mensaje.getCantidad()));
            document.add(new Paragraph("Total pagado: $" + mensaje.getPrecioTotal()));
            document.add(new Paragraph("¡Gracias por tu compra!"));
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
        return baos.toByteArray();
    }
}