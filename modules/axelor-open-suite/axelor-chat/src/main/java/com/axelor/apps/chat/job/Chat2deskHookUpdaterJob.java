package com.axelor.apps.chat.job;

import com.axelor.apps.base.job.ThreadedJob;
import com.axelor.apps.chat.service.Chat2deskHookService;
import com.axelor.inject.Beans;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Chat2deskHookUpdaterJob extends ThreadedJob {

  private static final Logger logger = LoggerFactory.getLogger(Chat2deskHookUpdaterJob.class);

  @Override
  public void executeInThread(JobExecutionContext context) {
    try {
      Chat2deskHookService hookService = Beans.get(Chat2deskHookService.class);
      hookService.checkHook();
      logger.info("Chat2deskHookUpdaterJob completed successfully.");
    } catch (Exception e) {
      logger.error("Error executing Chat2deskHookUpdaterJob", e);
    }
  }
}
