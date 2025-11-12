package com.axelor.apps.helpdesk.web;

import com.axelor.apps.helpdesk.db.Ticket;
import com.axelor.apps.helpdesk.db.repo.TicketRepository;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TicketDashboardController {

  public void getAllTickets(ActionRequest request, ActionResponse response) {
    try {
      List<Map<String, Object>> ticketData = new ArrayList<>();
      List<Ticket> tickets = Beans.get(TicketRepository.class).all().fetch();

      for (Ticket ticket : tickets) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", ticket.getId());
        data.put("subject", ticket.getSubject());
        data.put(
            "customer",
            ticket.getCustomerPartner() != null ? ticket.getCustomerPartner().getName() : "N/A");
        data.put("description", ticket.getDescription() != null ? ticket.getDescription() : "N/A");
        ticketData.add(data);
      }

      response.setData(ticketData);
    } catch (Exception e) {
      e.printStackTrace();
      response.setError("Unable to fetch ticket data");
    }
  }
}
