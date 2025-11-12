package com.axelor.apps.contract.web;

import com.axelor.apps.contract.db.ContractFile;
import com.axelor.apps.contract.db.repo.ContractFileRepository;
import com.axelor.apps.contract.service.ContractFileDMSService;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;

public class ContractFileController {
  public void setDMSFile(ActionRequest request, ActionResponse response) {
    ContractFile contractFile = request.getContext().asType(ContractFile.class);
    contractFile = Beans.get(ContractFileRepository.class).find(contractFile.getId());
    Beans.get(ContractFileDMSService.class).setDMSFile(contractFile);
    response.setReload(true);
  }

  public void setInlineUrl(ActionRequest request, ActionResponse response) {
    ContractFile employeeFile = request.getContext().asType(ContractFile.class);
    response.setValue(
        "$inlineUrl", Beans.get(ContractFileDMSService.class).getInlineUrl(employeeFile));
  }
}
