package com.axelor.apps.estate.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReadingResponse(
    Long id,
    String meterType,
    String meterCode,
    BigDecimal amount,
    @JsonFormat(pattern = "dd.MM.yyyy") LocalDateTime createdOn) {}
