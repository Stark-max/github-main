package com.axelor.apps.telephony.rest;

import com.axelor.inject.Beans;
import com.axelor.meta.MetaFiles;
import com.axelor.meta.db.MetaFile;
import com.axelor.meta.db.repo.MetaFileRepository;
import java.io.File;
import java.nio.file.Files;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Path("/audio")
public class TelephonyCallResource {

  private static final Logger logger = LoggerFactory.getLogger(TelephonyCallResource.class);

  @GET
  @Path("/play/{id}")
  @Produces("audio/wav")
  public Response playAudio(@PathParam("id") Long id) {
    try {
      MetaFileRepository metaFileRepository = Beans.get(MetaFileRepository.class);
      MetaFile recording = metaFileRepository.find(id);
      logger.info(recording.toString());
      if (recording == null) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }

      File file = MetaFiles.getPath(recording).toFile();
      logger.info(file.getAbsolutePath());
      logger.info("File exists: {}", file.exists());
      logger.info("File canRead: {}", file.canRead());
      if (!file.exists()) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }

      return Response.ok(Files.readAllBytes(file.toPath()))
          .header("Content-Disposition", "inline; filename=" + recording.getFileName())
          .build();
    } catch (Exception e) {
      return Response.status(Response.Status.INTERNAL_SERVER_ERROR).build();
    }
  }
}
