package com.axelor.apps.account.web;

import com.axelor.apps.account.db.PaymentMode;
import com.axelor.apps.account.db.repo.PaymentModeRepository;
import com.axelor.apps.account.exception.PaymentErrorCode;
import com.axelor.apps.account.web.validation.PaymentValidation;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.Map;
import java.util.Objects;
import javax.servlet.http.HttpServletRequest;
import javax.ws.rs.*;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
@Path("/public")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PaymentModeRest {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentModeRest.class);

  private final PaymentModeRepository paymentModeRepo;
  private final PaymentValidation paymentValidation;

  @Inject
  public PaymentModeRest(
      PaymentModeRepository paymentModeRepo, PaymentValidation paymentValidation) {
    this.paymentModeRepo = paymentModeRepo;
    this.paymentValidation = paymentValidation;
  }

  @POST
  @Path("/main")
  public Response processCommand(Map<String, Object> payload, @Context HttpServletRequest request) {
    LOG.info("Incoming request from IP [{}]", getClientIp(request));

    String requestToken = (String) payload.get("token");
    if (requestToken == null || requestToken.isEmpty()) {
      LOG.warn("Token missing for IP [{}]", getClientIp(request));
      return PaymentErrorCode.tokenFieldMissingError;
    }

    if (!clientValid(payload, request)) {
      LOG.warn("Client validation failed for IP [{}]", getClientIp(request));
      return PaymentErrorCode.clientValidationFailedError;
    }

    String command = (String) payload.get("command");
    if (command == null || command.isEmpty()) {
      LOG.warn("Command missing for IP [{}]", getClientIp(request));
      return PaymentErrorCode.commandMissingError;
    }

    LOG.debug("Processing command [{}]", command);
    Response response = paymentValidation.processCommand(command, payload);

    LOG.info("Command [{}] processed with status {}", command, response.getStatus());
    return response;
  }

  public boolean clientValid(Map<String, Object> payload, HttpServletRequest request) {
    String requestToken = (String) payload.get("token");
    if (requestToken == null || requestToken.isEmpty()) {
      LOG.debug("Token is empty or null for IP [{}]", getClientIp(request));
      return false;
    }
    String requestIpAdd = getClientIp(request);
    LOG.debug("Validating token [{}] and IP [{}]", maskToken(requestToken), requestIpAdd);

    PaymentMode paymentMode =
        paymentModeRepo.all().filter("self.token = :token").bind("token", requestToken).fetchOne();

    if (paymentMode != null) {
      boolean ipMatch =
          Objects.equals(requestIpAdd, paymentMode.getIpAddress())
              || Objects.equals(requestIpAdd, paymentMode.getIpAdditionalOne())
              || Objects.equals(requestIpAdd, paymentMode.getIpAdditionalTwo());
      LOG.debug("PaymentMode found. IP match result: {}", ipMatch);
      return ipMatch;
    }
    LOG.debug("PaymentMode not found for token [{}]", maskToken(requestToken));
    return false;
  }

  public String getClientIp(HttpServletRequest request) {
    String ipAddress = request.getRemoteAddr();
    String xForwardedFor = request.getHeader("X-Forwarded-For");
    if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
      ipAddress = xForwardedFor.split(",")[0].trim();
    }
    return ipAddress;
  }

  /** Helper to avoid logging full sensitive tokens. Shows only first & last 2 chars. */
  private String maskToken(String token) {
    if (token == null || token.length() <= 4) {
      return "****";
    }
    return token.substring(0, 2) + "****" + token.substring(token.length() - 2);
  }
}
