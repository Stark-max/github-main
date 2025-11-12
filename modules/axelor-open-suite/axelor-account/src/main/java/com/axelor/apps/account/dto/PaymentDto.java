package com.axelor.apps.account.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class PaymentDto {
  private LocalDate paymentDate;
  private String typePayment;
  private BigDecimal amount;
  private String system;
  private String cf_txnid;

  public PaymentDto() {}

  public PaymentDto(
      LocalDate paymentDate,
      String typePayment,
      BigDecimal amount,
      String system,
      String cf_txnid) {
    this.paymentDate = paymentDate;
    this.typePayment = typePayment;
    this.amount = amount;
    this.system = system;
    this.cf_txnid = cf_txnid;
  }

  public LocalDate getPaymentDate() {
    return paymentDate;
  }

  public void setPaymentDate(LocalDate paymentDate) {
    this.paymentDate = paymentDate;
  }

  public String getTypePayment() {
    return typePayment;
  }

  public void setTypePayment(String typePayment) {
    this.typePayment = typePayment;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public void setAmount(BigDecimal amount) {
    this.amount = amount;
  }

  public String getSystem() {
    return system;
  }

  public void setSystem(String system) {
    this.system = system;
  }

  public String getCf_txnid() {
    return cf_txnid;
  }

  public void setCf_txnid(String cf_txnid) {
    this.cf_txnid = cf_txnid;
  }
}
