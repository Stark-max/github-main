package com.axelor.apps.account.dto;

import java.math.BigDecimal;

public class ServiceDto {
  private String serviceNameKG;
  private String serviceNameRU;
  private String base;
  private BigDecimal listPrice;
  private BigDecimal quantity;
  private BigDecimal previousReading;
  private BigDecimal currentReading;

  public ServiceDto() {}

  public ServiceDto(
      String serviceNameKG,
      String serviceNameRU,
      String base,
      BigDecimal listPrice,
      BigDecimal quantity,
      BigDecimal previousReading,
      BigDecimal currentReading) {
    this.serviceNameKG = serviceNameKG;
    this.serviceNameRU = serviceNameRU;
    this.base = base;
    this.listPrice = listPrice;
    this.quantity = quantity;
    this.previousReading = previousReading;
    this.currentReading = currentReading;
  }

  public String getServiceNameKG() {
    return serviceNameKG;
  }

  public void setServiceNameKG(String serviceNameKG) {
    this.serviceNameKG = serviceNameKG;
  }

  public String getServiceNameRU() {
    return serviceNameRU;
  }

  public void setServiceNameRU(String serviceNameRU) {
    this.serviceNameRU = serviceNameRU;
  }

  public String getBase() {
    return base;
  }

  public void setBase(String base) {
    this.base = base;
  }

  public BigDecimal getListPrice() {
    return listPrice;
  }

  public void setListPrice(BigDecimal listPrice) {
    this.listPrice = listPrice;
  }

  public BigDecimal getQuantity() {
    return quantity;
  }

  public void setQuantity(BigDecimal quantity) {
    this.quantity = quantity;
  }

  public BigDecimal getPreviousReading() {
    return previousReading;
  }

  public void setPreviousReading(BigDecimal previousReading) {
    this.previousReading = previousReading;
  }

  public BigDecimal getCurrentReading() {
    return currentReading;
  }

  public void setCurrentReading(BigDecimal currentReading) {
    this.currentReading = currentReading;
  }
}
