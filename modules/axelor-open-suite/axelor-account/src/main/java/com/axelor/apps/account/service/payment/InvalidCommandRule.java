package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.util.List;
import java.util.Map;
import javax.ws.rs.core.Response;

public class InvalidCommandRule implements PaymentValidationRule {

  private final Response errorResponse;
  private final List<String> validCommands;

  @Inject
  public InvalidCommandRule(Response errorResponse, List<String> validCommands) {
    this.errorResponse = errorResponse;
    this.validCommands = validCommands;
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    String command = Beans.get(PaymentValidation.class).getValue(payload, "command");
    if (command != null && !validCommands.contains(command)) {
      return errorResponse;
    }
    return null;
  }
}