package com.axelor.apps.telephony.service;

import com.axelor.app.AppSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Singleton
public class AtcProvisionClient {
    private static final Logger log = LoggerFactory.getLogger(AtcProvisionClient.class);

    private final ObjectMapper om = new ObjectMapper();
    private final HttpClient http;

    @Inject
    public AtcProvisionClient() {
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public ProvisionResult send(String domain, String phone, String email, String templateId) {
        // 1) базовая валидация (только проверка — без «исправления» значений)
        require(notBlank(domain), "Поле 'domain' обязательно");
        require(notBlank(phone), "Поле 'phone' обязательно");
        require(notBlank(email), "Поле 'email' обязательно");
        require(notBlank(templateId), "Поле 'templateId' обязательно");

        // минимальные sanity-checks, чтобы не улетала ерунда
        require(domain.length() <= 255 && domain.contains("."),
                "Некорректный domain (ожидается FQDN)");
        require(phone.startsWith("+996") && phone.length() == 13,
                "Phone должен быть в формате +996XXXXXXXXX");
        require(email.contains("@") && email.indexOf('@') > 0 && email.indexOf('@') < email.length() - 3,
                "Некорректный email");

        // 2) конфиг провайдера
        AppSettings conf = AppSettings.get();
        String url   = conf.get("atc.remote.url");   // напр. https://provider/api/provision
        String token = conf.get("atc.remote.token"); // Bearer при необходимости
        require(notBlank(url), "Не задан 'atc.remote.url' в application.properties");

        // 3) тело: ровно 4 ключа (snake_case для template_id)
        Map<String, Object> remoteReq = new HashMap<>();
        remoteReq.put("domain", domain);
        remoteReq.put("phone", phone);
        remoteReq.put("email", email);
        remoteReq.put("template_id", templateId);

        String json = writeJson(remoteReq);

        // 4) запрос с таймаутом на операцию
        HttpRequest.Builder rb = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));

        if (notBlank(token)) {
            rb.header("Authorization", "Bearer " + token);
        }

        // 5) отправка (один выстрел; ретраи — выше по стеку, если решите)
        try {
            log.info("ATC → provider: POST {} payload={}", url, mask(remoteReq));
            HttpResponse<String> resp = http.send(rb.build(), HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            String body = resp.body();
            log.info("ATC ← provider: HTTP {} body={}", code, safeTruncate(body, 4_096));

            Map<String, Object> providerJson = null;
            try { providerJson = om.readValue(body, Map.class); } catch (Exception ignore) { /* not JSON */ }

            return new ProvisionResult(code, body, providerJson, remoteReq);

        } catch (Exception e) {
            log.error("ATC provider request failed: {}", e.getMessage(), e);
            throw new WebApplicationException("Ошибка отправки в провайдера ATC: " + e.getMessage(),
                    Response.Status.INTERNAL_SERVER_ERROR);
        }
    }

    // -------- helpers --------
    private static boolean notBlank(String s){ return s != null && !s.trim().isEmpty(); }
    private static void require(boolean ok, String msg){ if (!ok) throw bad(msg); }
    private static WebApplicationException bad(String msg){
        return new WebApplicationException(msg, Response.Status.BAD_REQUEST);
    }

    private String writeJson(Object o){
        try { return om.writeValueAsString(o); }
        catch (Exception e){ throw new RuntimeException(e); }
    }

    private Map<String, Object> mask(Map<String, Object> src) {
        Map<String, Object> m = new HashMap<>(src);
        // бережём логи: маскируем phone/email
        Object phone = m.get("phone");
        if (phone instanceof String) {
            String s = (String) phone;
            if (s.length() > 6) m.put("phone", s.substring(0, 4) + "*****" + s.substring(s.length() - 2));
        }
        Object email = m.get("email");
        if (email instanceof String) {
            String s = (String) email;
            int at = s.indexOf('@');
            if (at > 1) m.put("email", s.charAt(0) + "***@" + s.substring(at + 1));
        }
        return m;
    }

    private String safeTruncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    // DTO результата
    public static class ProvisionResult {
        public final int status;                 // HTTP-код провайдера
        public final String body;                // «сырое» тело ответа
        public final Map<String, Object> json;   // если тело — JSON, парсится сюда
        public final Map<String, Object> sent;   // фактически отправленный payload

        public ProvisionResult(int status, String body, Map<String, Object> json, Map<String, Object> sent) {
            this.status = status;
            this.body = body;
            this.json = json;
            this.sent = sent;
        }

        public boolean isOk() { return status / 100 == 2; }
    }
}
