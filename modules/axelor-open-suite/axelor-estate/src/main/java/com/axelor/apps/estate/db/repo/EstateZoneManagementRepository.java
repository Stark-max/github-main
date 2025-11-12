package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.EstateZone;

public class EstateZoneManagementRepository extends EstateZoneRepository {

  public EstateZone findOrCreateByCode(String area) {
    EstateZone z = all().filter("self.zone = :area").bind("area", area).fetchOne();
    if (z == null) {
      z = new EstateZone();
      z.setZone(area);
      save(z);
    }
    return z;
  }
}
