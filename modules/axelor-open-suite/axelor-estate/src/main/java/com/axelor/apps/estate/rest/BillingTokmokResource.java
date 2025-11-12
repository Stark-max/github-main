package com.axelor.apps.estate.rest;

import com.axelor.apps.estate.web.BillingClient;
import com.google.inject.Inject;
import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Path("/public/water/tokmok/lookup")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class BillingTokmokResource {

  private static final Logger log = LoggerFactory.getLogger(BillingTokmokResource.class);
  @Inject BillingClient client;

  @POST
  public Response lookup(BillingClient.AddressRequest req) {
    try {
      var dto = client.lookup(req);
      return Response.ok(dto).build();
    } catch (Exception e) {
      log.warn("Billing lookup failed: {}", e.getMessage(), e);
      return Response.status(502).entity(e.getMessage()).build();
    }
  }
}
