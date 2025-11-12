package com.axelor.apps.estate.rest.mobile;

// import com.axelor.apps.account.db.Invoice;
// import com.axelor.apps.account.service.invoice.InvoiceServiceImpl;
import com.axelor.apps.estate.dto.request.AddEstateWithSubNumByClientsRequest;
import com.axelor.apps.estate.dto.request.AddEstateWithoutSubNumByClientsRequest;
import com.axelor.apps.estate.dto.request.GetSavedEstatesByClientRequest;
import com.axelor.apps.estate.dto.response.EstateForClientsResponse;
import com.axelor.apps.estate.service.EstateServiceImpl;
import com.axelor.utils.api.ResponseBody;
import com.axelor.utils.api.ResponseConstructor;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

@Tag(name = "Client's API (Абонентский API)", description = "Абонентские API")
@Path("/api/v1/clients")
@Singleton
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ClientRestController {

  private final EstateServiceImpl estateService;

  //    private final InvoiceServiceImpl invoiceService;

  @Inject
  public ClientRestController(EstateServiceImpl estateService) {
    this.estateService = estateService;
    //        this.invoiceService = invoiceService;
  }

  @Operation(
      summary = "Поиск объекта недвижимости без под-номера",
      description =
          """
                    Ищет объект недвижимости по совпадению населённого пункта и улицы, а также по точному номеру дома.
                    Под-номер при этом должен отсутствовать (null).
                    Если объект найден, возвращается его представление для клиента. Иначе — ошибка 404.
            """)
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Найденный объект",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = EstateForClientsResponse.class))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет такого объекта с таким адресом",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = ResponseBody.class),
                  examples =
                      @ExampleObject(
                          value =
                              """
                                                    {
                                                        "codeStatus": 404,
                                                        "messageStatus": "Estate's not found!",
                                                        "object": null
                                                    }
                                                    """))
            })
      })
  @POST
  @Path("/estates/add-without-sub-number")
  public Response getEstateWithoutSubNum(AddEstateWithoutSubNumByClientsRequest request) {
    EstateForClientsResponse estate = estateService.findEstateForAddWithoutSubNum(request);
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
    }
    return ResponseConstructor.build(Response.Status.OK, estate);
  }

  @Operation(
      summary = "Поиск объекта недвижимости с под-номером",
      description =
          """
                    Ищет объект недвижимости по совпадению населённого пункта и улицы, а также по точному номеру дома и под-номеру.
                    Если объект найден, возвращается его представление для клиента. Иначе — ошибка 404.
            """)
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Найденный объект",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = EstateForClientsResponse.class))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет такого объекта с таким адресом",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = ResponseBody.class),
                  examples =
                      @ExampleObject(
                          value =
                              """
                                                    {
                                                        "codeStatus": 404,
                                                        "messageStatus": "Estate's not found!",
                                                        "object": null
                                                    }
                                                    """))
            })
      })
  @POST
  @Path("/estates/add-with-sub-number")
  public Response getEstateWithSubNum(AddEstateWithSubNumByClientsRequest request) {
    EstateForClientsResponse estate = estateService.findEstateForAddWithSubNum(request);
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
    }
    return ResponseConstructor.build(Response.Status.OK, estate);
  }

  @Operation(
      summary = "Получить список сохранённых объектов",
      description =
          "Возвращает список объектов недвижимости по переданным ID. Если хотя бы один не существует — ошибка 400.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список объектов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array =
                      @ArraySchema(
                          schema = @Schema(implementation = EstateForClientsResponse.class)))
            }),
        @ApiResponse(
            responseCode = "400",
            description = "В массиве минимум один объект не существует",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = ResponseBody.class),
                  examples =
                      @ExampleObject(
                          value =
                              """
                                                              {
                                                                  "codeStatus": 400,
                                                                  "messageStatus": "В массиве минимум один объект не существует!",
                                                                  "object": null
                                                              }
                                                          """))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет объектов с таким параметром фильтра",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = ResponseBody.class),
                  examples =
                      @ExampleObject(
                          value =
                              """
                                                              {
                                                                  "codeStatus": 404,
                                                                  "messageStatus": "Estate's not found!",
                                                                  "object": null
                                                              }
                                                          """))
            })
      })
  @POST
  @Path("/estates")
  public Response getSavedEstates(GetSavedEstatesByClientRequest request) {
    List<EstateForClientsResponse> estates = estateService.findAllSavedEstatesByClient(request);
    if (estates == null) {
      return ResponseConstructor.build(
          Response.Status.BAD_REQUEST, "В массиве минимум один объект не существует!");
    }
    if (!estates.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, estates);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
  }

  @Operation(
      summary = "Получить объект недвижимости по ID",
      description =
          "Возвращает карточку объекта недвижимости по его идентификатору. Если не найден — 404.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Найденный объект",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = EstateForClientsResponse.class))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет такого объекта с таким id",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = ResponseBody.class),
                  examples =
                      @ExampleObject(
                          value =
                              """
                                                    {
                                                        "codeStatus": 404,
                                                        "messageStatus": "Estate's not found!",
                                                        "object": null
                                                    }
                                                    """))
            })
      })
  @GET
  @Path("/estates/{estateId}")
  public Response getSavedEstateById(@PathParam("estateId") Long estateId) {
    EstateForClientsResponse estate = estateService.findEstateForClientById(estateId);
    if (estate != null) {
      return ResponseConstructor.build(Response.Status.OK, estate);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
  }
}
