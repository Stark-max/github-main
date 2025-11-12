package com.axelor.apps.account.service.payment;

import com.google.inject.Inject;
import java.util.Map;
import javax.ws.rs.core.Response;

public class DatabaseRunningRule implements PaymentValidationRule {

  private final Response errorResponse;

  @Inject
  public DatabaseRunningRule(Response errorResponse) {
    this.errorResponse = errorResponse;
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    return null;
  }
}
