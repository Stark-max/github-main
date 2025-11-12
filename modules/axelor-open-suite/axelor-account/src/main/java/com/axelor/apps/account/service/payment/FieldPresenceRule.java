package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.inject.Beans;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.ws.rs.core.Response;

public class FieldPresenceRule implements PaymentValidationRule {

  private final String fieldName;
  private final Response errorResponse;
  private final boolean requireNonEmpty;
  private final Set<String> requiredFor; // ← новые данные

  public FieldPresenceRule(
      String fieldName,
      Response errorResponse,
      boolean requireNonEmpty,
      String... commands) { // var-args
    this.fieldName = fieldName;
    this.errorResponse = errorResponse;
    this.requireNonEmpty = requireNonEmpty;
    this.requiredFor = new HashSet<>(Arrays.asList(commands));
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    if (!requiredFor.isEmpty()) {
      String cmd = (String) payload.get("command");
      if (cmd == null || !requiredFor.contains(cmd)) {
        return null;
      }
    }

    String value = Beans.get(PaymentValidation.class).getValue(payload, fieldName);
    if (value == null || (requireNonEmpty && value.trim().isEmpty())) {
      return errorResponse;
    }
    return null;
  }
}
