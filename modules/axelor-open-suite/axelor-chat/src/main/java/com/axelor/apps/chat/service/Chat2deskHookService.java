package com.axelor.apps.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Chat2deskHookService {

  private static final Logger logger = LoggerFactory.getLogger(Chat2deskHookService.class);

  // Используем эндпоинт для вебхуков
  private static final String CHAT2DESK_SERVER = "https://api.chat2desk.com/v1/webhooks";
  private static final String CHAT2DESK_TOKEN = "5b8d8f9b529f24629c0d9af7793574"; // пример
  private static final String CHAT2DESK_HOOK_NAME = "AxelorChat2Desk";
  private static final int CHAT2DESK_HOOK_CHECK_PERIOD = 60_000; // 1 минута
  private static LocalDateTime lastHookCheckTime = LocalDateTime.now();
  private static final HttpClient client =
      HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

  // URL приложения
  private static final String APP_URL = "https://axelor.crm.mycloud.kg/axelor-erp/ws/public/chat";

  @Inject private MailService mailService;

  private static final ObjectMapper mapper = new ObjectMapper();

  /**
   * Проверка вебхука. Если вебхук отсутствует, имеет статус "disable" или содержит ошибки –
   * пытаемся удалить его и создать новый. Если с момента последней удачной проверки прошло более 1
   * часа – отправляем уведомления.
   */
  public void checkHook() {
    logger.info("Chat2deskHookService.checkHook() started");

    try {
      // Получаем список вебхуков
      JsonNode hooks = this.getHooks();
      if (hooks == null || (hooks.isTextual() && "Error".equals(hooks.asText()))) {
        logger.warn("Error while fetching webhooks from Chat2Desk. Attempting to recreate hook...");
        Integer createResult = this.createHook();
        if (createResult != null && createResult == 200) {
          lastHookCheckTime = LocalDateTime.now();
          logger.info("Webhook successfully recreated.");
        } else {
          logger.error("Failed to recreate webhook. Sending notification.");
          mailService.sendMail();
          mailService.sendTelegram();
        }
        return;
      }

      boolean hookActive = false;
      int problematicHookId = 0; // ID неактивного или ошибочного вебхука

      if (hooks.isArray()) {
        for (JsonNode hook : hooks) {
          String name = hook.path("name").asText("");
          String url = hook.path("url").asText("");
          String status = hook.path("status").asText("");
          int id = hook.path("id").asInt(0);
          JsonNode errors = hook.path("errors");

          // Если хук с нужным именем, URL совпадает, статус "enable" и ошибок нет – он активен
          if (CHAT2DESK_HOOK_NAME.equals(name)
              && APP_URL.equals(url)
              && "enable".equals(status)
              && (errors == null || !errors.isArray() || errors.size() == 0)) {
            lastHookCheckTime = LocalDateTime.now();
            hookActive = true;
            break;
          }
          // Если хук с нужным именем, но статус "disable" или присутствуют ошибки – запоминаем его
          // ID
          else if (CHAT2DESK_HOOK_NAME.equals(name)
              && ("disable".equals(status)
                  || (errors != null && errors.isArray() && errors.size() > 0))) {
            problematicHookId = id;
          }
          // Если имя совпадает, но URL не соответствует – удаляем такой хук
          else if (CHAT2DESK_HOOK_NAME.equals(name) && !APP_URL.equals(url)) {
            this.deleteHook(id);
          }
        }

        int hooksCount = hooks.size();
        if (!hookActive) {
          // Если лимит хуков равен 5 и имеется проблемный хук – удаляем его и создаём новый
          if (hooksCount == 5 && problematicHookId != 0) {
            this.deleteHook(problematicHookId);
            Integer createResult = this.createHook();
            if (createResult != null && createResult == 200) {
              lastHookCheckTime = LocalDateTime.now();
              logger.info("Webhook successfully created after deleting problematic hook.");
            }
          }
          // Если лимит равен 5, удаляем первый и создаём новый
          else if (hooksCount == 5) {
            JsonNode first = hooks.get(0);
            int firstId = first.path("id").asInt(0);
            this.deleteHook(firstId);
            Integer createResult = this.createHook();
            if (createResult != null && createResult == 200) {
              lastHookCheckTime = LocalDateTime.now();
              logger.info("Webhook successfully created after deleting first hook.");
            }
          }
          // Если хуков меньше 5, удаляем проблемный (если есть) и создаём новый
          else if (hooksCount < 5) {
            if (problematicHookId != 0) {
              this.deleteHook(problematicHookId);
            }
            Integer createResult = this.createHook();
            if (createResult != null && createResult == 200) {
              lastHookCheckTime = LocalDateTime.now();
              logger.info("Webhook successfully created in hook list (<5 hooks).");
            }
          }
        }

        // Если с момента последней успешной проверки прошло более 1 часа, отправляем уведомление
        long hoursDiff = ChronoUnit.HOURS.between(lastHookCheckTime, LocalDateTime.now());
        if (hoursDiff >= 1) {
          logger.info("No webhook update in over 1 hour. Sending notification...");
          mailService.sendMail();
          mailService.sendTelegram();
          lastHookCheckTime = LocalDateTime.now();
        }
      }
    } catch (Exception e) {
      logger.error("Error in checkHook()", e);
    }
  }

  /**
   * Получение списка вебхуков (GET /v1/webhooks). Возвращает данные из поля "data" или "Error" в
   * случае ошибки.
   */
  public JsonNode getHooks() {
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(CHAT2DESK_SERVER))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        return root.path("data");
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getHooks() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }

  /**
   * Создание вебхука (POST /v1/webhooks). Возвращает HTTP-статус код ответа или null/"Error" в
   * случае ошибки.
   */
  public Integer createHook() {
    try {
      String bodyJson =
          String.format(
              "{\n"
                  + "  \"url\" : \"%s\",\n"
                  + "  \"name\": \"%s\",\n"
                  + "  \"events\": [\"close_dialog\"]\n"
                  + "}",
              APP_URL, CHAT2DESK_HOOK_NAME);

      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(CHAT2DESK_SERVER))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      return response.statusCode();
    } catch (IOException | InterruptedException e) {
      logger.error("createHook() exception", e);
    }
    return null;
  }

  /** Удаление вебхука (DELETE /v1/webhooks/{hookId}). Возвращает true, если операция успешна. */
  public boolean deleteHook(int hookId) {
    if (hookId == 0) return false;
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(CHAT2DESK_SERVER + "/" + hookId))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .DELETE()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      return response.statusCode() == 200 || response.statusCode() == 204;
    } catch (IOException | InterruptedException e) {
      logger.error("deleteHook() exception", e);
    }
    return false;
  }

  /** Получить последнее сообщение клиента */
  public JsonNode getLastMessage(String clientId) {
    String url =
        "https://api.chat2desk.com/v1/messages?client_id=%s&order=desc&limit=1".formatted(clientId);
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        return root.path("data"); // массив или объект
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getLastMessage() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }

  /** Получить информацию о клиенте */
  public JsonNode getClientInfo(String clientId) {
    logger.info("Get client info {}", clientId);
    String url = "https://api.chat2desk.com/v1/clients/" + clientId + "/";
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        return root.path("data");
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getClientInfo() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }

  /** Получить сообщения конкретной заявки (request) */
  public JsonNode getRequests(String requestId) {
    String url = "https://api.chat2desk.com/v1/requests/" + requestId + "/messages";
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        // Некоторым методам Chat2Desk бывает, что возвращают data прямо в корне,
        // иногда без data. Нужно смотреть реальный ответ.
        return mapper.readTree(response.body());
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getRequests() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }

  /** Получить список операторов */
  public JsonNode getOperators() {
    String url = "https://api.chat2desk.com/v1/operators?limit=200";
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        return root.path("data");
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getOperators() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }

  /** Получить сообщение по ID */
  public JsonNode getMessage(String messageId) {
    String url = "https://api.chat2desk.com/v1/messages/" + messageId;
    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .header("Authorization", CHAT2DESK_TOKEN)
              .GET()
              .build();

      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        JsonNode root = mapper.readTree(response.body());
        return root.path("data");
      }
    } catch (IOException | InterruptedException e) {
      logger.error("getMessage() exception", e);
    }
    return mapper.createObjectNode().textNode("Error");
  }
}
