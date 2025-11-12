package com.axelor.apps.telephony.command.helpers;

import com.axelor.apps.telephony.command.*;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import org.asteriskjava.manager.event.ManagerEvent;

public class CommandsFactory {

  private static final Map<String, Class<?>> eventProcessors = new HashMap<>();

  static {
    eventProcessors.put("BridgeEvent", BridgeEventCommand.class);
    eventProcessors.put("CdrEvent", CdrEventCommand.class);
    eventProcessors.put("DialEvent", DialEventCommand.class);
    eventProcessors.put("DialBeginEvent", DialEventCommand.class);
    eventProcessors.put("HangupEvent", HangupEventCommand.class);
    eventProcessors.put("VarSetEvent", VarSetEventCommand.class);
  }

  private CommandsFactory() {}

  public static Command createCommand(ManagerEvent event)
      throws InstantiationException,
          IllegalAccessException,
          ClassNotFoundException,
          NoSuchMethodException,
          InvocationTargetException {

    String simpleEventName = event.getClass().getSimpleName();
    if (eventProcessors.containsKey(simpleEventName)) {
      Class<?> cls = eventProcessors.get(simpleEventName);
      return (Command) cls.getDeclaredConstructor().newInstance();
    }
    return null;
  }
}
