package com.axelor.apps.estate.web;

import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.db.repo.UnifiedReceiptRepository;
import com.axelor.apps.estate.service.UnifiedReceiptPdfService;
import com.axelor.apps.estate.service.UnifiedReceiptService;
import com.axelor.meta.CallMethod;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.google.inject.Inject;
import java.util.List;
import java.util.stream.Collectors;

public class UnifiedReceiptController {

  @Inject private UnifiedReceiptService unifiedReceiptService;
  @Inject private UnifiedReceiptPdfService pdfService;
  @Inject private UnifiedReceiptRepository unifiedReceiptRepository;

  @CallMethod
  public void processUpload(ActionRequest request, ActionResponse response) {
    unifiedReceiptService.processUpload(request, response);
  }

  @CallMethod
  public void generatePdf(ActionRequest request, ActionResponse response) {
    Long id =
        request.getContext().get("id") != null
            ? ((Number) request.getContext().get("id")).longValue()
            : null;

    if (id == null) {
      response.setError("ID квитанции не найден");
      return;
    }

    try {
      UnifiedReceipt receipt = unifiedReceiptRepository.find(id);
      if (receipt == null) {
        response.setError("Квитанция не найдена");
        return;
      }

      pdfService.generateReceiptPdf(receipt);
      response.setNotify("✅ PDF успешно сгенерирован");
      response.setReload(true);
    } catch (Exception e) {
      response.setError("Ошибка генерации: " + e.getMessage());
    }
  }

  @CallMethod
  public void generatePdfForSelected(ActionRequest request, ActionResponse response) {
    long totalStartTime = System.currentTimeMillis();

    try {
      List<Object> objectList = (List<Object>) request.getContext().get("_ids");
      if (objectList == null || objectList.isEmpty()) {
        response.setError("Не выбраны квитанции для генерации PDF");
        return;
      }

      List<Long> receiptIds =
          objectList.stream().map(id -> Long.parseLong(id.toString())).collect(Collectors.toList());

      pdfService.processStableBatches(receiptIds, response, totalStartTime);

    } catch (Exception e) {
      response.setError("Ошибка создания PDF: " + e.getMessage());
      e.printStackTrace();
    }
  }
}
