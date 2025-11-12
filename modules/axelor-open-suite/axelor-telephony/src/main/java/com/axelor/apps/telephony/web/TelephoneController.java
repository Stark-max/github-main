package com.axelor.apps.telephony.web;

import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.i18n.I18n;
import com.axelor.meta.db.MetaFile;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import java.net.URI;
import javax.ws.rs.core.UriBuilder;

public class TelephoneController {

  public void playerView(ActionRequest request, ActionResponse response) {
    try {
      MetaFile recording = (MetaFile) request.getContext().get("recordingPath");
      if (recording == null) {
        response.setInfo(I18n.get("No record found!"));
        return;
      }
      String recordingId = recording.getId().toString();

      UriBuilder ub = UriBuilder.fromUri("public/index.html");
      ub.queryParam("recording", recordingId);
      URI audioPlayerURI = ub.build();

      response.setView(
          ActionView.define(I18n.get("Audio player"))
              .add("html", audioPlayerURI.toString())
              .param("popup", "true")
              .param("popup-width", "600")
              .param("popup-height", "400")
              .map());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }
}
