package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Estate;

public interface BillingService {
  void syncEstateWithBilling(Estate estate) throws Exception;
}
