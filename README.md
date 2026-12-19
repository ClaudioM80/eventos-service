# Sistema de Tickets — Cloud Native (CDY2204)

Monorepo con dos microservicios Spring Boot que se comunican mediante RabbitMQ.

## Arquitectura

- eventos-service (Productor, puerto 8080): API REST de eventos/compras/tickets. Publica mensajes en RabbitMQ.
- consumidor-service (Consumidor, puerto 8081): Escucha la cola, genera el PDF y lo sube a S3.
- RabbitMQ: cola principal cola.tickets + DLX/DLQ dlq.tickets.
- Azure AD B2C: emite tokens JWT (OAuth2).
- AWS API Gateway: expone rutas y valida JWT.
- AWS S3: bucket eventos-cm-2026, ruta evento{id}/{usuario}/ticket_{id}.pdf.

## Requisitos

- Java 17
- Maven 3.9+
- Docker Desktop
- Cuenta AWS Academy (credenciales temporales)
- Azure AD B2C configurado

## Cómo ejecutar

1. Levantar RabbitMQ: docker-compose up -d rabbitmq
2. Copiar application.properties.example a application.properties en ambos servicios y poner credenciales reales de AWS.
3. Correr eventos-service (puerto 8080) y consumidor-service (puerto 8081).
4. Probar con Postman: POST /api/eventos, POST /api/compras, POST /api/tickets/procesar/{idCompra}, GET /api/resumen/descargar/{idCompra}.

## Endpoints

| Método | Ruta | Descripción |
|---|---|---|
| GET | /api/eventos | Listar eventos |
| POST | /api/eventos | Crear evento |
| POST | /api/compras | Registrar compra |
| POST | /api/tickets/procesar/{idCompra} | Solicitar ticket (asíncrono) |
| GET | /api/resumen/descargar/{idCompra} | Descargar PDF |
| GET | /api/eventos/{id}/estadisticas | Estadísticas |

## Seguridad

- Spring Security + OAuth2 Resource Server.
- JWT de Azure AD B2C en header Authorization: Bearer <token>.
- API Gateway valida el JWT antes de enrutar.

## Colas

- Cola principal: cola.tickets (exchange exchange.tickets, routing key routing.tickets).
- Cola de errores: dlq.tickets (exchange dlx.tickets, routing key dlq.routing.tickets).

## Tabla nueva

sql/tickets.sql — tabla de registro de tickets procesados por el consumidor.
