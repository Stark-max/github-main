package com.axelor.apps.estate.web;

import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.db.Reading;
import com.axelor.i18n.I18n;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import java.lang.invoke.MethodHandles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ReadingController {
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  public void readingView(ActionRequest request, ActionResponse response) {
    try {
      Reading reading = request.getContext().asType(Reading.class);
      response.setView(
          ActionView.define(I18n.get("Reading"))
              .model(Reading.class.getName())
              .add("form", "reading-form")
              .param("show-toolbar", "true")
              .param("show-confirm", "true")
              .context("_showRecord", reading.getId())
              .map());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }
}
