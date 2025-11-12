package com.axelor.apps.account.service;

import com.axelor.apps.account.dto.PaymentDto;
import com.axelor.apps.estate.db.Estate;
import java.util.List;

public interface PaymentEstateService {
  List<PaymentDto> getPaymentsByEstate(Estate estate);
}
