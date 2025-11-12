package com.axelor.apps.account.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class InvoiceDto {
  private String subject;
  private LocalDate date;
  private String link;
  private BigDecimal total;
  private Integer adjustment;
  private List<ServiceDto> data;

  public InvoiceDto() {}

  public InvoiceDto(
      String subject,
      LocalDate date,
      BigDecimal total,
      Integer adjustment,
      List<ServiceDto> data,
      String link) {
    this.subject = subject;
    this.date = date;
    this.total = total;
    this.adjustment = adjustment;
    this.data = data;
    this.link = link;
  }

  public String getSubject() {
    return subject;
  }

  public void setSubject(String subject) {
    this.subject = subject;
  }

  public LocalDate getDate() {
    return date;
  }

  public void setDate(LocalDate date) {
    this.date = date;
  }

  public BigDecimal getTotal() {
    return total;
  }

  public void setTotal(BigDecimal total) {
    this.total = total;
  }

  public Integer getAdjustment() {
    return adjustment;
  }

  public void setAdjustment(Integer adjustment) {
    this.adjustment = adjustment;
  }

  public List<ServiceDto> getData() {
    return data;
  }

  public void setData(List<ServiceDto> data) {
    this.data = data;
  }

  public String getLink() {
    return link;
  }

  public void setLink(String link) {
    this.link = link;
  }
}
