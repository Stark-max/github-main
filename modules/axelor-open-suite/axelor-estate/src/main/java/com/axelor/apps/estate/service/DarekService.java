package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.DarekDistrict;
import com.axelor.apps.estate.db.DarekLocality;
import com.axelor.apps.estate.db.DarekRegion;
import com.axelor.apps.estate.dto.response.DarekLocalityResponse;
import com.axelor.apps.estate.dto.response.DarekNumOfEstateResponse;
import com.axelor.apps.estate.dto.response.DarekStreetResponse;
import java.util.List;

public interface DarekService {

  void getDarekValue();

  void getDarekLocalityValue(DarekRegion region);

  void getDarekDistrictValue(DarekLocality locality);

  void getDarekStreetValueByLocality(DarekLocality locality);

  void getDarekStreetValueByDistrict(DarekLocality locality, DarekDistrict district);

  List<DarekLocalityResponse> findAllLocalities();

  List<DarekStreetResponse> findAllDarekStreetByLocalityId(Long localityId);

  List<DarekNumOfEstateResponse> findAllNumOfEstatesByStreetId(Long streetId);
}
