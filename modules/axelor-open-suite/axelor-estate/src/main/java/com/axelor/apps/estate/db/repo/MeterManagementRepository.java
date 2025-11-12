package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.db.Query;
import java.util.List;

public class MeterManagementRepository extends MeterRepository {
  public List<Meter> findMeterByEstate(Estate estate) {
    return Query.of(Meter.class)
        .filter("self.meterEstate = :estate")
        .bind("estate", estate)
        .fetch();
  }

  public Meter findMeterByNumber(String meterName) {
    return Query.of(Meter.class)
        .filter("self.meterName =:meterName")
        .bind("meterName", meterName)
        .fetchOne();
  }
}
