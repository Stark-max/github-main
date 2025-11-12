package com.axelor.apps.account.rest;

import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.db.repo.PaymentVoucherManagementRepository;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.estate.rest.TestRestController;
import com.axelor.inject.Beans;
import com.axelor.utils.api.ResponseConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

@Path("/aos/estate")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Estate API", description = "Operations related to Estate management")
public class InvoiceRestController {

  @POST
  @Path("/check_invoice")
  @Operation(
      summary = "Check invoice",
      description = "Проверить счет‑фактуру по аккаунту.",
      tags = {"Estate API"})
  public Response checkInvoice(TestRestController.AccountRequest request) throws AxelorException {

    List<?> invoices =
        Beans.get(InvoiceRepository.class)
            .all()
            .filter("self.account = :acc", "acc", request.getAccount())
            .fetch();

    if (invoices.isEmpty()) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Invoices not found.");
    }

    return ResponseConstructor.build(Response.Status.OK, invoices);
  }

  @POST
  @Path("/check_payments")
  @Operation(
      summary = "Check payments",
      description = "Получить список платежей по аккаунту.",
      tags = {"Estate API"})
  public Response checkPayments(TestRestController.AccountRequest request) throws AxelorException {

    List<?> payments =
        Beans.get(PaymentVoucherManagementRepository.class)
            .all()
            .filter("self.account = :acc", "acc", request.getAccount())
            .fetch();

    if (payments.isEmpty()) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Payments not found.");
    }

    return ResponseConstructor.build(Response.Status.OK, payments);
  }
}
