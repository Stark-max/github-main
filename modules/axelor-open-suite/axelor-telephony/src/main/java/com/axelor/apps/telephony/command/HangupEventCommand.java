package com.axelor.apps.telephony.command;

import com.axelor.apps.telephony.command.updaters.HangupEventUpdater;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.HangupEvent;
import org.asteriskjava.manager.event.ManagerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HangupEventCommand implements Command {

  private static final Logger logger = LoggerFactory.getLogger(HangupEventCommand.class);

  @Override
  public void execute(ManagerEvent event) throws Exception {
    if (!(event instanceof HangupEvent)) {
      return;
    }
    TelephonyCallManagementRepository repo = Beans.get(TelephonyCallManagementRepository.class);
    HangupEventUpdater updater = new HangupEventUpdater((HangupEvent) event, repo);

    updater.update();
  }
}
