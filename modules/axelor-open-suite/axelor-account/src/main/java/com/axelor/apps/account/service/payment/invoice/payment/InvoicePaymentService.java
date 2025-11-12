package com.axelor.apps.account.service.payment.invoice.payment;

import com.axelor.apps.account.dto.PaymentDto;
import com.axelor.apps.estate.db.Estate;
import java.util.List;

public interface InvoicePaymentService {

  List<PaymentDto> findByEstate(Estate estate);
}
