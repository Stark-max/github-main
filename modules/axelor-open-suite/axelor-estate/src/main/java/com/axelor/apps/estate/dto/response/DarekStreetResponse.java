package com.axelor.apps.estate.dto.response;

import com.axelor.apps.estate.db.DarekStreet;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Список улиц по населенному пункту")
public record DarekStreetResponse(
    @Schema(description = "ID улицы", example = "1") Long streetId,
    @Schema(description = "Название улицы", example = "Кыргоол") String street) {
  public static DarekStreetResponse fromDarekStreet(DarekStreet street) {
    return new DarekStreetResponse(street.getId(), street.getNameRu());
  }
}
