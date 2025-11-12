package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.app.AppSettings;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.whatsappbot.model.UserSession;
import com.axelor.apps.estate.whatsappbot.utils.TemplateMessage;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

@Singleton
public class WhatsAppServiceImpl implements WhatsAppService{

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppServiceImpl.class);

    protected UserSessionService userSessionService;
    protected EstateService estateService;

    @Inject
    public WhatsAppServiceImpl(UserSessionService userSessionService, EstateService estateService) {
        this.userSessionService = userSessionService;
        this.estateService = estateService;
    }

    protected final String URL_SESSION_MESSAGE = AppSettings.get().get("gupshup.url.send.session.message");
    protected final String URL_TEMPLATE = AppSettings.get().get("gupshup.url.send.template");
    protected final String URL_DOWNLOAD = AppSettings.get().get("gupshup.url.download");
    protected final String API_KEY = AppSettings.get().get("gupshup.apiKey");
    protected final String SOURCE = AppSettings.get().get("gupshup.source");
    protected final String SRC_NAME = AppSettings.get().get("gupshup.src.name");

    @Override
    public void handleMessage(String phone, String messageText) throws IOException, InterruptedException {
        UserSession session = userSessionService.getSession(phone);
        String state = session.getState();
        switch (state) {
            case "start":
                session.setState("awaiting_mp");
                userSessionService.updateSession(session);
                sendTemplateMessage(phone, TemplateMessage.SELECTION, new String[0]);
                break;
            case "awaiting_mp":
                if (isMpSelection(messageText)) {
                    String mp = normalizeMp(messageText);
                    session.setSelectedMp(mp);
                    session.setState("awaiting_account");
                    userSessionService.updateSession(session);
                    switch (mp) {
                        case "тазалык":
                            sendTemplateMessage(phone, TemplateMessage.INPUT_GARBAGE, new String[0]);
                            break;
                        case "водоканал":
                            sendTemplateMessage(phone, TemplateMessage.INPUT_WATER, new String[0]);
                            break;
                        case "теплосеть":
                            sendTemplateMessage(phone, TemplateMessage.INPUT_HEATING, new String[0]);
                            break;
                    }
                } else {
                    sendSessionMessage(phone, "Пожалуйста, выберите услугу: Тазалык, Водоканал или Теплосеть");
                }
                break;
            case "awaiting_account":
                String mp = session.getSelectedMp();
                Estate estate;
                switch (mp) {
                    case "тазалык":
                        estate = estateService.findByAccountGarbage(messageText);
                        if (estate == null) {
                            session.setState("start");
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INCORRECT_ACCOUNT, new String[0]);
                        } else {
                            session.setState("awaiting_confirm");
                            session.setAccount(estate.getEstateAccount());
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INFO, getInfo(estate));
                        }
                        break;
                    case "водоканал":
                        estate = estateService.findByAccountWater(messageText);
                        if (estate == null) {
                            session.setState("start");
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INCORRECT_ACCOUNT, new String[0]);
                        } else {
                            session.setState("awaiting_confirm");
                            session.setAccount(estate.getEstateAccount());
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INFO, getInfo(estate));
                        }
                        break;
                    case "теплосеть":
                        estate = estateService.findByAccountHeat(messageText);
                        if (estate == null) {
                            session.setState("start");
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INCORRECT_ACCOUNT, new String[0]);
                        } else {
                            session.setState("awaiting_confirm");
                            session.setAccount(estate.getEstateAccount());
                            userSessionService.updateSession(session);
                            sendTemplateMessage(phone, TemplateMessage.INFO, getInfo(estate));
                        }
                        break;
                    default:
                        userSessionService.clearSession(phone);
                        sendSessionMessage(phone, "Произошла ошибка. Начните сначала, а для этого отправьте любое сообщение.");
                }
                break;
                // TODO: здесь нужно продумать как вернуть файл
            case "awaiting_confirm":
                if (messageText.equals("Да, подтверждаю")) {
                    UnifiedReceipt unifiedReceipt = estateService.findByEstateAccount(session.getAccount());
                    if (unifiedReceipt == null) {
                        session.setState("start");
                        userSessionService.updateSession(session);
                        sendSessionMessage(phone, "У вас нет квитанции!");
                    } else {
                        session.setState("awaiting_invoice");
                        userSessionService.updateSession(session);
                        sendSessionMessageFile(phone, "Ваша квитанция", unifiedReceipt);
                    }
                } else if (messageText.equals("Нет")) {
                    session.setState("start");
                    session.setAccount(null);
                    userSessionService.updateSession(session);
                } else {
                    sendSessionMessage(phone, "Пожалуйста, выберите команду из кнопок!");
                }
                break;
            case "awaiting_invoice":
                // TODO: ЭТА ЧАСТЬ ПОКА В РАЗРАБОТКЕ!!!
                // TODO: ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
                session.setState("start");
                userSessionService.updateSession(session);
                sendSessionMessage(session.getPhoneNumber(), "ЭТА ЧАСТЬ ПОКА В РАЗРАБОТКЕ!!!");
                break;
                // TODO: ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
            default:
                userSessionService.clearSession(phone);
                sendSessionMessage(phone, "Произошла ошибка. Начните сначала, а для этого отправьте любое сообщение.");
        }
    }

    private boolean isMpSelection(String text) {
        return text.equalsIgnoreCase("тазалык") ||
                text.equalsIgnoreCase("водоканал") ||
                text.equalsIgnoreCase("теплосеть");
    }

    private String normalizeMp(String text) {
        return text.toLowerCase().trim();
    }

    private String[] getInfo(Estate estate) {
        String account = estate.getEstateAccount();
        String city = estate.getEstateDarekLocality() == null ? "" : estate.getEstateDarekLocality().getNameRu() + ", ";
        String street;
        if (estate.getEstateDarekStreet() == null) {
            street = "";
        } else {
            String str = estate.getEstateDarekStreet().getNameRu().trim();
            street = isNumeric(str) ? "мкр. " + estate.getEstateDarekStreet().getNameRu() + ", " : "ул. " + estate.getEstateDarekStreet().getNameRu() + ", ";
        }
        String estateNum = estate.getEstateNum() == null ? "" : "д. " + estate.getEstateNum();
        String address = estate.getEstateSubNum() == null ? city + street + estateNum : city + street + estateNum + ", кв. " + estate.getEstateSubNum();
        String fullName = estate.getEstateSubscriber() == null ? "Не указан абонент" : estate.getEstateSubscriber().getSimpleFullName();
        return new String[]{account, address, fullName};
    }

    private static boolean isNumeric(String str) {
        return str.matches("\\d+");
    }

    @Override
    public void sendTemplateMessage(String toPhoneNumber, String templateId, String[] params) throws IOException, InterruptedException {
        String encodedTemplate = params.length == 0 ? prepareTemplateBodyWithoutParams(templateId) : prepareTemplateBodyWithParams(templateId, params);
        String body = "template=" + encodedTemplate +
                "&source=" + SOURCE +
                "&destination=" + toPhoneNumber;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(URL_TEMPLATE))
                .header("accept", "application/json")
                .header("apikey", API_KEY)
                .header("content-type", "application/x-www-form-urlencoded")
                .method("POST", HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        LOGGER.info("Outbound message ({}) to {}: {}. Response body: {}", "template message", toPhoneNumber, templateId, response.body());
    }

    public static String prepareTemplateBodyWithoutParams(String templateId) {
        return URLEncoder.encode("{\"id\":\"" + templateId + "\"}", StandardCharsets.UTF_8);
    }

    public static String prepareTemplateBodyWithParams(String templateId, String[] params) {
        StringBuilder json = new StringBuilder();
        json.append("{\"id\":\"").append(templateId).append("\"");
        json.append(",\"params\":[");
        for (int i = 0; i < params.length; i++) {
            json.append("\"").append(params[i]).append("\"");
            if (i < params.length - 1) json.append(",");
        }
        json.append("]");
        json.append("}");
        return URLEncoder.encode(json.toString(), StandardCharsets.UTF_8);
    }

    @Override
    public void sendSessionMessage(String toPhoneNumber, String text) throws IOException, InterruptedException {
        String encodedMessage = URLEncoder.encode("{\"text\":\"" + text + "\",\"type\":\"text\",\"previewUrl\":false}", StandardCharsets.UTF_8);
        String body = "message=" + encodedMessage +
                "&src.name=" + SRC_NAME +
                "&destination=" + toPhoneNumber +
                "&source=" + SOURCE;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(URL_SESSION_MESSAGE))
                .header("accept", "application/json")
                .header("apikey", API_KEY)
                .header("content-type", "application/x-www-form-urlencoded")
                .method("POST", HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        LOGGER.info("Outbound message ({}) to {}: {}. Response body: {}", "session message", toPhoneNumber, text, response.body());
    }

    @Override
    public void sendSessionMessageFile(String toPhoneNumber, String text, UnifiedReceipt unifiedReceipt) throws IOException, InterruptedException {
        Long fileId = unifiedReceipt.getPdfFile().getId();
        String fileName = unifiedReceipt.getPdfFile().getFileName();
        String downloadURL = URL_DOWNLOAD + fileId;
        String messageJson = String.format(
                "{\"type\":\"quick_reply\",\"content\":{\"type\":\"file\",\"text\":\"%s\",\"url\":\"%s\",\"filename\":\"%s\"},\"options\":[{\"title\":\"Оплатить\"}]}",
                text,
                downloadURL,
                fileName
        );
        String encodedMessage = URLEncoder.encode(messageJson, StandardCharsets.UTF_8);
        String body = "message=" + encodedMessage +
                "&src.name=" + SRC_NAME +
                "&destination=" + toPhoneNumber +
                "&source=" + SOURCE;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(URL_SESSION_MESSAGE))
                .header("accept", "application/json")
                .header("apikey", API_KEY)
                .header("content-type", "application/x-www-form-urlencoded")
                .method("POST", HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        LOGGER.info("Outbound message ({}) to {}: {}. Response body: {}", "session message", toPhoneNumber, text, response.body());
    }
}
