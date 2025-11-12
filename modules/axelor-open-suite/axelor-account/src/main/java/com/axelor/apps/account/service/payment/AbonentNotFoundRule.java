package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.inject.Beans;
import com.google.inject.Inject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.ws.rs.core.Response;

public class AbonentNotFoundRule implements PaymentValidationRule {

  private final Response errorResponse;
  private final String accountFieldName;
  private final Set<String> requiredFor;

  @Inject
  public AbonentNotFoundRule( Response errorResponse, String accountFieldName, String... commands) {
    this.errorResponse = errorResponse;
    this.accountFieldName = accountFieldName;
    this.requiredFor = new HashSet<>(Arrays.asList(commands));
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    String account = Beans.get(PaymentValidation.class).getValue(payload, accountFieldName);
    if (!requiredFor.isEmpty()) {
      String cmd = (String) payload.get("cmd");
      if (cmd == null || !requiredFor.contains(cmd)) {
        return null;
      }
    }
    Estate estateAccount =
        Beans.get(EstateRepository.class)
            .all()
            .filter("self.estateAccount = :account")
            .bind("account", account)
            .fetchOne();
    return estateAccount == null ? errorResponse : null;
  }
}
