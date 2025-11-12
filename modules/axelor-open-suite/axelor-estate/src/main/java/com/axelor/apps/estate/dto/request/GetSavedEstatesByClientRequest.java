package com.axelor.apps.estate.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Запрос на получение уже сохраненных объектов по id")
public record GetSavedEstatesByClientRequest(
    @Schema(description = "id уже сохраненных объектов", example = "[1]") List<Long> estateIds) {}
