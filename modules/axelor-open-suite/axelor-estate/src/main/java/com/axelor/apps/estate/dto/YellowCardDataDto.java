package com.axelor.apps.estate.dto;

import java.math.BigDecimal;

public class YellowCardDataDto {
  private String name;
  private String cityName;
  private String streetName;
  private String number;
  private String subPersonalAccount;
  private BigDecimal debt;

  public YellowCardDataDto() {}

  public YellowCardDataDto(
      String name,
      String cityName,
      String streetName,
      String number,
      String subPersonalAccount,
      BigDecimal debt) {
    this.name = name;
    this.cityName = cityName;
    this.streetName = streetName;
    this.number = number;
    this.subPersonalAccount = subPersonalAccount;
    this.debt = debt;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCityName() {
    return cityName;
  }

  public void setCityName(String cityName) {
    this.cityName = cityName;
  }

  public String getStreetName() {
    return streetName;
  }

  public void setStreetName(String streetName) {
    this.streetName = streetName;
  }

  public String getNumber() {
    return number;
  }

  public void setNumber(String number) {
    this.number = number;
  }

  public String getSubPersonalAccount() {
    return subPersonalAccount;
  }

  public void setSubPersonalAccount(String subPersonalAccount) {
    this.subPersonalAccount = subPersonalAccount;
  }

  public BigDecimal getDebt() {
    return debt;
  }

  public void setDebt(BigDecimal debt) {
    this.debt = debt;
  }
}
