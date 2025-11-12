package com.axelor.apps.telephony.web;

import com.axelor.apps.telephony.service.OutboundCallService;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Singleton
@WebServlet(urlPatterns = {"/makecall"})
public class MakeCallServlet extends HttpServlet {

  @Inject private OutboundCallService outboundCallService;

  protected void doPost(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    String from = request.getParameter("from");
    String to = request.getParameter("to");

    String result;
    if (from != null && to != null) {
      outboundCallService.makeOutboundCall(from, to);
      result = "Outbound call initiated.";
    } else {
      result = "Missing 'from' or 'to' parameters.";
    }

    response.setContentType("text/plain;charset=UTF-8");
    try (PrintWriter out = response.getWriter()) {
      out.println(result);
    }
  }

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    response.getWriter().write("MakeCallServlet work!");
  }
}
