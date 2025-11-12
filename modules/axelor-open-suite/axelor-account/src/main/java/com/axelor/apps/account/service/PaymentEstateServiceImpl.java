package com.axelor.apps.account.service;

import com.axelor.apps.account.db.PaymentVoucher;
import com.axelor.apps.account.db.repo.PaymentVoucherRepository;
import com.axelor.apps.account.dto.PaymentDto;
import com.axelor.apps.estate.db.Estate;
import com.google.inject.Inject;
import java.util.List;

public class PaymentEstateServiceImpl implements PaymentEstateService {

  private final PaymentVoucherRepository paymentVoucherRepository;

  @Inject
  public PaymentEstateServiceImpl(PaymentVoucherRepository paymentVoucherRepository) {
    this.paymentVoucherRepository = paymentVoucherRepository;
  }

  @Override
  public List<PaymentDto> getPaymentsByEstate(Estate estate) {
    List<PaymentVoucher> paymentVouchers =
        paymentVoucherRepository
            .all()
            .filter("self.paymentEstate = :estate")
            .bind("estate", estate)
            .fetch();

    return paymentVouchers.stream().map(this::toDto).toList();
  }

  private PaymentDto toDto(PaymentVoucher paymentVoucher) {
    PaymentDto dto = new PaymentDto();
    dto.setAmount(paymentVoucher.getPaidAmount());
    dto.setPaymentDate(paymentVoucher.getPaymentDate());
    dto.setTypePayment(paymentVoucher.getPaymentMode().getName());
    dto.setCf_txnid(paymentVoucher.getTxnId());
    dto.setSystem(paymentVoucher.getPaymentService().getName());
    return dto;
  }
}
