package com.axelor.common;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;

public class PropertiesUtils {
  public PropertiesUtils() {}

  public static Properties loadProperties(File var0) throws IOException {
    return loadProperties(var0.toPath());
  }

  public static Properties loadProperties(Path var0) throws IOException {
    return loadProperties(var0.toUri().toURL());
  }

  public static Properties loadProperties(URL var0) throws IOException {
    Properties var1 = new Properties();
    if (var0 == null) {
      return var1;
    } else {
      InputStream var2 = var0.openStream();

      try {
        InputStreamReader var3 = new InputStreamReader(var2, StandardCharsets.UTF_8);

        try {
          var1.load(var3);
        } catch (Throwable var8) {
          try {
            var3.close();
          } catch (Throwable var7) {
            var8.addSuppressed(var7);
          }

          throw var8;
        }

        var3.close();
      } catch (Throwable var9) {
        if (var2 != null) {
          try {
            var2.close();
          } catch (Throwable var6) {
            var9.addSuppressed(var6);
          }
        }

        throw var9;
      }

      if (var2 != null) {
        var2.close();
      }

      return var1;
    }
  }

  public static Map<String, String> propertiesToMap(Properties var0) {
    HashMap var1 = new HashMap();
    synchronized (var0) {
      Iterator var3 = var0.entrySet().iterator();

      while (var3.hasNext()) {
        Map.Entry var4 = (Map.Entry) var3.next();
        var1.put(String.valueOf(var4.getKey()), String.valueOf(var4.getValue()));
      }

      return var1;
    }
  }
}
