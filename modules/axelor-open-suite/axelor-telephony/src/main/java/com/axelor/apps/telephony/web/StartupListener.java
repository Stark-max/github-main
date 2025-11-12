package com.axelor.apps.telephony.web;

import com.axelor.apps.telephony.service.TelephonyStartupService;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class StartupListener {

  private static final Logger log = LoggerFactory.getLogger(StartupListener.class);

  @Inject private TelephonyStartupService telephonyStartupService;

//    public void onAppStartup(@Observes StartupEvent event) {
//      log.info("[TelephonyStartupListener] Caught StartupEvent -> initializing Telephony...");
//      telephonyStartupService.init();
//      log.info("[TelephonyStartupListener] Telephony init complete.");
//    }
}
