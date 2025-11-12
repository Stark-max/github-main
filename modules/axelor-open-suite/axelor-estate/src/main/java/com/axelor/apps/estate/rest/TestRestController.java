package com.axelor.apps.estate.rest;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.inject.Beans;
import com.axelor.studio.db.AppBase;
import com.axelor.utils.api.ResponseConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

@Path("/aos/estate")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Estate API", description = "Operations related to Estate management")
public class TestRestController {

  @POST
  @Path("/check_meter")
  @Operation(
      summary = "Check meter",
      description = "Check meters associated with an Estate account.")
  public Response checkMeter(AccountRequest accountRequest) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(accountRequest.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }
    List<String> meterCodes =
        estate.getMeterList().stream().map(Meter::getMeterName).collect(Collectors.toList());
    return ResponseConstructor.build(Response.Status.OK, meterCodes);
  }

  @POST
  @Path("/check_client")
  @Operation(
      summary = "Check client",
      description = "Validate if a client (Estate) exists by account.")
  public Response checkClient(AccountRequest accountRequest) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(accountRequest.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Client not found.");
    }
    return ResponseConstructor.build(Response.Status.OK, estate);
  }

  @POST
  @Path("/add_meterdata")
  @Operation(summary = "Add meter data", description = "Add meter readings to an estate.")
  public Response addMeterData(MeterDataRequest meterDataRequest) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(meterDataRequest.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }
    Beans.get(EstateService.class).addMeterReadings(estate, meterDataRequest.getData());
    return ResponseConstructor.build(Response.Status.CREATED, "Meter data added successfully.");
  }

  @POST
  @Path("/get_metersdata")
  @Operation(
      summary = "Get specific meter readings",
      description = "Получить все показания одного счётчика (Reading entity).")
  public Response getMetersData(MeterDataRequest request) throws AxelorException {
    // 1) Найти объект Estate по account
    Estate estate = Beans.get(EstateService.class).findByAccount(request.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }

    // 2) Найти сам Meter по его имени (коду):
    Meter meter =
        estate.getMeterList().stream()
            .filter(m -> m.getMeterName().equals(request.getMeter()))
            .findFirst()
            .orElse(null);

    if (meter == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Meter not found.");
    }

    // 3) Берём у него все Reading и возвращаем:
    List<Reading> readings = meter.getReadingList();
    if (readings == null || readings.isEmpty()) {
      return ResponseConstructor.build(
          Response.Status.NO_CONTENT, "No readings available for this meter.");
    }

    return ResponseConstructor.build(Response.Status.OK, readings);
  }

  @POST
  @Path("/add_request")
  @Operation(summary = "Add service request", description = "Создать новую заявку от клиента.")
  public Response addRequest(ServiceRequest request) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(request.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }
    //        Beans.get(RequestService.class)
    //                .createServiceRequest(estate, request.getDescription(), request.getPhone());
    return ResponseConstructor.build(Response.Status.CREATED, "Service request created.");
  }

  @POST
  @Path("/deeplink_list")
  @Operation(
      summary = "Get deeplink list",
      description = "Список платежных deeplink’ов для аккаунта.")
  public Response getDeeplinkList(AccountRequest request) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(request.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }
    //        List<String> list = Beans.get(PaymentService.class)
    //                .getDeeplinkList(estate);
    //        return ResponseConstructor.build(Response.Status.OK, list);
    return ResponseConstructor.build(
        Response.Status.OK, Beans.get(AppBase.class).getCurrencyWsURL());
  }

  @POST
  @Path("/get_deeplink")
  @Operation(
      summary = "Generate deeplink",
      description = "Получить платежный deeplink на сумму и систему.")
  public Response getDeeplink(DeeplinkRequest request) throws AxelorException {
    Estate estate = Beans.get(EstateService.class).findByAccount(request.getAccount());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate not found.");
    }
    //        String url = Beans.get(PaymentService.class)
    //                .generateDeeplink(estate, request.getAmount(), request.getSystem());
    //        return ResponseConstructor.build(Response.Status.OK, url);
    return ResponseConstructor.build(
        Response.Status.OK, Beans.get(AppBase.class).getCurrencyWsURL());
  }

  @POST
  @Path("/check_modules")
  @Operation(summary = "Check modules", description = "Проверить доступность модулей для токена.")
  public Response checkModules(TokenRequest request) throws AxelorException {
    //        List<String> modules = Beans.get(ModuleService.class)
    //                .getAvailableModules(request.getToken());
    //        return ResponseConstructor.build(Response.Status.OK, modules);
    return ResponseConstructor.build(Response.Status.OK, Beans.get(AppBase.class).getApp());
  }

  // DTO classes

  public static class AccountRequest {
    private String account;
    private String token;
    private String command;

    // getters/setters
    public String getAccount() {
      return account;
    }

    public void setAccount(String account) {
      this.account = account;
    }

    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getCommand() {
      return command;
    }

    public void setCommand(String command) {
      this.command = command;
    }
  }

  public static class MeterDataRequest {
    private String account;
    private String token;
    private String command;
    private String meter;
    private List<MeterReading> data; // <- теперь внешний MeterReading

    // getters/setters
    public String getAccount() {
      return account;
    }

    public void setAccount(String account) {
      this.account = account;
    }

    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getCommand() {
      return command;
    }

    public void setCommand(String command) {
      this.command = command;
    }

    public String getMeter() {
      return meter;
    }

    public void setMeter(String meter) {
      this.meter = meter;
    }

    public List<MeterReading> getData() {
      return data;
    }

    public void setData(List<MeterReading> data) {
      this.data = data;
    }
  }

  public static class MeterReading {
    private String meters;
    private String readings;

    // getters/setters
    public String getMeters() {
      return meters;
    }

    public void setMeters(String meters) {
      this.meters = meters;
    }

    public String getReadings() {
      return readings;
    }

    public void setReadings(String readings) {
      this.readings = readings;
    }
  }

  public static class ServiceRequest {
    private String account;
    private String token;
    private String command;
    private String description;
    private String phone;

    // getters/setters...
    public String getAccount() {
      return account;
    }

    public void setAccount(String account) {
      this.account = account;
    }

    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getCommand() {
      return command;
    }

    public void setCommand(String command) {
      this.command = command;
    }

    public String getDescription() {
      return description;
    }

    public void setDescription(String description) {
      this.description = description;
    }

    public String getPhone() {
      return phone;
    }

    public void setPhone(String phone) {
      this.phone = phone;
    }
  }

  public static class DeeplinkRequest {
    private String account;
    private String token;
    private String command;
    private BigDecimal amount;
    private String system;

    // getters/setters...
    public String getAccount() {
      return account;
    }

    public void setAccount(String account) {
      this.account = account;
    }

    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getCommand() {
      return command;
    }

    public void setCommand(String command) {
      this.command = command;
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
  }

  public static class TokenRequest {
    private String token;
    private String command;

    // getters/setters...
    public String getToken() {
      return token;
    }

    public void setToken(String token) {
      this.token = token;
    }

    public String getCommand() {
      return command;
    }

    public void setCommand(String command) {
      this.command = command;
    }
  }
}
