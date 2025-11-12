package com.axelor.apps.estate.rest.mobile;

import com.axelor.apps.estate.dto.response.DarekLocalityResponse;
import com.axelor.apps.estate.dto.response.DarekNumOfEstateResponse;
import com.axelor.apps.estate.dto.response.DarekStreetResponse;
import com.axelor.apps.estate.service.DarekServiceImpl;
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
@Tag(
    name = "Address (Darek)",
    description = "Получения списков (улиц, номеров объектов) для поиска объектов по адресу")
public class DarekRestController {

  private final DarekServiceImpl darekService;

  @Inject
  public DarekRestController(DarekServiceImpl darekService) {
    this.darekService = darekService;
  }

  @Operation(
      summary = "Получение списка населенных пунктов",
      description = "Получение списка населенных пунктов")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список населенных пунктов",
            content = {
              @Content(
                  mediaType = "application/json",
                  array =
                      @ArraySchema(schema = @Schema(implementation = DarekLocalityResponse.class)))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных",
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
                                        "messageStatus": "Localities not found!",
                                        "object": null
                                    }
                                """))
            })
      })
  @GET
  @Path("/addresses/localities")
  public Response getAllLocalities() {
    List<DarekLocalityResponse> localities = darekService.findAllLocalities();
    if (!localities.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, localities);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Localities not found!");
  }

  @Operation(
      summary = "Получение списка улиц по id населенного пункта",
      description = "Получение списка улиц по id населенного пункта.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список улиц по населенному пункту",
            content = {
              @Content(
                  mediaType = "application/json",
                  array =
                      @ArraySchema(schema = @Schema(implementation = DarekStreetResponse.class)))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных по данному населенному пункту",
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
                                    "messageStatus": "Street's not found!",
                                    "object": null
                                }
                            """))
            })
      })
  @GET
  @Path("/addresses/{localityId}/streets")
  public Response getAllStreetsByLocality(@PathParam("localityId") Long localityId) {
    List<DarekStreetResponse> streets = darekService.findAllDarekStreetByLocalityId(localityId);
    if (!streets.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, streets);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Streets not found!");
  }

  @Operation(
      summary = "Получение списка номеров объектов по id улицы",
      description = "Получение списка номеров объектов по id улицы")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Список номеров объектов по улице",
            content = {
              @Content(
                  mediaType = "application/json",
                  array =
                      @ArraySchema(
                          schema = @Schema(implementation = DarekNumOfEstateResponse.class)))
            }),
        @ApiResponse(
            responseCode = "404",
            description = "Нет данных по данной улице",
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
                                    "messageStatus": "Estate's numbers not found!",
                                    "object": null
                                }
                            """))
            })
      })
  @GET
  @Path("/addresses/{streetId}/estates")
  public Response getAllNumOfEstates(@PathParam("streetId") Long streetId) {
    List<DarekNumOfEstateResponse> numOfEstates =
        darekService.findAllNumOfEstatesByStreetId(streetId);
    if (!numOfEstates.isEmpty()) {
      return ResponseConstructor.build(Response.Status.OK, numOfEstates);
    }
    return ResponseConstructor.build(Response.Status.NOT_FOUND, "Estate numbers not found!");
  }
}
