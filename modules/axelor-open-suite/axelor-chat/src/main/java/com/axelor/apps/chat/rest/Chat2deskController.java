package com.axelor.apps.chat.rest;

import com.axelor.apps.chat.service.MessageProcessorService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.inject.Inject;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * REST-эндпоинты Axelor, аналог NestJS Chat2deskController: - POST /public/chat/index => Принимает
 * hook_type и вызывает processCloseDialog при "close_dialog"
 */
@Path("/public/chat")
public class Chat2deskController {

  private static final Logger logger = LoggerFactory.getLogger(Chat2deskController.class);

  @Inject private MessageProcessorService messageProcessorService;

  private final JsonNodeFactory factory = JsonNodeFactory.instance;

  @GET
  @Path("/test/{param}")
  @Produces(MediaType.APPLICATION_JSON)
  public JsonNode test(@PathParam("param") String param) {
    logger.info("Received param: {}", param);
    ObjectNode resp = factory.objectNode();
    resp.put("success", true);
    resp.put("receivedParam", param);
    return resp;
  }

  @POST
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public JsonNode index(JsonNode body) {

    // Логируем входящие поля
    String dialogId = body.path("dialog_id").asText(null);
    String requestId = body.path("request_id").asText(null);
    String clientId = body.path("client_id").asText(null);

    logger.info("dialog_id: {}, request_id: {}, client_id: {}", dialogId, requestId, clientId);

    // Проверяем, что hook_type, current_operator_id, client_id присутствуют
    if (body.path("hook_type").isMissingNode()
        || body.path("current_operator_id").isMissingNode()
        || body.path("client_id").isMissingNode()) {

      logger.warn("Missing required fields in the request body.");
      ObjectNode errorNode = factory.objectNode();
      errorNode.put("error", "Required fields missing (hook_type, current_operator_id, client_id)");
      return errorNode;
    }

    String hookType = body.path("hook_type").asText(null);
    if ("close_dialog".equals(hookType)) {
      // Вместо this.messageQueue.add(...) просто передаём в messageProcessorService:
      messageProcessorService.handleMessages(body);

      logger.info("Received close_dialog. Processed immediately in handleMessages(...)");
    }

    ObjectNode successNode = factory.objectNode();
    successNode.put("status", "OK");
    return successNode;
  }
}
