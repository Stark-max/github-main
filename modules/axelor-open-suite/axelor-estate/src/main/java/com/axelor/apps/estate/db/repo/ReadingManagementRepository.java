package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.db.Query;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ReadingManagementRepository extends ReadingRepository {

  private static final Logger LOG = LoggerFactory.getLogger(ReadingManagementRepository.class);

  public List<Reading> findByEstateMeter(List<Meter> meterList) {
    if (meterList == null || meterList.isEmpty()) {
      return Collections.emptyList();
    }
    return Query.of(Reading.class)
        .filter("self.readingMeter =: meter", meterList.get(0))
        .order("-readingDate")
        .fetch();
  }
}
