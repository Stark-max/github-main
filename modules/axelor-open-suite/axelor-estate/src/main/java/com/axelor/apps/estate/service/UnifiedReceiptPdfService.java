package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.rpc.ActionResponse;
import java.time.LocalDate;
import java.util.List;

public interface UnifiedReceiptPdfService {
  void generateReceiptPdf(UnifiedReceipt receipt);

  void processStableBatches(List<Long> receiptIds, ActionResponse response, long totalStartTime);

  void generateReceiptPdfForEstates(List<Long> estateIds);

  void generateReceiptPdfForEstatesBatch(
      List<Long> estateIds, LocalDate periodDate, ActionResponse response);

  void generateReceiptPdfForEstatesInternal(List<Long> estateIds, LocalDate periodDate);
}
