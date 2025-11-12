package com.axelor.apps.estate.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Path("/public/water/tokmok/lookup")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class BillingTokmokMP {

  private static final String BILLING_URL =
      "https://tokmok-vodokanal.billing.mycloud.kg/api/oimo_2/transfer_objects.php";
  private static final Logger logger = LoggerFactory.getLogger(BillingTokmokMP.class);
  @Inject private ObjectMapper mapper;

  @POST
  @Transactional
  public Response test(AddressRequest req) {

    return null;
  }

  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

  public record AddressRequest(String street, String house, String number_apartment) {}

  public record BillingDTO(
      String account_number, String area, String balance, String full_name, String locality) {}

  public record BillingResponse(boolean success, List<BillingDTO> data, int result) {}

  public BillingDTO lookup(AddressRequest request) throws Exception {
    HttpRequest httpRequest =
        HttpRequest.newBuilder(URI.create(BILLING_URL))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(request)))
            .timeout(Duration.ofSeconds(10))
            .build();

    HttpResponse<String> response = http.send(httpRequest, HttpResponse.BodyHandlers.ofString());
    logger.info("Billing response {}", response.body());
    if (response.statusCode() != 200)
      throw new IllegalStateException("Billing API error: " + response.statusCode());

    BillingResponse billingResponse = mapper.readValue(response.body(), BillingResponse.class);

    if (!billingResponse.success() || billingResponse.data().isEmpty()) {
      logger.warn("No data for the provided address: {}", request);
      return null;
    }
    return billingResponse.data().get(0);
  }
}
