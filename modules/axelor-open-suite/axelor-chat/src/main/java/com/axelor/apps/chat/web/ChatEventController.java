package com.axelor.apps.chat.web;

import com.axelor.apps.crm.db.Event;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.utils.helpers.date.DurationHelper;
import java.lang.invoke.MethodHandles;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChatEventController {

  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  public void computeFromCalendar(ActionRequest request, ActionResponse response) {

    Event event = request.getContext().asType(Event.class);

    LOG.debug("event : {}", event);

    if (event.getStartDateTime() != null && event.getEndDateTime() != null) {
      Duration duration =
          DurationHelper.computeDuration(event.getStartDateTime(), event.getEndDateTime());
      response.setValue("duration", DurationHelper.getSecondsDuration(duration));
    }
  }
}
