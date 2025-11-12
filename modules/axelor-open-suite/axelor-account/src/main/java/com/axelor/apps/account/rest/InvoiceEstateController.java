package com.axelor.apps.account.rest;

import com.axelor.apps.account.dto.InvoiceDto;
import com.axelor.apps.account.dto.PaymentDto;
import com.axelor.apps.account.service.PaymentEstateService;
import com.axelor.apps.account.service.invoice.InvoiceService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.dto.EstateCommandDto;
import com.axelor.apps.estate.service.EstateService;
import com.google.inject.Inject;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.Map;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

@Path("/public/api")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class InvoiceEstateController {

  private final PaymentEstateService paymentEstateService;
  private final InvoiceService invoiceService;
  private final EstateService estateService;

  private final String TOKEN = "3f8b9c2d-4a1e-4b3c-8f5d-2e1a3b4c5d6e";

  @Inject
  public InvoiceEstateController(
      InvoiceService invoiceService,
      EstateService estateService,
      PaymentEstateService paymentEstateService) {
    this.invoiceService = invoiceService;
    this.estateService = estateService;
    this.paymentEstateService = paymentEstateService;
  }

  @Operation(
      summary = "Проверка счетов и платежей по адресу",
      tags = {"Счета и платежи"})
  @POST
  @Path("/invoices/main")
  public Response handleInvoiceRequest(EstateCommandDto estateCommandDto) {
    if (!estateCommandDto.getToken().equals(TOKEN)) {
      return Response.status(Response.Status.UNAUTHORIZED)
          .entity(Map.of("success", false, "message", "Неверный токен"))
          .build();
    }
    String address = estateCommandDto.getAddress();

    Estate estate = estateService.findByFullAddress(address);

    if (address == null || address.isEmpty()) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Адрес обязателен", "result", 2))
          .build();
    }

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

    if (estateCommandDto.getCommand() == null || estateCommandDto.getCommand().isEmpty()) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(Map.of("success", false, "message", "Команда обязательна", "result", 2))
          .build();
    }

    if (estateCommandDto.getCommand().equals("check_payments")) {
      List<PaymentDto> estatePayments = paymentEstateService.getPaymentsByEstate(estate);
      if (estatePayments.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success",
                    false,
                    "message",
                    "Платежи по данному адресу не найдены",
                    "result",
                    1))
            .build();
      }
      return Response.status(Response.Status.OK)
          .entity(
              Map.of(
                  "success",
                  true,
                  "name",
                  estate.getEstateSubscriber().getName(),
                  "personalAccount",
                  estate.getEstateAccount(),
                  "payments",
                  estatePayments,
                  "result",
                  0))
          .build();
    } else if (estateCommandDto.getCommand().equals("check_invoice")) {
      List<InvoiceDto> invoiceDtoList = invoiceService.findByEstate(estate);
      if (invoiceDtoList.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity(
                Map.of(
                    "success", false, "message", "Счета по данному адресу не найдены", "result", 1))
            .build();
      }
      return Response.status(Response.Status.OK)
          .entity(
              Map.of(
                  "success", true,
                  "name", estate.getEstateSubscriber().getName(),
                  "personalAccount", estate.getEstateAccount(),
                  "debt", estate.getEstateBalance(),
                  "land", estate.getEstateDarekRegion().getNameRu(),
                  "street", estate.getEstateDarekStreet().getFullStreet(),
                  "countPeople", estate.getEstateLivingQuant(),
                  "invoices", invoiceDtoList,
                  "result", 0))
          .build();
    }

    return Response.status(Response.Status.BAD_REQUEST)
        .entity(Map.of("success", false, "message", "Неверная команда", "result", 2))
        .build();
  }
}
