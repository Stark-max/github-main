package com.axelor.apps.account.service.payment.invoice.payment;

import com.axelor.apps.account.db.InvoicePayment;
import com.axelor.apps.account.db.repo.InvoicePaymentRepository;
import com.axelor.apps.account.dto.PaymentDto;
import com.axelor.apps.estate.db.Estate;
import com.google.inject.Inject;
import java.util.List;

public class InvoicePaymentServiceImpl implements InvoicePaymentService {

  private final InvoicePaymentRepository invoicePaymentRepository;

  @Inject
  public InvoicePaymentServiceImpl(InvoicePaymentRepository invoicePaymentRepository) {
    this.invoicePaymentRepository = invoicePaymentRepository;
  }

  @Override
  public List<PaymentDto> findByEstate(Estate estate) {
    List<InvoicePayment> invoicePayments =
        invoicePaymentRepository
            .all()
            .filter("self.invoice.estateId = :estate")
            .bind("estate", estate)
            .fetch();

    return invoicePayments.stream().map(this::invoicePaymentToPaymentDto).toList();
  }

  private PaymentDto invoicePaymentToPaymentDto(InvoicePayment invoicePayment) {
    PaymentDto paymentDto = new PaymentDto();
    paymentDto.setCf_txnid(invoicePayment.getId().toString());
    paymentDto.setAmount(invoicePayment.getAmount());
    paymentDto.setPaymentDate(invoicePayment.getPaymentDate());
    paymentDto.setTypePayment(invoicePayment.getPaymentMode().getName());
    return paymentDto;
  }
}
