package com.axelor.apps.telephony.utils;

import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConnectionManager {

  private static final Logger logger = LoggerFactory.getLogger(ConnectionManager.class);
  private static ConnectionManager instance;
  private final ManagerConnection connection;

  private ConnectionManager() {
    String host = PropertiesConfig.getProperty("asterisk.host");
    int port = Integer.parseInt(PropertiesConfig.getProperty("asterisk.port"));
    String username = PropertiesConfig.getProperty("asterisk.username");
    String password = PropertiesConfig.getProperty("asterisk.password");

    ManagerConnectionFactory factory = new ManagerConnectionFactory(host, port, username, password);
    connection = factory.createManagerConnection();
  }

  public static synchronized ConnectionManager getInstance() {
    if (instance == null) {
      instance = new ConnectionManager();
    }
    return instance;
  }

  public ManagerConnection getConnection() {
    return connection;
  }
}
