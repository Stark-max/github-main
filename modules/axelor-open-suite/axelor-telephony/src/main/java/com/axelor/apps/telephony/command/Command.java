package com.axelor.apps.telephony.command;

import org.asteriskjava.manager.event.ManagerEvent;

public interface Command {
  void execute(ManagerEvent var1) throws Exception;
}
