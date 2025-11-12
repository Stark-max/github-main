package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Запрос для поиска объекта без под-номером")
public record AddEstateWithoutSubNumByClientsRequest(
    @Schema(description = "Название населенного пункта", example = "г. Токмок") String locality,
    @Schema(description = "Название улицы", example = "Кыргоол") String street,
    @Schema(description = "Номер дома", example = "49") Integer estateNum) {}
