package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Запрос для поиска объекта с под-номером")
public record AddEstateWithSubNumByClientsRequest(
    @Schema(description = "Название населенного пункта", example = "г. Токмок") String locality,
    @Schema(description = "Название улицы", example = "Кыргоол") String street,
    @Schema(description = "Номер дома", example = "100") Integer estateNum,
    @Schema(description = "Под-номер (номер квартиры или суб-объекта)", example = "29")
        Integer estateSubNum) {}
