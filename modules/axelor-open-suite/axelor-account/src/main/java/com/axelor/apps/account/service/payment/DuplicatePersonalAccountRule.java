package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.util.Map;
import javax.ws.rs.core.Response;

public class DuplicatePersonalAccountRule implements PaymentValidationRule {

  private final EstateRepository estateRepository;
  private final Response errorResponse;
  private final String accountFieldName;

  @Inject
  public DuplicatePersonalAccountRule(
      EstateRepository estateRepository, Response errorResponse, String accountFieldName) {
    this.estateRepository = estateRepository;
    this.errorResponse = errorResponse;
    this.accountFieldName = accountFieldName;
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    String account = Beans.get(PaymentValidation.class).getValue(payload, accountFieldName);
    long count =
        estateRepository
            .all()
            .filter("self.estateAccount = :account")
            .bind("account", account)
            .fetchStream()
            .count();
    return count > 1 ? errorResponse : null;
  }
}
