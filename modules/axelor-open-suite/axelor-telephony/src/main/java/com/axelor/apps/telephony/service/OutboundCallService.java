package com.axelor.apps.telephony.service;

import com.axelor.apps.telephony.utils.OutboundCall;
import com.google.inject.Singleton;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class OutboundCallService {
  private static final Logger logger = LoggerFactory.getLogger(OutboundCallService.class);

  public void makeOutboundCall(String from, String to) {
    Map<String, String> variables = new HashMap<>();
    variables.put("someVariable", "someValue"); // Добавьте необходимые переменные

    OutboundCall outboundCall = new OutboundCall(from, to, "default", "1", variables);
    String response = outboundCall.execute();
    logger.info("Outbound call response: {}", response);
  }
}
