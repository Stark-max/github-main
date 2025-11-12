package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import java.util.Map;
import java.util.Set;

public interface SupplierDataProcessor {

  boolean supports(Partner supplier);

  Map<String, String> getHeaderMapping();

  Set<String> getRequiredCanonicalHeaders();

  UnifiedReceiptServiceImpl.AddrParts parseAddress(String rawAddress);

  void normalizeRecord(Map<String, String> record);
}
