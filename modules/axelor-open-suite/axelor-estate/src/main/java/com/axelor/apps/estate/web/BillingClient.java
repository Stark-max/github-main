package com.axelor.apps.estate.web;

import com.axelor.app.AppSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import javax.inject.Singleton;
import javax.ws.rs.core.MediaType;

@Singleton
public class BillingClient {

  public record AddressRequest(String street, String house, String number_apartment) {}

  public record BillingDTO(
      String account_number, String area, String balance, String full_name, String locality) {}

  record BillingResponse(boolean success, List<BillingDTO> data, int result) {}

  private final HttpClient http;
  private final ObjectMapper mapper;
  private final String baseUrl;
  private final Duration timeout;

  @Inject
  public BillingClient(ObjectMapper mapper) { // ← only mapper is injected
    this.mapper = mapper;

    /* AppSettings reads from application.properties, All Preferences, env … */
    AppSettings cfg = AppSettings.get(); // :contentReference[oaicite:2]{index=2}
    this.baseUrl = cfg.get("external.billing.base-url");
    this.timeout = Duration.parse(cfg.get("external.billing.timeout", "PT10S"));

    this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
  }

  public BillingDTO lookup(AddressRequest req) throws Exception {
    HttpRequest rq =
        HttpRequest.newBuilder(URI.create(baseUrl))
            .header("Content-Type", MediaType.APPLICATION_JSON)
            .header("Accept", MediaType.APPLICATION_JSON)
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(req)))
            .timeout(timeout)
            .build();

    HttpResponse<String> rs = http.send(rq, HttpResponse.BodyHandlers.ofString());
    if (rs.statusCode() != 200)
      throw new IllegalStateException("Billing API error " + rs.statusCode());

    BillingResponse body = mapper.readValue(rs.body(), BillingResponse.class);
    return body.success() && !body.data().isEmpty() ? body.data().get(0) : null;
  }
}
