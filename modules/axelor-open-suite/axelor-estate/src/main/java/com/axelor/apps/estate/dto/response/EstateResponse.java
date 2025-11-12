package com.axelor.apps.estate.dto.response;

import com.axelor.apps.estate.db.Estate;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Ответ на мобилку (тело объекта (estate))")
public record EstateResponse(
    @Schema(description = "ID объекта", example = "1") Long estateId,
    @Schema(description = "ФИО абонента", example = "Асанов Улан Асанович") String fullName,
    @Schema(
            description = "Полный адрес объекта",
            example = "г. Токмок,  лесничество, Zone 1, Кыргоол ул., д 49")
        String address,
    @Schema(description = "Баланс абонента", example = "100") BigDecimal balance,
    @Schema(description = "Лицевой счет абонента", example = "12345678") String account) {
  public static EstateResponse fromEstate(Estate estate, String group) {
    BigDecimal balance =
        switch (group) {
          case "Water" -> estate.getEstateWaterBalance();
          case "Gas" -> estate.getEstateGasBalance();
          case "Electricity" -> estate.getEstateElectricityBalance();
          case "Heating" -> estate.getEstateHeatingBalance();
          default -> null;
        };
    return new EstateResponse(
        estate.getId(),
        estate.getEstateSubscriber().getSimpleFullName(),
        estate.getViewTitleEstate(),
        balance,
        estate.getEstateAccount());
  }
}
