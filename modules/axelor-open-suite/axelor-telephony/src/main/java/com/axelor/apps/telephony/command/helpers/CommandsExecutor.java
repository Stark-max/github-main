package com.axelor.apps.telephony.command.helpers;

import com.axelor.apps.telephony.command.Command;
import org.asteriskjava.manager.ManagerEventListener;
import org.asteriskjava.manager.event.ManagerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CommandsExecutor implements ManagerEventListener {

  private static final Logger logger = LoggerFactory.getLogger(CommandsExecutor.class);

  public CommandsExecutor() {}

  @Override
  public void onManagerEvent(ManagerEvent event) {
    try {
      //            logger.info("CommandsExecutor: event received {}",
      // event.getClass().getSimpleName());
      Command command = CommandsFactory.createCommand(event);
      if (command != null) {
        command.execute(event);
      } else {
        //                logger.warn("There is no command for the event: {}",
        // event.getClass().getSimpleName());
      }
    } catch (Exception e) {
      logger.error("Error in CommandsExecutor", e);
    }
  }
}
