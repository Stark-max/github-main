package com.axelor.apps.telephony.command;

import com.axelor.apps.telephony.command.updaters.VarSetEventUpdater;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.ManagerEvent;
import org.asteriskjava.manager.event.VarSetEvent;

public class VarSetEventCommand implements Command {

  @Override
  public void execute(ManagerEvent event) throws Exception {
    if (!(event instanceof VarSetEvent)) {
      return;
    }
    TelephonyCallManagementRepository repo = Beans.get(TelephonyCallManagementRepository.class);
    VarSetEventUpdater updater = new VarSetEventUpdater((VarSetEvent) event, repo);
    updater.update();
  }
}
