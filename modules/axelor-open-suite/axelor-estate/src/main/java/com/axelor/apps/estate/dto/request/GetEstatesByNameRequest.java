package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Запрос для поиска по ФИО абонента")
public record GetEstatesByNameRequest(
    @Schema(
            description = "ФИО абонента. Данный поле чувствительна к регистру: Улан != улан",
            example = "Улан")
        String name) {}
