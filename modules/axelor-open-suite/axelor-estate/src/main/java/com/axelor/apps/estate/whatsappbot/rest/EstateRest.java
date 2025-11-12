package com.axelor.apps.estate.whatsappbot.rest;

import com.axelor.app.AppSettings;
import com.axelor.apps.estate.whatsappbot.service.EstateService;
import com.axelor.apps.estate.whatsappbot.service.WhatsAppService;
import com.axelor.meta.db.MetaFile;
import com.axelor.meta.db.repo.MetaFileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.io.File;
import java.io.IOException;

@Path("/public/whatsapp")
@Singleton
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class EstateRest {

    private static final Logger LOGGER = LoggerFactory.getLogger(EstateRest.class);

    @Inject private WhatsAppService whatsAppService;
    @Inject private MetaFileRepository metaFileRepository;
    @Inject private EstateService estateService;

    @POST
    @Path("/callback")
    public Response getWebhook(JsonNode root) {

        LOGGER.debug("Webhook: {}", root.toString());
        String phone = root.path("payload").path("sender").path("phone").asText();
        String message = root.path("payload").path("payload").path("text").asText();
        try {
            if (root.path("type").asText().equals("message")) {
                LOGGER.info("Sender '{}' sent message: '{}'", phone, message);
                whatsAppService.handleMessage(phone, message);
            }
        } catch (IOException | InterruptedException e) {
            LOGGER.error("Error processing message from {}: {}", phone, e.getMessage(), e);
        }
        return Response.ok().build();
    }

    @GET
    @Path("/download/{fileId}")
    public Response downloadFile(@PathParam("fileId") Long id) {
        MetaFile metaFile = metaFileRepository.find(id);
        if (metaFile == null) {
            return Response.status(Response.Status.NOT_FOUND).entity("MetaFile not found").build();
        }
        String basePath = AppSettings.get().get("data.upload.dir") + "/";
        String fullPath = basePath + metaFile.getFilePath();
        File file = new File(fullPath);
        if (!file.exists()) {
            return Response.status(Response.Status.NOT_FOUND).entity("File not found: " + fullPath).build();
        }
        return Response.ok(file, "application/pdf")
                .header("Content-Disposition", "attachment; filename=\"" + metaFile.getFileName() + "\"")
                .build();
    }
}
