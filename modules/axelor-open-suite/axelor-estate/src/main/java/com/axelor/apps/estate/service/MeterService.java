package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Product;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import java.io.IOException;
import java.util.List;
import wslite.json.JSONArray;

public interface MeterService {

  JSONArray checkMeter(Meter meterName) throws IOException;

  List<Meter> getMeterForProductAndEstate(Product product, Estate estate);
}
