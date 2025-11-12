package com.axelor.apps.account.rest;

import com.axelor.apps.account.dto.InvoiceResponse;
import com.axelor.apps.account.service.invoice.InvoiceServiceImpl;
import com.axelor.utils.api.ResponseConstructor;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.List;

@Tag(
        name = "Client's API (Абонентский API)",
        description = "Абонентские API"
)
@Path("/api/v1/clients")
@Singleton
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class InvoiceRestControllerDemo {

    private final InvoiceServiceImpl invoiceService;

    @Inject
    public InvoiceRestControllerDemo(InvoiceServiceImpl invoiceService) {
        this.invoiceService = invoiceService;
    }

    @Operation(
            summary = "Получить список счетов по ID объекта недвижимости",
            description = "Возвращает список всех счетов для указанного объекта недвижимости. Поиск выполняется по идентификатору объекта недвижимости."
    )
    @ApiResponses(
            value = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Список счетов",
                            content = {
                                    @Content(
                                            mediaType = "application/json",
                                            array = @ArraySchema(schema = @Schema(implementation = InvoiceResponse.class))
                                    )
                            }
                    )
            }
    )
    @GET
    @Path("/{estateId}/invoices")
    public Response getInvoicesByEstateId(@PathParam("estateId") Long estateId) {
        List<InvoiceResponse> invoices = invoiceService.findByEstateId(estateId);
        return ResponseConstructor.build(Response.Status.OK, invoices);
    }
}
