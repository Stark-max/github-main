package com.axelor.apps.estate.whatsappbot.job;

import com.axelor.apps.estate.whatsappbot.service.UserSessionService;
import com.google.inject.Inject;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SessionCleanupJob implements Job {

    @Inject private UserSessionService userSessionService;

    private final static Logger LOGGER = LoggerFactory.getLogger(SessionCleanupJob.class);

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        try {
            userSessionService.cleanExpiredSessions();
            LOGGER.info("The \"Cleaning sessions in WhatsApp ConcurrentHashMap\" task has completed successfully!");
        }catch (Exception e) {
            LOGGER.error("Something went wrong: {}", e.getMessage());
        }
    }
}
