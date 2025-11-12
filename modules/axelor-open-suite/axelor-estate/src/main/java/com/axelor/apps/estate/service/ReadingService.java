package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import java.math.BigDecimal;

public interface ReadingService {

  BigDecimal getPreviousReadingValue(Meter meter);

  BigDecimal getCurrentReadingValue(Meter meter);

  BigDecimal getPreviousReadingValueGenerate(Estate estate);

  BigDecimal getCurrentReadingValueGenerate(Estate estate);
}
