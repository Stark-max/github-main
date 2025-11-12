package com.axelor.apps.estate.dto;

import com.axelor.apps.estate.rest.TestRestController;
import java.util.List;

public class EstateCommandDto {
  private String token;
  private String meter;
  private String amount;
  private String system;
  private String command;
  private String address;
  private List<TestRestController.MeterReading> data;

  public EstateCommandDto() {}

  public EstateCommandDto(
      String address,
      String token,
      String command,
      String meter,
      List<TestRestController.MeterReading> data,
      String amount,
      String system) {
    this.address = address;
    this.token = token;
    this.command = command;
    this.meter = meter;
    this.data = data;
    this.amount = amount;
    this.system = system;
  }

  public String getToken() {
    return token;
  }

  public String getMeter() {
    return meter;
  }

  public String getSystem() {
    return system;
  }

  public String getAmount() {
    return amount;
  }

  public String getCommand() {
    return command;
  }

  public String getAddress() {
    return address;
  }

  public List<TestRestController.MeterReading> getData() {
    return data;
  }

  public void setToken(String token) {
    this.token = token;
  }

  public void setMeter(String meter) {
    this.meter = meter;
  }

  public void setSystem(String system) {
    this.system = system;
  }

  public void setAmount(String amount) {
    this.amount = amount;
  }

  public void setCommand(String command) {
    this.command = command;
  }

  public void setAddress(String address) {
    this.address = address;
  }

  public void setData(List<TestRestController.MeterReading> data) {
    this.data = data;
  }
}
