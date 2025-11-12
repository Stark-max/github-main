package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Запрос для фильтрации полученных объектов при поиске по ФИО и по адресу")
public record FilterEstateRequest(
    @Schema(
            description = "id всех объектов полученных при поиске по ФИО и по адресу",
            example = "[1]")
        List<Long> estateIds,
    @Schema(
            description = "Параметр задолженности. true - фильтровать, false - нет",
            example = "true")
        boolean debtOnly,
    @Schema(
            description =
                "Параметр наличия счетчика (есть хоть один счетчик). true - фильтровать, false - нет",
            example = "false")
        boolean withMeters,
    @Schema(
            description = "Параметр отсутствия счетчика. true - фильтровать, false - нет",
            example = "false")
        boolean withoutMeters) {}
