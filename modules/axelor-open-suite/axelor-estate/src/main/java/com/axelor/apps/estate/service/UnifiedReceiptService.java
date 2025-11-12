package com.axelor.apps.estate.service;

import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;

public interface UnifiedReceiptService {
  void processUpload(ActionRequest request, ActionResponse response);
}
