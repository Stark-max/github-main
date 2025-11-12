package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Запрос для поиска по лицевому счету абонента")
public record GetEstateByAccountRequest(
    @Schema(description = "Лицевой счет", example = "12345678") String account) {}
