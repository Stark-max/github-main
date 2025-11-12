package com.axelor.apps.telephony.rest;

import com.axelor.apps.telephony.service.AtcService;
import com.google.inject.Inject;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import com.google.inject.persist.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

@Path("/public/atc")
public class AtcRest {

    private static final Logger logger = LoggerFactory.getLogger(AtcRest.class);

    @Inject
    private AtcService atcService;

    @POST
    @Path("/lead")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional(rollbackOn = Exception.class)
    public Response createLead(Map<String, Object> data) {
        Map<String,Object> out = atcService.intakeLead(data);
        return Response.status(Response.Status.CREATED).entity(out).build();
    }


}