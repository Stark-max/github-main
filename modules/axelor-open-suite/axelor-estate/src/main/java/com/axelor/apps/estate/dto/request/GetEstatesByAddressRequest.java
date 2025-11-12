package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Запрос для поиска по адресу абонента")
public record GetEstatesByAddressRequest(
    @Schema(description = "Участок (зона), в которых находятся искомые объекты", example = "Zone 1")
        String zone,
    @Schema(description = "Улица", example = "Кыргоол") String street,
    @Schema(description = "Номер объекта", example = "49") Integer estateNum) {}
