package com.axelor.apps.estate.service;

import java.time.LocalDate;

public interface InvoiceGenerationService {
  void createInvoicesForPeriod(LocalDate periodDate);
}
