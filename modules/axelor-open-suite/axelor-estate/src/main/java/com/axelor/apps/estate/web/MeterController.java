package com.axelor.apps.estate.web;

import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.repo.MeterManagementRepository;
import com.axelor.apps.estate.service.MeterService;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.google.inject.Inject;
import java.lang.invoke.MethodHandles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wslite.json.JSONArray;
import wslite.json.JSONObject;

public class MeterController {
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  protected MeterService meterService;

  @Inject
  public MeterController(MeterService meterService) {
    this.meterService = meterService;
  }

  public void meterView(ActionRequest request, ActionResponse response) {
    try {
      Meter meter = request.getContext().asType(Meter.class);
      response.setView(
          ActionView.define(I18n.get("Meter"))
              .model(Meter.class.getName())
              .add("form", "meter-form")
              .param("show-toolbar", "true")
              .param("show-confirm", "true")
              .context("_showRecord", meter.getId())
              .map());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
      LOG.error("Error displaying meter view", e);
    }
  }

  public void meterCheckApi(ActionRequest request, ActionResponse response) {
    try {
      Meter meter = request.getContext().asType(Meter.class);
      LOG.debug("Checking meter: {}", meter.getMeterName());
      JSONArray jsonArray = meterService.checkMeter(meter);
      Meter dbMeter =
          Beans.get(MeterManagementRepository.class).findMeterByNumber(meter.getMeterName());

      if (dbMeter != null && dbMeter.getMeterEstate() != null) {
        response.setValue("meterName", "");
        response.setAlert(
            "Meter already exists in database for estate: "
                + dbMeter.getMeterEstate().getViewTitleEstate());
        LOG.info(
            "Meter exists in database: MeterName={}, Estate={}",
            meter.getMeterName(),
            dbMeter.getMeterEstate());
        return;
      }
      LOG.info("Checking meter by api: {}", meter);

      if (jsonArray == null) {
        LOG.info("No data received from API");
        response.setValue("meterName", "");
        return;
      }

      boolean meterFound = false;
      for (int i = 0; i < jsonArray.length(); i++) {
        JSONObject meterObject = jsonArray.getJSONObject(i);
        double meterValue = meterObject.getDouble("value");
        String meterId = meterObject.getString("id");

        LOG.debug("Meter ID: {}, Value: {}", meterId, meterValue);

        if (meterId.equals("2.1." + meter.getMeterName())) {
          response.setInfo("Meter exists!");
          LOG.info("Meter exists: ID={}, Value={}", meterId, meterValue);
          meterFound = true;
          break;
        }
      }

      if (!meterFound) {
        response.setAlert("Meter not found!");
        response.setCanClose(true);
        LOG.warn("Meter not found: {}", meter.getMeterName());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
      LOG.error("Error checking meter API", e);
      response.setCanClose(true);
    }
  }
}
