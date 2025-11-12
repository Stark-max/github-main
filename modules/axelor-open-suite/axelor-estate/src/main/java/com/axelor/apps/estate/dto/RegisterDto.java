package com.axelor.apps.estate.dto;

public class RegisterDto {
  private String city;
  private String street;
  private String houseNumber;
  private String apartmentNumber;

  public RegisterDto() {}

  public RegisterDto(String city, String street, String houseNumber, String apartmentNumber) {
    this.apartmentNumber = apartmentNumber;
    this.city = city;
    this.houseNumber = houseNumber;
    this.street = street;
  }

  public String getApartmentNumber() {
    return apartmentNumber;
  }

  public String getCity() {
    return city;
  }

  public String getHouseNumber() {
    return houseNumber;
  }

  public String getStreet() {
    return street;
  }

  public void setApartmentNumber(String apartmentNumber) {
    this.apartmentNumber = apartmentNumber;
  }

  public void setCity(String city) {
    this.city = city;
  }

  public void setHouseNumber(String houseNumber) {
    this.houseNumber = houseNumber;
  }

  public void setStreet(String street) {
    this.street = street;
  }
}
