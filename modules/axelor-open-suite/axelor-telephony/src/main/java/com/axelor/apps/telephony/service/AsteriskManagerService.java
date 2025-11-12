package com.axelor.apps.telephony.service;

import com.axelor.apps.telephony.command.helpers.CommandsExecutor;
import com.axelor.apps.telephony.utils.ConnectionManager;
import com.google.inject.Singleton;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerEventListener;
import org.asteriskjava.manager.event.ManagerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class AsteriskManagerService implements ManagerEventListener {

  private static final Logger logger = LoggerFactory.getLogger(AsteriskManagerService.class);

  private final ManagerConnection connection;
  private final CommandsExecutor commandsExecutor;

  public AsteriskManagerService(String host, int port, String username, String password) {
    this.connection = ConnectionManager.getInstance().getConnection();
    this.commandsExecutor = new CommandsExecutor();
  }

  @Override
  public void onManagerEvent(ManagerEvent event) {
    try {
      //            logger.info("Received event from Asterisk: {}",
      // event.getClass().getSimpleName());
      commandsExecutor.onManagerEvent(event);
    } catch (Exception e) {
      //            logger.error("Event processing error: {}", e.getMessage(), e);
    }
  }

  public void start() {
    try {
      connection.login();
      connection.addEventListener(this);
      logger.info("Connection to Asterisk is established; event listener is added.");
    } catch (Exception e) {
      logger.error("Error connecting to Asterisk: {}", e.getMessage(), e);
    }
  }

  public void stop() {
    try {
      connection.logoff();
      logger.info("Disconnected from Asterisk.");
    } catch (Exception e) {
      logger.error("Error when disconnecting from Asterisk: {}", e.getMessage(), e);
    }
  }
}
