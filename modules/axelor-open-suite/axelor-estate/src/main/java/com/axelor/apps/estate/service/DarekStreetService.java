package com.axelor.apps.estate.service;

import com.axelor.apps.estate.dto.DarekStreetDto;
import java.util.List;

public interface DarekStreetService {
  List<DarekStreetDto> streets(Long cityId);
}
