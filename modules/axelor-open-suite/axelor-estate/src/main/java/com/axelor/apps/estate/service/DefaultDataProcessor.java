package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

public class DefaultDataProcessor implements SupplierDataProcessor {

  @Override
  public boolean supports(Partner supplier) {
    return false;
  }

  @Override
  public Map<String, String> getHeaderMapping() {
    return Collections.emptyMap();
  }

  @Override
  public Set<String> getRequiredCanonicalHeaders() {
    return Collections.emptySet();
  }

  @Override
  public UnifiedReceiptServiceImpl.AddrParts parseAddress(String rawAddress) {
    return null;
  }

  @Override
  public void normalizeRecord(Map<String, String> record) {}
}
