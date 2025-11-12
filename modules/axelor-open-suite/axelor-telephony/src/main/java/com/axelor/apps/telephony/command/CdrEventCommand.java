package com.axelor.apps.telephony.command;

import com.axelor.apps.telephony.command.updaters.CdrEventUpdater;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.CdrEvent;
import org.asteriskjava.manager.event.ManagerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CdrEventCommand implements Command {

  private static final Logger logger = LoggerFactory.getLogger(CdrEventCommand.class);

  @Override
  public void execute(ManagerEvent event) throws Exception {
    if (!(event instanceof CdrEvent)) {
      return;
    }
    TelephonyCallManagementRepository repo = Beans.get(TelephonyCallManagementRepository.class);
    CdrEventUpdater updater = new CdrEventUpdater((CdrEvent) event, repo);
    updater.update();
  }
}
