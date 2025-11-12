package com.axelor.apps.chat.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.UserBaseRepository;
import com.axelor.apps.crm.db.Event;
import com.axelor.apps.crm.db.Lead;
import com.axelor.apps.crm.db.Opportunity;
import com.axelor.apps.crm.db.repo.EventManagementRepository;
import com.axelor.apps.crm.db.repo.EventRepository;
import com.axelor.apps.crm.db.repo.OpportunityManagementRepository;
import com.axelor.apps.project.db.Project;
import com.axelor.apps.project.db.repo.ProjectManagementRepository;
import com.axelor.auth.db.User;
import com.axelor.db.JpaSupport;
import com.axelor.inject.Beans;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.google.inject.persist.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class MessageProcessorService extends JpaSupport {

  private static final Logger logger = LoggerFactory.getLogger(MessageProcessorService.class);

  @Inject private Chat2deskHookService chat2deskHookService;

  @Inject private AxelorCrmService axelorCrmService;

  @Inject private UserBaseRepository userRepo;

  /**
   * Главный метод (аналог @Process из NestJS). Вызывается, когда приходит задание из очереди/REST.
   */
  @Transactional
  public void handleMessages(JsonNode jobData) {
    logger.info("handleMessages() called with data: {}", jobData);

    if (jobData == null || jobData.isEmpty()) {
      logger.warn("handleMessages(): jobData is empty");
      return;
    }

    // У нас может быть массив задач или одиночная — тут на ваше усмотрение
    processMessage(jobData);
  }

  /**
   * Аналог вашего getCalcButton. Полная логика: 1) Проверяем поля (dialog_id, request_id,
   * client_id). 2) Проверяем дубликат (если нужно). 3) Забираем clientInfo и список сообщений из
   * Chat2Desk. 4) Определяем теги => создавать Lead или Contact (Partner). 5) Ищем/создаём
   * Lead/Partner. 6) Формируем текст сообщений, создаём Event в Axelor (связанный с lead/partner).
   */
  private void processMessage(JsonNode message) {
    // 1) Получаем основные поля
    String dialogId = message.path("dialog_id").asText("");
    String requestId = message.path("request_id").asText("");
    String clientId = message.path("client_id").asText("");
    long operatorId = message.path("operator_id").asLong(0);

    logger.info(
        "processChat2DeskMessage -> dialogId={}, requestId={}, clientId={}",
        dialogId,
        requestId,
        clientId);

    // Если нет ключей — выходим
    if (dialogId.isEmpty() && requestId.isEmpty() && clientId.isEmpty()) {
      logger.warn("Skipping: all required fields are empty.");
      return;
    }

    // 2) Проверка дубликата
    if (isDuplicate(dialogId, requestId)) {
      logger.warn("Found duplicate. dialogId={}, requestId={}", dialogId, requestId);
      return;
    }

    // 3) Получаем clientInfo + все сообщения диалога
    JsonNode clientInfo = chat2deskHookService.getClientInfo(clientId);
    if (clientInfo == null || "Error".equalsIgnoreCase(clientInfo.asText())) {
      logger.warn("Client info is 'Error' or null, clientId={}", clientId);
      return;
    }

    JsonNode requests = chat2deskHookService.getRequests(requestId);
    if (requests == null
        || "Error".equalsIgnoreCase(requests.asText())
        || !requests.isArray()
        || requests.size() == 0) {
      logger.warn("Requests is 'Error' or null, requestId={}", requestId);
      return;
    }

    logger.info("clientInfo={}, requests.size={}", clientInfo, requests.size());

    // 4) Определяем теги (лид / контакт)
    boolean tagLead = false;
    boolean tagContact = false;

    JsonNode tags = clientInfo.path("tags");
    if (tags.isArray()) {
      for (JsonNode t : tags) {
        String label = t.path("label").asText("").toLowerCase();
        if (label.contains("лид") || label.contains("lead")) {
          tagLead = true;
        } else if (label.contains("контакт") || label.contains("contact")) {
          tagContact = true;
        }
      }
    }

    // Если вообще нет тегов — по умолчанию считаем, что это контакт
    if (!tagLead && !tagContact) {
      logger.info("No explicit lead/contact tag found, fallback to contact by default");
      tagContact = true;
    }

    // 5) Берём телефон/имя
    //    + сразу можно «нормализовать» телефон, обрезая лишние символы (пример - сохраняем
    // последние 9 цифр).
    String rawClientPhone = clientInfo.path("client_phone").asText("");
    if (rawClientPhone.isEmpty()) {
      rawClientPhone = clientInfo.path("phone").asText("");
    }
    if (rawClientPhone.isEmpty()) {
      logger.warn("Phone is empty! Skipping creation...");
      return;
    }
    // Пример «нормализации»:
    String clientPhone = normalizePhone(rawClientPhone);

    // Имя
    String clientName = clientInfo.path("assigned_name").asText("");
    if (clientName.isEmpty()) {
      clientName = clientInfo.path("name").asText("");
    }
    if (clientName.isEmpty()) {
      clientName = "Unknown";
    }

    // 6) Определяем ответственного (operatorId => email => User)
    String operatorEmail = findOperatorEmailById(operatorId);
    logger.info("Operator email {}", operatorEmail);
    User assignedUser = findUserByEmail(operatorEmail);
    logger.info("Assigned user {}", assignedUser);

    // 7) Ищем/создаём Lead или Partner
    Lead lead = null;
    Partner partner = null;
    if (tagLead && !tagContact) {
      // Ищем или создаём лид
      lead = axelorCrmService.getOrCreateLead(clientPhone, clientName, clientInfo);
      logger.info("Using lead: {}", lead != null ? lead.getName() : null);
      // При желании здесь можем обновить какие-то поля лида, как вы делаете в vtiger
      // updateLeadCustomFields(lead, clientInfo);
    } else {
      // Контакт
      partner = axelorCrmService.getOrCreatePartner(clientPhone, clientName);
      logger.info("Using partner: {}", partner != null ? partner.getName() : null);
      // При желании здесь можем обновить какие-то кастомные поля партнёра
      // updatePartnerCustomFields(partner, clientInfo);
    }

    // 8) Для «vtiger-логики» вы ещё искали связанные «Продажи» (Potential) или «Проекты».
    //    В Axelor это могут быть Opportunity (CRM) и Project (Project).
    //    Ниже — пример, если вам нужно продолжать аналогичную логику.
    Opportunity opportunity = null;
    Project project = null;

    // Предположим, что если partner != null, мы можем поискать связанную Opportunity/Project.
    if (partner != null) {
      opportunity = findOpenOpportunityByPartner(partner);
      project = findOpenProjectByPartner(partner);

      if (opportunity != null) {
        logger.info("Found opportunity: {}", opportunity.getName());
      }
      if (project != null) {
        logger.info("Found project: {}", project.getName());
      }
    }

    // 9) Формируем общий текст (аналог workVTiger) из массива requests
    //    Времена первого и последнего сообщения

    String chatText = buildChatText(requests);

    String meetingLocation = extractLocation(chatText);

    LocalDateTime timeRun = LocalDateTime.now();
    LocalDateTime timeEnd = LocalDateTime.now();

    // Вычислим timeRun/timeEnd из real messages (если нужно)
    // Например, берём created из первого и последнего сообщения

    try {
      JsonNode firstMsg = chat2deskHookService.getMessage(requests.get(0).path("id").asText(""));
      JsonNode lastMsg =
          chat2deskHookService.getMessage(requests.get(requests.size() - 1).path("id").asText(""));
      if (firstMsg != null && firstMsg.has("created")) {
        timeRun = parseCreatedDate(firstMsg.path("created").asText(""));
      }
      if (lastMsg != null && lastMsg.has("created")) {
        timeEnd = parseCreatedDate(lastMsg.path("created").asText(""));
      }
    } catch (Exception e) {
      logger.warn("Error parsing message times, using current time.");
    }

    long minutes = java.time.temporal.ChronoUnit.MINUTES.between(timeRun, timeEnd);
    long hours = java.time.temporal.ChronoUnit.HOURS.between(timeRun, timeEnd);

    int type = message.path("typeSelect").asInt(6); // если typeSelect не указан, берем 6
    String subject;
    if (type == 6) {
      // Формируем название по шаблону:
      // Если номер клиента начинается с "-", считаем, что это Telegram: "[tg] " + номер, иначе -
      // имя клиента.
      String clientDisplay = clientPhone.startsWith("-") ? "[tg] " + clientPhone : clientName;
      // Форматируем дату окончания диалога
      String formattedDate = timeEnd.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
      String operatorDisplay = "Operator#" + operatorId + " " + formattedDate;
      subject = "Чат между " + clientDisplay + " и " + operatorDisplay;
    } else {
      // Для остальных типов можно оставить стандартное построение
      subject = "Activity: " + clientName + " - " + "Operator#" + operatorId;
    }

    String description =
        String.format("DialogId=%s\nRequestId=%s\n\n%s", dialogId, requestId, chatText);

    // 14. Создаем Event через AxelorCrmService
    Event event =
        axelorCrmService.createActivity(subject, timeRun, timeEnd, description, lead, partner);
    if (event != null) {
      // В поле location сохраняем информацию о месте встречи (если извлечено)
      if (!meetingLocation.isEmpty()) {
        event.setLocation(
            "Место: " + meetingLocation + "; dialogId=" + dialogId + "; requestId=" + requestId);
      } else {
        event.setLocation("dialogId=" + dialogId + "; requestId=" + requestId);
      }
      // Назначаем оператора, если найден
      if (assignedUser != null) {
        event.setUser(assignedUser);
      }
      // (Опционально) Привязка к Opportunity или Project
      // event.setOpportunity(opportunity);
      // event.setProject(project);
      Beans.get(EventManagementRepository.class).save(event);
      logger.info("Created Event (id={}) with subject='{}'", event.getId(), subject);
    }
  }

  /**
   * Пример проверки дублика: ищем Event, у которого в location уже проставлены текущие
   * dialogId/requestId.
   */
  private boolean isDuplicate(String dialogId, String requestId) {
    // Ищем в Event.location совпадение
    // Можно хранить в кастомном поле, если location не подходит
    EventRepository repo = Beans.get(EventRepository.class);
    List<Event> duplicates =
        repo.all()
            .filter("self.location LIKE :dId AND self.location LIKE :rId")
            .bind("dId", "%" + dialogId + "%")
            .bind("rId", "%" + requestId + "%")
            .fetch();
    return !duplicates.isEmpty();
  }

  /**
   * Пример «поиска» email оператора по его ID. У вас в NestJS был массив OperatorList, тут можно
   * хранить либо в БД, либо где-то ещё. Для примера — хардкодно.
   */
  private String findOperatorEmailById(long operatorId) {
    User user =
        userRepo.all().filter("self.partner.id = :operatorId").bind("operatorId", 77).fetchOne();
    if (user != null) {
      if (user.getPartner() != null && user.getPartner().getEmailAddress() != null) {
        return user.getPartner().getEmailAddress().getAddress();
      } else {
        return user.getEmail();
      }
    }
    logger.warn("Operator with employee (partner) id {} not found.", operatorId);
    return null;
  }

  /** Ищем пользователя в Axelor (crm_user) по email. */
  private User findUserByEmail(String email) {
    if (email == null) return null;
    return userRepo.all().filter("self.email = :email").bind("email", email).fetchOne();
  }

  /** Собираем текст из массива requests (аналог workVTiger). */
  public String buildChatText(JsonNode messages) {
    if (messages == null || !messages.isArray()) {
      return "";
    }

    StringBuilder sb = new StringBuilder();
    DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    for (JsonNode msg : messages) {
      // Parse timestamp
      long createdSeconds = msg.path("created").asLong();
      LocalDateTime dateTime = LocalDateTime.ofEpochSecond(createdSeconds, 0, ZoneOffset.UTC);
      String dateStr = dateTime.format(dtf);

      // Determine sender type
      String type = msg.path("type").asText();
      String sender;
      switch (type.toLowerCase()) {
        case "in":
          sender = "Client";
          break;
        case "out":
          sender = "Operator";
          break;
        case "system":
          sender = "System";
          break;
        case "auto":
          sender = "Auto";
          break;
        default:
          sender = "Unknown";
          break;
      }

      // Get message text and ensure it's not null
      String text = msg.path("text").asText("");

      // Format message with explicit line break
      sb.append(String.format("[%s] %s: %s\n\n", dateStr, sender, text.trim()));
    }

    logger.info("buildChatText: {}", sb.toString());
    return sb.toString();
  }

  /**
   * Парсим строку вида "2025-02-17T05:33:02.139512Z" в LocalDateTime. Если не получилось — берём
   * LocalDateTime.now().
   */
  private LocalDateTime parseCreatedDate(String created) {
    if (created == null || created.isEmpty()) {
      return LocalDateTime.now();
    }
    // Убираем " UTC", если оно присутствует
    if (created.endsWith(" UTC")) {
      created = created.substring(0, created.length() - 4);
    }
    try {
      return LocalDateTime.parse(created);
    } catch (Exception e) {
      logger.warn("Cannot parse date: {}, use now() instead", created, e);
      return LocalDateTime.now();
    }
  }

  /** Пример «нормализации» телефона — убираем лишние символы, берём последние 9 цифр, и т.п. */
  private String normalizePhone(String rawPhone) {
    if (rawPhone == null) return "";
    // Удаляем нецифровые символы
    String digits = rawPhone.replaceAll("\\D+", "");
    // Если хотим оставлять последние 9 цифр
    if (digits.length() > 9) {
      digits = digits.substring(digits.length() - 9);
    }
    return digits;
  }

  /**
   * Пример метода поиска «связанной» открытой возможности (Opportunity). В реальном проекте вы
   * можете искать по partnerId, телефону и т.д.
   */
  private Opportunity findOpenOpportunityByPartner(Partner partner) {
    if (partner == null) return null;
    // Пример (заглушка): ищем первую открытую "Opportunity" с этим клиентом
    return Beans.get(OpportunityManagementRepository.class)
        .all()
        .filter(
            "self.partner = :p AND self.opportunityStatus = 1") // statusSelect=1 — например "Open"
        .bind("p", partner)
        .fetchOne();
  }

  /** Пример метода поиска «связанного» проекта (Project). */
  private Project findOpenProjectByPartner(Partner partner) {
    if (partner == null) return null;
    // Пример (заглушка): ищем Project, где partner = ...
    return Beans.get(ProjectManagementRepository.class)
        .all()
        .filter("self.clientPartner = :p AND self.projectStatus = 1") // допустим, 1 = "In progress"
        .bind("p", partner)
        .fetchOne();
  }

  private String extractLocation(String text) {
    if (text == null || text.isEmpty()) return "";
    Pattern urlPattern = Pattern.compile("https?://\\S+");
    Matcher matcher = urlPattern.matcher(text);
    if (matcher.find()) {
      return matcher.group();
    }
    // Если ссылка не найдена, можно добавить поиск ключевых слов (например, после "место:")
    Pattern placePattern = Pattern.compile("место[:\\s]+([^\\n]+)", Pattern.CASE_INSENSITIVE);
    matcher = placePattern.matcher(text);
    if (matcher.find()) {
      return matcher.group(1).trim();
    }
    return "";
  }
}
