package com.axelor.apps.telephony.command;

import com.axelor.apps.telephony.command.updaters.BridgeEventUpdater;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.BridgeEvent;
import org.asteriskjava.manager.event.ManagerEvent;

public class BridgeEventCommand implements Command {

  @Override
  public void execute(ManagerEvent event) throws Exception {
    if (!(event instanceof BridgeEvent)) {
      return;
    }
    TelephonyCallManagementRepository repo = Beans.get(TelephonyCallManagementRepository.class);
    BridgeEventUpdater updater = new BridgeEventUpdater((BridgeEvent) event, repo);
    updater.update();
  }
}
