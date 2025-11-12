package com.axelor.apps.estate.dto.response;

import com.axelor.apps.estate.db.Estate;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Тело объекта для абонента")
public record EstateForClientsResponse(
    @Schema(description = "ID объекта", example = "1") Long estateId,
    @Schema(
            description = "ФИО абонента, который принадлежит объект",
            example = "Асанов Асан Асанович")
        String fullName,
    @Schema(
            description = "Полный адрес абонента, который принадлежит объект",
            example = "г. Токмок,  лесничество, Zone 1, Кыргоол ул., д. 49")
        String address,
    @Schema(description = "ЕНИ объекта", example = "123456789012345") String estateStateCode,
    @Schema(description = "Единый лицевой счет абонента", example = "12345678")
        String estateAccount) {
  public static EstateForClientsResponse fromEstate(Estate estate) {
    return new EstateForClientsResponse(
        estate.getId(),
        estate.getEstateSubscriber().getSimpleFullName(),
        estate.getViewTitleEstate(),
        estate.getEstateStateCode(),
        estate.getEstateAccount());
  }
}
