package com.axelor.apps.estate.dto;

public class BlueCardDataDto {
  private String fullAddress;
  private String fullName;
  private String estateStateCode;

  public BlueCardDataDto() {}

  public BlueCardDataDto(String fullAddress, String fullName, String estateStateCode) {
    this.fullAddress = fullAddress;
    this.fullName = fullName;
    this.estateStateCode = estateStateCode;
  }

  public String getFullAddress() {
    return fullAddress;
  }

  public void setFullAddress(String fullAddress) {
    this.fullAddress = fullAddress;
  }

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public String getEstateStateCode() {
    return estateStateCode;
  }

  public void setEstateStateCode(String estateStateCode) {
    this.estateStateCode = estateStateCode;
  }
}
