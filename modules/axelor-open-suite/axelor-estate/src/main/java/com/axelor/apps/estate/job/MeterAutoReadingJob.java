package com.axelor.apps.estate.job;

import com.axelor.apps.base.job.ThreadedJob;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.repo.MeterRepository;
import com.axelor.apps.estate.service.generator.MeterServiceReadingGenerator;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.util.List;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MeterAutoReadingJob extends ThreadedJob {

  private static final Logger logger = LoggerFactory.getLogger(MeterAutoReadingJob.class);

  @Inject private MeterServiceReadingGenerator readingGenerator;

  @Override
  public void executeInThread(JobExecutionContext context) throws JobExecutionException {
    try {
      List<Meter> meters = Beans.get(MeterRepository.class).all().fetch();
      logger.info("Meters found: {}", meters.size());
      readingGenerator.generateReadingForMeter(meters);
    } catch (Exception e) {
      logger.error("Error executing meter auto reading job", e);
      throw new JobExecutionException("Error executing meter auto reading job", e);
    }
  }
}
