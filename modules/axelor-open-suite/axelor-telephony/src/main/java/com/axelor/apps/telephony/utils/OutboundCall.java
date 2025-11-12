package com.axelor.apps.telephony.utils;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.response.ManagerResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OutboundCall {

  private static final Logger logger = LoggerFactory.getLogger(OutboundCall.class);
  private final String from;
  private final String to;
  private final String context;
  private final String priority;
  private final Map<String, String> variables;

  public OutboundCall(
      String from, String to, String context, String priority, Map<String, String> variables) {
    this.from = from;
    this.to = to;
    this.context = context;
    this.priority = priority;
    this.variables = variables != null ? variables : new HashMap<>();
  }

  public String execute() {
    ManagerConnection connection = ConnectionManager.getInstance().getConnection();
    try {
      OriginateAction originateAction = new OriginateAction();
      originateAction.setChannel("SIP/" + from); // Или другой протокол
      originateAction.setContext(context);
      originateAction.setExten(to);
      originateAction.setPriority(Integer.parseInt(priority));
      originateAction.setCallerId(from);
      originateAction.setVariables(variables);

      connection.login();

      ManagerResponse response = connection.sendAction(originateAction, 30000);

      // Не нужно логофаться здесь, если соединение будет использоваться далее
      // connection.logoff();

      logger.info("Outbound call initiated: {}", response.getResponse());
      return response.getResponse();
    } catch (IOException
        | org.asteriskjava.manager.AuthenticationFailedException
        | org.asteriskjava.manager.TimeoutException e) {
      logger.error("Failed to initiate outbound call", e);
      connection.logoff();
      return "Error: " + e.getMessage();
    }
  }
}
