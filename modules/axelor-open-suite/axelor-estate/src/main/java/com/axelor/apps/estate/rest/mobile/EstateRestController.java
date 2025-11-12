package com.axelor.apps.estate.rest.mobile;

import com.axelor.apps.estate.dto.request.*;
import com.axelor.apps.estate.dto.response.EstateResponse;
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

@Path("/api/v1")
@Singleton
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Estate (объекты)", description = "Сущность \"объекты\" (дома, квартиры и т.д.)")
public class EstateRestController {

  private final EstateServiceImpl estateService;

  @Inject
  public EstateRestController(EstateServiceImpl estateService) {
    this.estateService = estateService;
  }

  @Operation(
      summary = "Поиск объектов по лицевому счету",
      description = "Поиск объектов по лицевому счету")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Найденный объект",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = EstateResponse.class))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных с таким лицевым счетом",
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
  @Path("/estates/search-by-account")
  public Response getEstateByAccount(GetEstateByAccountRequest request) {
    EstateResponse estate = estateService.findEstateByAccount(request.account());
    if (estate == null) {
      return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
    }
    return ResponseConstructor.build(Response.Status.OK, estate);
  }

  @Operation(
      summary = "Поиск объектов по ФИО",
      description = "Данный тип поиска чувствительна к регистру")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список объектов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array = @ArraySchema(schema = @Schema(implementation = EstateResponse.class)))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных с таким ФИО",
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
  @Path("/estates/search-by-name")
  public Response getEstatesByName(GetEstatesByNameRequest request) {
    List<EstateResponse> estates = estateService.findAllEstatesByName(request.name());
    if (!estates.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, estates);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
  }

  @Operation(
      summary = "Поиск объектов по адресу(по зоне, по улице, по номеру дома)",
      description =
          """
        Выполняет поиск объектов недвижимости (Estate) по адресу, включающему зону, улицу и номер дома.
       \s
            • Поиск по названию улицы осуществляется с частичным совпадением (оператор LIKE).
            • Зона — необязательна. Если не указана, ищутся все зоны.
            • Номер дома — необязателен. Если не указан, фильтрация по нему не производится.
            • Результаты отсортированы по улице, номеру дома и дополнительному номеру.
           \s
        Возвращает список объектов с ID, ФИО абонента, полным адресом и текущим балансом.
       \s""")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список объектов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array = @ArraySchema(schema = @Schema(implementation = EstateResponse.class)))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных с таким ФИО",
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
  @Path("/estates/search-by-address")
  public Response getEstatesByAddress(GetEstatesByAddressRequest request) {
    List<EstateResponse> estates = estateService.findAllEstatesByAddress(request);
    if (!estates.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, estates);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
  }

  @Operation(
      summary = "Фильтрация объектов недвижимости по задолженности и наличию счётчиков",
      description =
          """
                    Позволяет отфильтровать список объектов недвижимости по следующим критериям:

                    - `debtOnly = true` — выбрать только объекты с положительным балансом (задолженностью);
                    - `withMeters = true` — выбрать только объекты, у которых есть хотя бы один счётчик с типом, соответствующим группе текущего пользователя;
                    - `withoutMeters = true` — выбрать только объекты, у которых нет ни одного такого счётчика.

                    ❗ Допускается устанавливать только **один** из трёх флагов в значение `true`.\s
                    Установка сразу нескольких флагов в `true` не запрещена, но считается нелогичной и может привести к пустому результату.\s
                    Установка всех флагов в `false` — допустима и приведёт к отсутствию фильтрации по соответствующим критериям.

                    После фильтрации, список сортируется по:
                    1. Названию улицы (по возрастанию);
                    2. Номеру объекта (по возрастанию, null — в начале);
                    3. Под-номеру объекта (по возрастанию, null — в начале).

                    Возвращает отсортированный список объектов. Возможные коды ответа:
                    - `200 OK` — если список найден;
                    - `400 Bad Request` — если хотя бы один из переданных идентификаторов не существует;
                    - `404 Not Found` — если ни один объект не подошёл под критерии фильтрации.
                    """)
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список объектов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array = @ArraySchema(schema = @Schema(implementation = EstateResponse.class)))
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
  @Path("/estates/filter")
  public Response filter(FilterEstateRequest request) {
    List<EstateResponse> estates = estateService.filterEstate(request);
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
      summary = "Сортировка объектов недвижимости",
      description =
          """
                    Сортирует список объектов недвижимости по заданному направлению.

                    Метод принимает список ID объектов и один из флагов сортировки:
                    - `asc = true` — сортировка по возрастанию
                    - `desc = true` — сортировка по убыванию

                    Поля сортировки:
                    1. Название улицы (`nameRu`)
                    2. Номер дома (`estateNum`)
                    3. Под-номер дома (`estateSubNum`)

                    Правила обработки `null`-значений:
                    - При возрастании — `null` значения идут в начале списка.
                    - При убывании — `null` значения идут в конце списка.

                    ⚠ Допускается установка **только одного** флага сортировки. Установка обоих одновременно считается логической ошибкой, но метод всё равно выполнится.
                    """)
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список объектов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array = @ArraySchema(schema = @Schema(implementation = EstateResponse.class)))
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
  @Path("/estates/sort")
  public Response sort(SortEstateRequest request) {
    List<EstateResponse> estates = estateService.sortEstate(request);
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
          """
                    Возвращает объект недвижимости по его уникальному идентификатору.

                    - Если объект найден, возвращается информация в формате {@link GetEstateResponse}.
                    - Если объект с таким ID отсутствует — возвращается сообщение об ошибке с кодом 404.
                    """)
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Объект найден",
            content = {
              @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = EstateResponse.class))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Объект не найден",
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
  public Response getEstateById(@PathParam("estateId") Long estateId) {
    EstateResponse estate = estateService.findEstateById(estateId);
    if (estate != null) {
      return ResponseConstructor.build(Response.Status.OK, estate);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate's not found!");
  }

  //    @GET
  //    @Path("/estates/{estateId}/readings")
  //    public Response getReadingsByEstateId(@PathParam("estateId") Long estateId) {
  //
  //    }
}
