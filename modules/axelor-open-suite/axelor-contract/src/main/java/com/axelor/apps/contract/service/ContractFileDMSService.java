package com.axelor.apps.contract.service;

import com.axelor.apps.contract.db.Contract;
import com.axelor.apps.contract.db.ContractFile;
import com.axelor.dms.db.DMSFile;

public interface ContractFileDMSService {
  void setDMSFile(ContractFile employeeFile);

  String getInlineUrl(ContractFile employeeFile);

  ContractFile createContractFile(DMSFile dmsFile, Contract contract);
}
