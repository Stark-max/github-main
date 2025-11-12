package com.axelor.apps.estate.rest;

import com.axelor.apps.base.service.PaymentModeService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.db.repo.UnifiedReceiptRepository;
import com.axelor.apps.estate.dto.*;
import com.axelor.apps.estate.service.DarekLocalityService;
import com.axelor.apps.estate.service.DarekStreetService;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.meta.db.MetaFile;
import com.google.inject.Inject;
import io.swagger.v3.oas.annotations.Operation;

import java.beans.Beans;
import java.util.List;
import java.util.Map;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Path("/public/api")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ClientController {

  private final EstateService estateService;
  private final PaymentModeService paymentModeService;
  private final DarekStreetService darekStreetService;
  private final DarekLocalityService darekLocalityService;
  private final UnifiedReceiptRepository unifiedReceiptRepository;

  private static final Logger logger = LoggerFactory.getLogger(ClientController.class);

  private final String TOKEN = "3f8b9c2d-4a1e-4b3c-8f5d-2e1a3b4c5d6e";

  @Inject
  private ClientController(
      EstateService estateService,
      PaymentModeService paymentModeService,
      DarekStreetService darekStreetService,
      DarekLocalityService darekLocalityService,
      UnifiedReceiptRepository unifiedReceiptRepository) {
    this.paymentModeService = paymentModeService;
    this.estateService = estateService;
    this.darekStreetService = darekStreetService;
    this.darekLocalityService = darekLocalityService;
    this.unifiedReceiptRepository = unifiedReceiptRepository;
  }

  @Operation(
      summary = "Поиск счетчиков по адресу",
      tags = {"Счетчики"})
  @POST
  @Path("/meters/main")
  public Response byMeter(EstateCommandDto estateCommandDto) {
    if (!estateCommandDto.getToken().equals(TOKEN)) {
      return Response.status(400)
          .entity(Map.of("success", false, "message", "Неверный токен", "result", 2))
          .build();
    }

    String address = estateCommandDto.getAddress();

    if (address == null || address.isEmpty()) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Адрес обязателен", "result", 2))
          .build();
    }

    Estate estate = estateService.findByFullAddress(address);

    if (estateCommandDto.getCommand().equals("check_meter")) {
      List<MeterDto> meters = estateService.checkMeter(address);
      if (meters.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success",
                    false,
                    "message",
                    "По данному адресу не найдено счетчиков",
                    "result",
                    1))
            .build();
      }
      return Response.ok(
              Map.of(
                  "success", true, "data", meters, "debt", estate.getEstateBalance(), "result", 0))
          .build();
    } else if (estateCommandDto.getCommand().equals("check_client")) {
      if (estate == null || estate.getEstateSubscriber() == null) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success", false, "message", "Клиент по данному адресу не найден", "result", 1))
            .build();
      }
      return Response.ok(
              Map.of(
                  "success", true,
                  "lastname", estate.getEstateSubscriber().getName(),
                  "address", estate.getViewTitleEstate(),
                  "debt", estate.getEstateBalance(),
                  "result", 0))
          .build();
    } else if (estateCommandDto.getCommand().equals("get_metersdata")) {
      List<MeterDataDto> meters =
          estateService.getMetersData(estateCommandDto.getAddress(), estateCommandDto.getMeter());
      if (meters.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success",
                    false,
                    "message",
                    "По данному адресу не найдено счетчиков",
                    "result",
                    1))
            .build();
      }
      return Response.ok(Map.of("success", true, "data", meters, "result", 0)).build();
    } else if (estateCommandDto.getCommand().equals("add_meterdata")) {
      logger.info("Получена команда для добавления данных счетчика: {}", estateCommandDto);
      if (estate == null || estate.getEstateSubscriber() == null) {
        logger.info("Клиент по данному адресу не найден: {}", estateCommandDto.getAddress());
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success", false, "message", "Клиент по данному адресу не найден", "result", 1))
            .build();
      }
      if (estateCommandDto.getData() == null || estateCommandDto.getData().isEmpty()) {
        logger.info("Данные счетчика обязательны для добавления: {}", estateCommandDto.getData());
        return Response.status(Response.Status.BAD_REQUEST)
            .entity(Map.of("success", false, "message", "Данные счетчика обязательны", "result", 2))
            .build();
      }
      try {
        logger.info(
            "Добавление данных счетчика для объекта недвижимости: {}", estate.getViewTitleEstate());
        estateService.addMeterReadings(estate, estateCommandDto.getData());
        logger.info(
            "Данные счетчика успешно добавлены для объекта недвижимости: {}",
            estate.getViewTitleEstate());
        return Response.ok(
                Map.of(
                    "success", true, "message", "Данные счетчика успешно добавлены", "result", 0))
            .build();
      } catch (IllegalArgumentException e) {
        return Response.status(Response.Status.BAD_REQUEST)
            .entity(Map.of("success", false, "message", e.getMessage(), "result", 2))
            .build();
      } catch (Exception e) {
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
            .entity(Map.of("success", false, "message", e.getMessage(), "result", 2))
            .build();
      }
    }

    return Response.status(Response.Status.BAD_REQUEST)
        .entity(Map.of("success", false, "message", "Неверная команда", "result", 2))
        .build();
  }


  @Operation(
      summary = "Обработка команд приложения",
      tags = {"Команды приложения"})
  @POST
  @Path("/app/main")
  public Response processAppCommand(EstateCommandDto estateCommandDto) {
    if (!estateCommandDto.getToken().equals(TOKEN)) {
      return Response.status(400)
          .entity(Map.of("success", false, "message", "Неверный токен"))
          .build();
    }

    String command = estateCommandDto.getCommand();
    if (command == null || command.isEmpty()) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Команда обязательна"))
          .build();
    }

    Estate estate = estateService.findByFullAddress(estateCommandDto.getAddress());

    if (estate == null) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(
              Map.of(
                  "success",
                  false,
                  "message",
                  "По данному адресу не найдено объекта недвижимости",
                  "result",
                  2))
          .build();
    }

    if (command.equals("deeplink_list")) {
      List<String> paymentModes = paymentModeService.getPaymentModes();
      return Response.ok(Map.of("success", true, "data", paymentModes)).build();
    } else if (command.equals("get_deeplink")) {
      String system = estateCommandDto.getSystem();
      if (system == null || system.isEmpty()) {
        return Response.status(Response.Status.BAD_REQUEST)
            .entity(
                Map.of("success", false, "message", "Платежная система не указана", "result", 2))
            .build();
      }
      String deeplink =
          paymentModeService.getDeeplink(
              system, estate.getEstateAccount(), estateCommandDto.getAmount());
      if (deeplink == null) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of("success", false, "message", "Платежная система не найдена", "result", 1))
            .build();
      }
      return Response.ok(Map.of("success", true, "deeplink", deeplink)).build();
    } else {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Неизвестная команда", "result", 2))
          .build();
    }
  }

  @POST
  @Path("/auth/register")
  public Response register(RegisterDto registerDto) {
    Estate estate = estateService.findByRegisteredAddress(registerDto);
    if (estate == null) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Объект недвижимости не найден"))
          .build();
    }
    return Response.ok(
            Map.of(
                "success",
                true,
                "message",
                "Регистрация прошла успешно",
                "address",
                estate.getViewTitleEstate(),
                "token",
                TOKEN))
        .build();
  }

  @GET
  @Path("/cards/blue")
  public Response getBlueCards(RequestDto requestDto) {
    if (!requestDto.getToken().equals(TOKEN)) {
      return Response.status(Response.Status.UNAUTHORIZED)
          .entity(Map.of("success", false, "message", "Неверный токен"))
          .build();
    }

    BlueCardDataDto dataDto = estateService.getBlueCardData(requestDto);
    if (dataDto == null) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(Map.of("success", false, "message", "Данные по синей карте не найдены"))
          .build();
    }
    return Response.ok(Map.of("success", true, "data", dataDto)).build();
  }

  @GET
  @Path("/cards/yellow")
  public Response getYellowCards(RequestDto requestDto) {
    if (!requestDto.getToken().equals(TOKEN)) {
      return Response.status(Response.Status.UNAUTHORIZED)
          .entity(Map.of("success", false, "message", "Неверный токен"))
          .build();
    }

    List<YellowCardDataDto> yellowCards = estateService.getYellowCards(requestDto.getAddress());
    if (yellowCards.isEmpty()) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(Map.of("success", false, "message", "Желтые карты не найдены"))
          .build();
    }
    return Response.ok(Map.of("success", true, "data", yellowCards)).build();
  }

  @GET
  @Path("/cities")
  public Response getCities() {
    List<DarekLocalityDto> cities = darekLocalityService.localities();
    if (cities.isEmpty()) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(Map.of("success", false, "message", "Города не найдены"))
          .build();
    }
    return Response.ok(Map.of("success", true, "data", cities)).build();
  }

  @GET
  @Path("/streets")
  public Response getStreets(@QueryParam("cityId") Long cityId) {
    if (cityId == null) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "ID города обязателен"))
          .build();
    }
    List<DarekStreetDto> streets = darekStreetService.streets(cityId);
    if (streets.isEmpty()) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(Map.of("success", false, "message", "Улицы не найдены для данного города"))
          .build();
    }

    return Response.ok(Map.of("success", true, "data", streets)).build();
  }
}
