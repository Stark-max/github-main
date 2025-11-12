package com.axelor.apps.estate.job;

import com.axelor.apps.estate.service.EstateSyncService;
import com.axelor.inject.Beans;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

public class EstateMunicipalEnterpriseJob implements Job {

  @Override
  public void execute(JobExecutionContext ctx) throws JobExecutionException {
    try {
      Beans.get(EstateSyncService.class).pullMEData();
    } catch (Exception e) {
      throw new JobExecutionException(e);
    }
  }
}
