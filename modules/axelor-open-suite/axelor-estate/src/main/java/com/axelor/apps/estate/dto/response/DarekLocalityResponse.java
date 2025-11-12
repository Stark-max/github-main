package com.axelor.apps.estate.dto.response;

import com.axelor.apps.estate.db.DarekLocality;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Список населенных пунктов")
public record DarekLocalityResponse(
    @Schema(description = "ID населенного пункта", example = "47") Long localityId,
    @Schema(description = "Название населенного пункта", example = "г. Токмок") String locality) {
  public static DarekLocalityResponse fromDarekLocality(DarekLocality darekLocality) {
    return new DarekLocalityResponse(darekLocality.getId(), darekLocality.getNameRu());
  }
}
