package com.axelor.apps.chat.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.PartnerBaseRepository;
import com.axelor.apps.crm.db.Event;
import com.axelor.apps.crm.db.Lead;
import com.axelor.apps.crm.db.repo.EventManagementRepository;
import com.axelor.apps.crm.db.repo.LeadManagementRepository;
import com.axelor.apps.crm.db.repo.LeadRepository;
import com.axelor.db.JpaSupport;
import com.axelor.inject.Beans;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.inject.Singleton;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class AxelorCrmService extends JpaSupport {

  private static final Logger logger = LoggerFactory.getLogger(AxelorCrmService.class);

  /**
   * Найти или создать Lead по телефону Здесь — без @Transactional, чтобы не открывать/закрывать
   * новую транзакцию внутри уже существующей.
   */
  public Lead getOrCreateLead(String phone, String name, JsonNode clientInfo) {
    try {
      LeadManagementRepository leadMgmtRepo = Beans.get(LeadManagementRepository.class);
      String shortPhone = getLast9Digits(phone);

      // Ищем лид по номеру телефона (как в fixedPhone или mobilePhone)
      Lead lead =
          leadMgmtRepo
              .all()
              .filter("self.fixedPhone LIKE :phone OR self.mobilePhone LIKE :phone")
              .bind("phone", "%" + shortPhone)
              .fetchOne();

      if (lead == null) {
        // Если не найден – создаем новый Lead
        lead = new Lead();
        // Заполняем базовые поля
        lead.setName(name.isEmpty() ? "Chat2Desk Lead" : name);

        // Если в clientInfo есть отдельное поле для имени (например, "first_name")
        String firstName = clientInfo.path("first_name").asText("");
        if (!firstName.isEmpty()) {
          lead.setFirstName(firstName);
        }

        // Сохраняем номер телефона
        lead.setFixedPhone(shortPhone);
        // Можно также задать мобильный телефон, если требуется
        lead.setMobilePhone(shortPhone);

        // Устанавливаем значение заголовка (titleSelect) – например, "1" по умолчанию
        lead.setTitleSelect("1");

        // Устанавливаем описание лида
        lead.setDescription("Created from Chat2Desk");

        // Заполняем дату контакта – сегодня
        lead.setContactDate(LocalDate.now());

        // Если в custom_fields передается email (например, ключ "5")
        if (clientInfo.has("custom_fields") && clientInfo.path("custom_fields").has("5")) {
          String email = clientInfo.path("custom_fields").path("5").asText("");
          if (!email.isEmpty()) {
            // Здесь может потребоваться создание или поиск объекта EmailAddress.
            // Для простоты можно оставить комментарий:
            // EmailAddress emailAddr = new EmailAddress();
            // emailAddr.setEmail(email);
            // lead.setEmailAddress(emailAddr);
          }
        }

        // Заполняем название предприятия или компании, если есть (например, ключ "2")
        if (clientInfo.has("custom_fields") && clientInfo.path("custom_fields").has("2")) {
          String companyName = clientInfo.path("custom_fields").path("2").asText("");
          lead.setEnterpriseName(companyName);
        }

        // Вычисляем полное имя (fullName) как конкатенация firstName и last name (name)
        if (lead.getFirstName() != null && !lead.getFirstName().isEmpty()) {
          lead.setFullName(lead.getFirstName() + " " + lead.getName());
        } else {
          lead.setFullName(lead.getName());
        }

        // Дополнительно можно задать isConverted, isNurturing и т.д.
        lead.setIsConverted(false);
        lead.setIsNurturing(false);

        // Если есть другие данные из clientInfo, например, описание источника, сайт, адрес – их
        // можно тоже установить
        if (clientInfo.has("custom_fields")
            && clientInfo.path("custom_fields").has("4")) { // допустим, "4" – это веб-ссылка
          String website = clientInfo.path("custom_fields").path("4").asText("");
          lead.setWebSite(website);
        }

        // Сохраняем лид
        lead = leadMgmtRepo.save(lead);
        logger.info("Created new Lead: id={}, phone={}", lead.getId(), shortPhone);
      } else {
        logger.info("Found existing Lead id={} for phone={}", lead.getId(), shortPhone);
      }
      return lead;
    } catch (Exception e) {
      logger.error("Error creating/updating lead", e);
      throw new RuntimeException("Failed to create/find Lead", e);
    }
  }

  /** Найти или создать Partner (контакт) по телефону */
  public Partner getOrCreatePartner(String phone, String name) {
    try {
      PartnerBaseRepository partnerBaseRepo = Beans.get(PartnerBaseRepository.class);
      String shortPhone = getLast9Digits(phone);

      Partner partner = null;
      try {
        partner = partnerBaseRepo.findByPhone(shortPhone);
        logger.info("Partner search result: {}", partner);
      } catch (Exception e) {
        logger.error("Error finding partner", e);
        throw new RuntimeException("Failed to find Partner by phone", e);
      }

      if (partner == null) {
        // Создание нового партнера
        partner = new Partner();
        partner.setName(name.isEmpty() ? "Chat2Desk Contact" : name);
        partner.setFixedPhone(shortPhone);
        partner.setIsContact(true);

        // Сохраняем
        partner = partnerBaseRepo.save(partner);
        logger.info("Created new Partner: id={}, phone={}", partner.getId(), shortPhone);
      }

      return partner;

    } catch (Exception e) {
      logger.error("Error in getOrCreatePartner", e);
      // Пробрасываем дальше
      throw new RuntimeException("Failed to create/find Partner", e);
    }
  }

  /** Создать Event (активность) в Axelor CRM */
  public Event createActivity(
      String subject,
      LocalDateTime start,
      LocalDateTime end,
      String description,
      Lead lead,
      Partner partner) {
    try {
      EventManagementRepository eventMgmtRepo = Beans.get(EventManagementRepository.class);
      Event event = new Event();

      event.setSubject(subject);
      event.setStartDateTime(start);
      event.setEndDateTime(end);
      event.setDescription(description);

      if (lead != null) {
        event.setEventLead(lead);
      }
      if (partner != null) {
        event.setPartner(partner);
      }

      event.setStatusSelect(EventManagementRepository.STATUS_PLANNED);
      event.setCallTypeSelect(2); // Исходящий
      event.setTypeSelect(EventManagementRepository.TYPE_CALL);
      event.setVisibilitySelect(1);
      event.setDisponibilitySelect(1);
      event.setPrioritySelect(2); // Нормальный
      event.setDuration(0L);

      // Сохраняем
      event = eventMgmtRepo.save(event);
      logger.info("Created Event id={}, subject={}", event.getId(), subject);

      return event;

    } catch (Exception e) {
      logger.error("Error creating event", e);
      throw new RuntimeException("Failed to create Event", e);
    }
  }

  private String getLast9Digits(String phone) {
    if (phone == null) return "";
    phone = phone.replaceAll("\\D+", "");
    if (phone.length() > 9) {
      return phone.substring(phone.length() - 9);
    }
    return phone;
  }

  public Lead findLead(String phone){

    return Beans.get(LeadRepository.class)
            .all()
            .filter("self.fixedPhone LIKE :phone OR self.mobilePhone LIKE :phone")
            .bind("phone", "%" + getLast9Digits(phone))
            .fetchOne();
  }
}
