package com.axelor.apps.chat.service;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Properties;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MailService {

  private static final Logger logger = LoggerFactory.getLogger(MailService.class);

  // ===== РЕАЛЬНЫЕ настройки SMTP =====
  private static final String SMTP_HOST = "smtp.gmail.com"; // замените на ваш SMTP-сервер
  private static final int SMTP_PORT = 465;
  private static final String SMTP_USER = "your_email@gmail.com";
  private static final String SMTP_PASS =
      "your_app_password"; // для Gmail рекомендуется использовать app password

  // Получатель
  private static final String EMAIL_RECIPIENT = "recipient@example.com";

  // Текст заголовка и URL приложения
  private static final String SUBJECT_TEXT = "Ошибка: ";
  private static final String APP_URL = "https://axelor.crm.mycloud.kg/axelor-erp/ws/public/chat";

  // Для Chat2Desk
  private static final String Chat2Desk_HOOK_NAME = "AxelorChat2Desk";
  private static final String Chat2Desk_HOOK_CHECK_COUNT = "2025-02-13 12:00"; // пример

  // ===== Реальные настройки Telegram =====
  private static final String TELEGRAM_TOKEN =
      "your_telegram_bot_token"; // установите действительный токен
  // Список ID чатов, куда отправлять уведомления (укажите реальные chat_id)
  private static final List<String> TELEGRAM_CHAT_IDS = List.of("123456789", "987654321");

  /** Отправка почты с использованием JavaMail. */
  public void sendMail() {
    Properties props = new Properties();
    props.put("mail.smtp.host", SMTP_HOST);
    props.put("mail.smtp.port", String.valueOf(SMTP_PORT));
    props.put("mail.smtp.auth", "true");
    props.put("mail.smtp.ssl.enable", "true");
    props.put("mail.smtp.ssl.trust", SMTP_HOST);

    Session session =
        Session.getInstance(
            props,
            new Authenticator() {
              @Override
              protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(SMTP_USER, SMTP_PASS);
              }
            });

    try {
      MimeMessage message = new MimeMessage(session);
      message.setFrom(new InternetAddress(SMTP_USER, "⚠ Ошибка коннектора!!! "));
      message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(EMAIL_RECIPIENT));
      message.setSubject(SUBJECT_TEXT + APP_URL);

      String html =
          "<b>Не удалось получить WebHook!!!</b>"
              + "<br><b>Проект: "
              + Chat2Desk_HOOK_NAME
              + ".</b>"
              + "<br><b>Время отсутствия соединения: "
              + Chat2Desk_HOOK_CHECK_COUNT
              + ". Проверьте Chat2Desk!!!.</b>";
      message.setContent(html, "text/html; charset=UTF-8");

      Transport.send(message);
      logger.info("Email sent successfully to {}", EMAIL_RECIPIENT);
    } catch (MessagingException | UnsupportedEncodingException e) {
      logger.error("Error sending email", e);
    }
  }

  /** Отправка уведомления в Telegram. */
  public void sendTelegram() {
    for (String chatId : TELEGRAM_CHAT_IDS) {
      String text =
          "⚡⛔⚠ Не удалось получить WebHook!!! Проект: "
              + Chat2Desk_HOOK_NAME
              + "; Время отсутствия соединения: "
              + Chat2Desk_HOOK_CHECK_COUNT
              + ". Проверьте Chat2Desk!!!.";
      String url = "https://api.telegram.org/bot" + TELEGRAM_TOKEN + "/sendMessage";
      String jsonBody = "{\"chat_id\":\"" + chatId + "\", \"text\":\"" + text + "\"}";

      HttpClient client = HttpClient.newHttpClient();
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
              .build();

      try {
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
          logger.info("Telegram message sent to chatId={}", chatId);
        } else {
          logger.warn(
              "Failed to send Telegram message. Status: {}, Body: {}",
              response.statusCode(),
              response.body());
        }
      } catch (IOException | InterruptedException e) {
        logger.error("Error sending telegram message", e);
      }
    }
  }
}
