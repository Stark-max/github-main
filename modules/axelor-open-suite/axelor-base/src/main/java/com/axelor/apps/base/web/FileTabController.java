package com.axelor.apps.base.web;

import com.axelor.apps.base.db.FileTab;
import com.axelor.apps.base.db.repo.FileTabRepository;
import com.axelor.apps.base.exceptions.BaseExceptionMessage;
import com.axelor.apps.base.service.advanced.imports.ActionService;
import com.axelor.apps.base.service.advanced.imports.FileTabService;
import com.axelor.apps.base.service.advanced.imports.SearchCallService;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.db.MetaJsonField;
import com.axelor.meta.db.repo.MetaJsonFieldRepository;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FileTabController {

  private static final Logger logger = LoggerFactory.getLogger(FileTabController.class);

  public void updateFields(ActionRequest request, ActionResponse response) {
    //    logger.info("Entering updateFields method. Let's update some fields!");
    try {
      Context context = request.getContext();
      Map<String, Object> map = context.getParent();
      if (map == null || (boolean) map.get("isConfigInFile") == true) {
        //        logger.info("Skipping updateFields: either context parent is null or
        // 'isConfigInFile' is true. Sometimes, configuration likes to keep its secrets.");
        return;
      }

      FileTab fileTab = context.asType(FileTab.class);
      Beans.get(FileTabService.class).updateFields(fileTab);
      response.setValue("fileFieldList", fileTab.getFileFieldList());
      //      logger.info("updateFields completed successfully for FileTab id: {}",
      // fileTab.getId());
    } catch (Exception e) {
      //      logger.info("Exception in updateFields: {}", e.getMessage());
      TraceBackService.trace(response, e);
    }
  }

  public void compute(ActionRequest request, ActionResponse response) {
    //    logger.info("Entering compute method. Buckle up, computation is coming!");
    try {
      FileTab fileTab = request.getContext().asType(FileTab.class);
      //      logger.info("Computing values for FileTab id: {}", fileTab.getId());
      fileTab = Beans.get(FileTabService.class).compute(fileTab);
      response.setValues(fileTab);
      //      logger.info("compute completed successfully for FileTab id: {}", fileTab.getId());
    } catch (Exception e) {
      //      logger.info("Exception in compute: {}", e.getMessage());
      TraceBackService.trace(response, e);
    }
  }

  public void showRecord(ActionRequest request, ActionResponse response) {
    //    logger.info("Entering showRecord method. Time to shine the spotlight on our records!");
    try {
      FileTab fileTab = request.getContext().asType(FileTab.class);
      //      logger.info("Fetching FileTab record with id: {}", fileTab.getId());
      fileTab = Beans.get(FileTabRepository.class).find(fileTab.getId());

      String btnName = request.getContext().get("_signal").toString();
      //      logger.info("Button signal received: {}", btnName);
      String fieldName = StringUtils.substringBetween(btnName, "show", "Btn");
      //      logger.info("Extracted field name: {}", fieldName);

      MetaJsonField jsonField =
          Beans.get(MetaJsonFieldRepository.class)
              .all()
              .filter(
                  "self.name = ?1 AND self.type = 'many-to-many' AND self.model = ?2 AND self.modelField = 'attrs'",
                  fieldName,
                  fileTab.getClass().getName())
              .fetchOne();

      if (jsonField == null) {
        //        logger.info("No MetaJsonField found for field: {}", fieldName);
        return;
      }

      String ids = Beans.get(FileTabService.class).getShowRecordIds(fileTab, jsonField.getName());
      //      logger.info("Retrieved show record ids: {}", ids);

      response.setView(
          ActionView.define(I18n.get(jsonField.getTitle()))
              .model(jsonField.getTargetModel())
              .add("grid", jsonField.getGridView())
              .add("form", jsonField.getFormView())
              .domain("self.id IN (" + ids + ")")
              .map());
      //      logger.info("showRecord view set successfully for MetaJsonField: {}",
      // jsonField.getName());
    } catch (Exception e) {
      //      logger.info("Exception in showRecord: {}", e.getMessage());
      TraceBackService.trace(response, e);
    }
  }

  public void validateActions(ActionRequest request, ActionResponse response) {
    //    logger.info("Entering validateActions method. Time for a quick action check!");
    FileTab fileTab = request.getContext().asType(FileTab.class);

    if (StringUtils.isEmpty(fileTab.getActions())) {
      //      logger.info("No actions defined for FileTab id: {}. Skipping action validation.",
      // fileTab.getId());
      return;
    }

    ActionService actionService = Beans.get(ActionService.class);
    if (!actionService.validate(fileTab.getActions())) {
      String errorMsg =
          String.format(
              BaseExceptionMessage.ADVANCED_IMPORT_LOG_10, fileTab.getMetaModel().getName());
      //      logger.info("Action validation failed for FileTab id: {}: {}", fileTab.getId(),
      // errorMsg);
      response.setError(errorMsg);
    } else {
      //      logger.info("Actions validated successfully for FileTab id: {}", fileTab.getId());
    }
  }

  public void validateSearchCall(ActionRequest request, ActionResponse response) {
    //    logger.info("Entering validateSearchCall method. Let's search for validation!");
    FileTab fileTab = request.getContext().asType(FileTab.class);

    SearchCallService searchCallService = Beans.get(SearchCallService.class);

    if (!searchCallService.validate(fileTab.getSearchCall())) {
      String errorMsg =
          String.format(
              BaseExceptionMessage.ADVANCED_IMPORT_LOG_11, fileTab.getMetaModel().getName());
      //      logger.info("SearchCall validation failed for FileTab id: {}: {}", fileTab.getId(),
      // errorMsg);
      response.setError(errorMsg);
    } else {
      //      logger.info("SearchCall validated successfully for FileTab id: {}", fileTab.getId());
    }
  }
}
