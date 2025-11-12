package com.axelor.apps.telephony.command;

import com.axelor.apps.telephony.command.updaters.DialEventUpdater;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.DialBeginEvent;
import org.asteriskjava.manager.event.DialEvent;
import org.asteriskjava.manager.event.ManagerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DialEventCommand implements Command {

  private static final Logger logger = LoggerFactory.getLogger(DialEventCommand.class);

  @Override
  public void execute(ManagerEvent event) throws Exception {
    if (!(event instanceof DialEvent) && !(event instanceof DialBeginEvent)) {
      return;
    }
    TelephonyCallManagementRepository repo = Beans.get(TelephonyCallManagementRepository.class);

    DialEventUpdater updater;
    if (event instanceof DialEvent) {
      updater = new DialEventUpdater((DialEvent) event, repo);
    } else {
      updater = new DialEventUpdater((DialBeginEvent) event, repo);
    }

    updater.update();
  }
}
