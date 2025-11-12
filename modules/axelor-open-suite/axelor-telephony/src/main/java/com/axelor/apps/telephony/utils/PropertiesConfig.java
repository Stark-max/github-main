package com.axelor.apps.telephony.utils;

import java.io.InputStream;
import java.util.Properties;

public class PropertiesConfig {

  private static final String PROPERTIES_FILE = "application.properties";
  private static final Properties props = new Properties();

  static {
    try (InputStream is =
        PropertiesConfig.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
      if (is != null) {
        props.load(is);
      } else {
        throw new RuntimeException("application.properties не найден в classpath!");
      }
    } catch (Exception e) {
      throw new RuntimeException("Ошибка загрузки файла application.properties", e);
    }
  }

  private PropertiesConfig() {}

  public static String getProperty(String name) {
    return props.getProperty(name, "");
  }
}
