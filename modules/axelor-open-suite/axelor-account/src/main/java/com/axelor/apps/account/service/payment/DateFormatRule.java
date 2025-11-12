package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.ws.rs.core.Response;

public class DateFormatRule implements PaymentValidationRule {

  private final String fieldName;
  private final Response errorResponse;
  private final String dateFormat;
  private final Set<String> requiredFor;

  @Inject
  public DateFormatRule(String fieldName, String dateFormat, Response errorResponse,String... commands) {
    this.fieldName = fieldName;
    this.dateFormat = dateFormat;
    this.errorResponse = errorResponse;
    this.requiredFor = new HashSet<>(Arrays.asList(commands));
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    String date = Beans.get(PaymentValidation.class).getValue(payload, fieldName);
    if (!requiredFor.isEmpty()) {
      String cmd = (String) payload.get("cmd");
      if (cmd == null || !requiredFor.contains(cmd)) {
        return null;
      }
    }
    if (date != null) {
      SimpleDateFormat sdf = new SimpleDateFormat(dateFormat);
      sdf.setLenient(false);
      try {
        sdf.parse(date);
      } catch (ParseException e) {
        return errorResponse;
      }
    }
    return null;
  }
}
