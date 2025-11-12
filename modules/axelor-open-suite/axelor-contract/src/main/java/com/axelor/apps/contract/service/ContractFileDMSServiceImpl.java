package com.axelor.apps.contract.service;

import com.axelor.apps.base.service.DMSService;
import com.axelor.apps.base.service.app.AppBaseService;
import com.axelor.apps.contract.db.Contract;
import com.axelor.apps.contract.db.ContractFile;
import com.axelor.apps.contract.db.repo.ContractFileRepository;
import com.axelor.dms.db.DMSFile;
import com.axelor.dms.db.repo.DMSFileRepository;
import com.axelor.meta.MetaFiles;
import com.axelor.meta.db.MetaFile;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;

public class ContractFileDMSServiceImpl implements ContractFileDMSService {
  protected ContractFileRepository contractFileRepository;
  protected DMSFileRepository dmsFileRepository;
  protected DMSService dmsService;
  protected MetaFiles metaFiles;
  protected AppBaseService appBaseService;

  @Inject
  public ContractFileDMSServiceImpl(
      ContractFileRepository contractFileRepository,
      DMSFileRepository dmsFileRepository,
      DMSService dmsService,
      MetaFiles metaFiles,
      AppBaseService appBaseService) {
    this.contractFileRepository = contractFileRepository;
    this.dmsFileRepository = dmsFileRepository;
    this.dmsService = dmsService;
    this.metaFiles = metaFiles;
    this.appBaseService = appBaseService;
  }

  @Override
  @Transactional
  public void setDMSFile(ContractFile employeeFile) {
    MetaFile metaFile = employeeFile.getMetaFile();
    dmsService.setDmsFile(metaFile, employeeFile);
    contractFileRepository.save(employeeFile);
  }

  @Override
  public String getInlineUrl(ContractFile employeeFile) {
    MetaFile metaFile = employeeFile.getMetaFile();
    DMSFile dmsFile = employeeFile.getDmsFile();
    if (metaFile == null || dmsFile == null || !"application/pdf".equals(metaFile.getFileType())) {
      return "";
    }
    return dmsService.getInlineUrl(dmsFile);
  }

  @Override
  @Transactional
  public ContractFile createContractFile(DMSFile dmsFile, Contract contract) {
    ContractFile contractFile = new ContractFile();
    contractFile.setMetaFile(dmsFile.getMetaFile());
    contractFile.setContract(contract);
    contractFile.setFileDescription(dmsFile.getFileName());
    contractFile.setRecordDate(appBaseService.getTodayDate(null));
    contractFileRepository.save(contractFile);
    setDMSFile(contractFile);
    return contractFile;
  }
}
