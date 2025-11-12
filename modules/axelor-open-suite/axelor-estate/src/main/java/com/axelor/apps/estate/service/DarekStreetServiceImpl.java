package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.DarekStreet;
import com.axelor.apps.estate.db.repo.DarekStreetRepository;
import com.axelor.apps.estate.dto.DarekStreetDto;
import com.google.inject.Inject;
import java.util.List;

public class DarekStreetServiceImpl implements DarekStreetService {

  @Inject private DarekStreetRepository darekStreetRepository;

  @Override
  public List<DarekStreetDto> streets(Long cityId) {
    List<DarekStreet> streets;
    if (cityId == 0) {
      streets = darekStreetRepository.all().order("nameRu").fetch();
    } else {
      streets =
          darekStreetRepository
              .all()
              .filter("self.darekLocalityStreetId = :cityId")
              .bind("cityId", cityId)
              .order("nameRu")
              .fetch();
    }

    return streets.stream().map(this::toStreetDto).toList();
  }

  private DarekStreetDto toStreetDto(com.axelor.apps.estate.db.DarekStreet street) {
    DarekStreetDto dto = new DarekStreetDto();
    dto.setId(street.getId());
    dto.setName(street.getNameRu());
    return dto;
  }
}
