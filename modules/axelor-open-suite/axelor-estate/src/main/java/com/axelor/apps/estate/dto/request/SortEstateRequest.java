package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Запрос для сортировки полученных объектов при поиске по ФИО и по адресу")
public record SortEstateRequest(
    @Schema(
            description = "id всех объектов полученных при поиске по ФИО и по адресу",
            example = "[1]")
        List<Long> estateIds,
    @Schema(
            description = "Сортировка по возрастанию. true - сортировать, false - нет",
            example = "true")
        boolean asc,
    @Schema(
            description = "Сортировка по убыванию. true - сортировать, false - нет",
            example = "false")
        boolean desc) {}
