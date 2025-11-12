package com.axelor.apps.estate.dto.response;

import com.axelor.apps.estate.db.Estate;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Список номеров объектов по выбранной улице")
public record DarekNumOfEstateResponse(
    @Schema(description = "Номер объекта", example = "49") int estateNum) {
  public static DarekNumOfEstateResponse fromEstate(Estate estate) {
    return new DarekNumOfEstateResponse(estate.getEstateNum());
  }
}
