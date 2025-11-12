package com.axelor.apps.estate.dto;

import java.time.LocalDate;

public class MeterDataDto {
  private String readings;
  private LocalDate readingDate;
  private String system;

  public MeterDataDto() {}

  public MeterDataDto(String readings, LocalDate readingDate, String system) {
    this.readings = readings;
    this.readingDate = readingDate;
    this.system = system;
  }

  public String getReadings() {
    return readings;
  }

  public void setReadings(String readings) {
    this.readings = readings;
  }

  public LocalDate getReadingDate() {
    return readingDate;
  }

  public void setReadingDate(LocalDate readingDate) {
    this.readingDate = readingDate;
  }

  public String getSystem() {
    return system;
  }

  public void setSystem(String system) {
    this.system = system;
  }
}
