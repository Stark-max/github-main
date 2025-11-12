package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.DarekLocality;
import com.axelor.apps.estate.db.repo.DarekLocalityRepository;
import com.axelor.apps.estate.dto.DarekLocalityDto;
import com.google.inject.Inject;
import java.util.List;

public class DarekLocalityServiceImpl implements DarekLocalityService {

  @Inject private DarekLocalityRepository darekLocalityRepository;

  @Override
  public List<DarekLocalityDto> localities() {
    List<DarekLocality> localities = darekLocalityRepository.all().order("nameRu").fetch();

    return localities.stream().map(this::toLocalityDto).toList();
  }

  private DarekLocalityDto toLocalityDto(DarekLocality locality) {
    DarekLocalityDto dto = new DarekLocalityDto();
    dto.setId(locality.getId());
    dto.setName(locality.getNameRu());
    return dto;
  }
}
