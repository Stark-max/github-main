package com.axelor.apps.telephony.service;

import com.axelor.apps.telephony.utils.PropertiesConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TelephonyStartupService {

  private static final Logger log = LoggerFactory.getLogger(TelephonyStartupService.class);

  private AsteriskManagerService managerService;
  private boolean started = false;

  public synchronized void init() {
    if (started) {
      return;
    }
    started = true;

    String host = PropertiesConfig.getProperty("asterisk.host");
    int port = Integer.parseInt(PropertiesConfig.getProperty("asterisk.port"));
    String user = PropertiesConfig.getProperty("asterisk.username");
    String pass = PropertiesConfig.getProperty("asterisk.password");

    log.info("Starting AsteriskManagerService with host={}, port={}, user={}", host, port, user);

    managerService = new AsteriskManagerService(host, port, user, pass);
    managerService.start();

    log.info("TelephonyStartupService init() done, AsteriskManagerService started.");
  }

  public synchronized void stop() {
    if (!started) return;
    started = false;

    if (managerService != null) {
      managerService.stop();
      log.info("AsteriskManagerService stopped.");
    }
  }
}
