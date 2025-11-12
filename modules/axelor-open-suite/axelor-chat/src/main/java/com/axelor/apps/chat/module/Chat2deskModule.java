package com.axelor.apps.chat.module;

import com.axelor.app.AxelorModule;
import com.axelor.apps.chat.job.Chat2deskHookUpdaterJob;
import com.axelor.apps.chat.service.*;

public class Chat2deskModule extends AxelorModule {
  @Override
  protected void configure() {
    bind(InitService.class).asEagerSingleton();
    bind(AxelorCrmService.class).asEagerSingleton();
    bind(MessageQueueService.class).asEagerSingleton();
    bind(Chat2deskHookUpdaterJob.class);
  }
}
