package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.DarekRegion;
import java.util.List;

public class DarekRegionManagementRepository extends BaseManagementRepository<DarekRegion> {

  public DarekRegionManagementRepository() {
    super(DarekRegion.class);
  }

  public void saveAll(List<DarekRegion> entities) {
    saveAllInBatches(entities);
  }
}
