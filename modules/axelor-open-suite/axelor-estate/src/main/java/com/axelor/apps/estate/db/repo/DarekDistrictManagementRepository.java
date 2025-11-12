package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.DarekDistrict;
import java.util.List;

public class DarekDistrictManagementRepository extends BaseManagementRepository<DarekDistrict> {

  public DarekDistrictManagementRepository() {
    super(DarekDistrict.class);
  }

  public void saveAll(List<DarekDistrict> entities) {
    saveAllInBatches(entities);
  }
}
