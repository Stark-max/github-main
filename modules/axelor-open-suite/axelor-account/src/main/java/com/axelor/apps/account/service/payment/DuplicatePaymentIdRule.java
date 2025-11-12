package com.axelor.apps.account.service.payment;

import com.axelor.apps.account.db.repo.PaymentVoucherRepository;
import com.axelor.apps.account.web.validation.PaymentValidation;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.util.Map;
import javax.ws.rs.core.Response;

public class DuplicatePaymentIdRule implements PaymentValidationRule {

  private final PaymentVoucherRepository paymentVoucherRepository;
  private final Response errorResponse;

  @Inject
  public DuplicatePaymentIdRule(
      PaymentVoucherRepository paymentVoucherRepository, Response errorResponse) {
    this.paymentVoucherRepository = paymentVoucherRepository;
    this.errorResponse = errorResponse;
  }

  @Override
  public Response validate(Map<String, Object> payload) {
    String paymentId = Beans.get(PaymentValidation.class).getValue(payload, "txn_id");
    long count =
        paymentVoucherRepository
            .all()
            .filter("self.txnId = :txnId")
            .bind("txnId", paymentId)
            .fetchStream()
            .count();
    return count > 1 ? errorResponse : null;
  }
}
