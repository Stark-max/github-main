package com.axelor.apps.account.service.payment;

import java.util.Map;
import javax.ws.rs.core.Response;

public interface PaymentValidationRule {
  Response validate(Map<String, Object> payload);
}
