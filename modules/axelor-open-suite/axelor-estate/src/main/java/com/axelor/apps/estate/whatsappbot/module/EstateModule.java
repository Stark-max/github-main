package com.axelor.apps.estate.whatsappbot.module;

import com.axelor.app.AxelorModule;
import com.axelor.apps.estate.whatsappbot.job.SessionCleanupJob;
import com.axelor.apps.estate.whatsappbot.service.*;

public class EstateModule extends AxelorModule {
    @Override
    protected void configure() {
        bind(SessionCleanupJob.class);
        bind(WhatsAppService.class).to(WhatsAppServiceImpl.class);
        bind(EstateService.class).to(EstateServiceImpl.class);
        bind(UserSessionService.class).to(UserSessionServiceImpl.class);
    }
}
