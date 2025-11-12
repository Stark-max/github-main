package com.axelor.apps.base.web;

import com.axelor.apps.base.db.FileField;
import com.axelor.apps.base.service.advanced.imports.FileFieldService;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FileFieldController {

  private static final Logger logger = LoggerFactory.getLogger(FileFieldController.class);

  public void fillType(ActionRequest request, ActionResponse response) {
    try {
      FileField fileField = request.getContext().asType(FileField.class);
      fileField = Beans.get(FileFieldService.class).fillType(fileField);
      logger.info("Filling file field: " + fileField);
      response.setValues(fileField);

    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }
}
