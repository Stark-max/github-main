package com.axelor.apps.estate.rest;

import com.axelor.utils.api.HttpExceptionHandler;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.servers.Server;
import java.util.List;
import java.util.Map;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@OpenAPIDefinition(servers = {@Server(url = "../")})
@Path("/aos/meter/billing")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class BillingRest {

  private static final Logger logger = LoggerFactory.getLogger(BillingRest.class);

  @Operation(
      summary = "Обработка команд",
      tags = {"Обработка команд"})
  @POST
  @Path("/main")
  @HttpExceptionHandler
  public Response processBilling(Map<String, Object> payload) {
    // Проверка обязательных полей
    String account = (String) payload.get("account");
    String token = (String) payload.get("token");
    String command = (String) payload.get("command");
    logger.info("Account = {} Token = {} Command = {}", account, token, command);
    if (token == null || token.isEmpty()) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Token is required", "result", 2))
          .build();
    }
    if ((command == null || command.isEmpty())) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Command is required", "result", 2))
          .build();
    }
    if ((account == null || account.isEmpty()) && !command.equals("check_modules")) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Account is required", "result", 2))
          .build();
    }
    // В зависимости от команды возвращаем нужный ответ
    switch (command) {
      case "check_meter":
        // Пример: успешная проверка счётчика
        return Response.ok(
                Map.of(
                    "success",
                    true,
                    "debt",
                    "-1990.00",
                    "data",
                    List.of(
                        Map.of(
                            "meter", "",
                            "last_readings", "",
                            "last_readings_date", "",
                            "lastname", "Атаев Атай Атаевич13",
                            "addres", "с. Кызыл-СууУл. Тыныстанова Дом. 13 Кв 40")),
                    "result",
                    0))
            .build();

      case "check_client":
        // Пример: абонент найден
        return Response.ok(
                Map.of(
                    "success", true,
                    "result", 0,
                    "comment", "Абонент найден",
                    "lastname", "Атаев Атай Атаевич13",
                    "address", "с. Кызыл-СууУл. Тыныстанова Дом. 13 Кв 40",
                    "debt", "-1990.00"))
            .build();

      case "add_meterdata":
        // Пример: нельзя передавать показания
        return Response.ok(
                Map.of(
                    "success",
                    true,
                    "account",
                    account,
                    "data",
                    List.of(
                        Map.of(
                            "success",
                            false,
                            "message",
                            "Сейчас нельзя передавать показания",
                            "result",
                            2,
                            "meters",
                            "254332"))))
            .build();

      case "check_invoice":
        // Пример: счетов нет
        return Response.ok(
                Map.of(
                    "success",
                    false,
                    "message",
                    "По данному лицевому счету - счетов нет",
                    "result",
                    1))
            .build();

      case "check_payments":
        // Пример: платежей нет
        return Response.ok(
                Map.of(
                    "success",
                    false,
                    "message",
                    "По данному лицевому счету - платежей нет",
                    "result",
                    1))
            .build();

      case "get_metersdata":
        // Пример: неверный счетчик
        return Response.ok(
                Map.of(
                    "success",
                    false,
                    "message",
                    "У данного лицевого счета нет такого счетчика (или на оборот)",
                    "result",
                    2))
            .build();

      case "add_request":
        // Пример: контактный номер пустой
        return Response.ok(
                Map.of("success", false, "message", "Поле контактный номер пустое", "result", 2))
            .build();

      case "deeplink_list":
        // Пример: не определено поле токена
        return Response.ok(
                Map.of("success", false, "message", "Не определено поле токена", "result", 2))
            .build();

      case "get_deeplink":
        // Пример: неверное или пустое действие
        return Response.ok(
                Map.of("success", false, "message", "Не верное или пустое действие", "result", 2))
            .build();

      case "check_modules":
        // Пример: активные модули
        return Response.ok(
                Map.of(
                    "success",
                    true,
                    "result",
                    0,
                    "comment",
                    "Активные модули",
                    "modules",
                    List.of("Invoice", "Meters", "SPPayments")))
            .build();

      default:
        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
            .entity(Map.of("success", false, "message", "Unknown command", "result", 2))
            .build();
    }
  }
}
