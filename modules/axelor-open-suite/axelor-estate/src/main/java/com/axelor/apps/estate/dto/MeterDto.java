package com.axelor.apps.estate.dto;

import java.time.LocalDateTime;

public class MeterDto {
  private String meter;
  private String lastReading;
  private LocalDateTime lastReadingDate;
  private String lastname;
  private String address;

  public MeterDto() {}

  public MeterDto(
      String meter,
      String lastReading,
      LocalDateTime lastReadingDate,
      String lastname,
      String address) {
    this.meter = meter;
    this.lastReading = lastReading;
    this.lastReadingDate = lastReadingDate;
    this.lastname = lastname;
    this.address = address;
  }

  public String getMeter() {
    return meter;
  }

  public void setMeter(String meter) {
    this.meter = meter;
  }

  public String getLastReading() {
    return lastReading;
  }

  public void setLastReading(String lastReading) {
    this.lastReading = lastReading;
  }

  public LocalDateTime getLastReadingDate() {
    return lastReadingDate;
  }

  public void setLastReadingDate(LocalDateTime lastReadingDate) {
    this.lastReadingDate = lastReadingDate;
  }

  public String getLastname() {
    return lastname;
  }

  public void setLastname(String lastname) {
    this.lastname = lastname;
  }

  public String getAddress() {
    return address;
  }

  public void setAddress(String address) {
    this.address = address;
  }
}
