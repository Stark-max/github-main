package com.axelor.apps.estate.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class UnifiedReceiptServiceUtil {
  public static boolean isEmpty(String s) {
    return s == null || s.trim().isEmpty();
  }

  public static BigDecimal parseDecimal(String value) {
    if (isEmpty(value)) {
      return BigDecimal.ZERO;
    }
    try {
      String normalizedValue = value.trim().replace(',', '.').replaceAll("\\s", "");
      return new BigDecimal(normalizedValue);
    } catch (NumberFormatException e) {
      return BigDecimal.ZERO;
    }
  }

  public static Integer parseInteger(String s) {
    if (isEmpty(s)) return null;
    try {
      return Integer.parseInt(s.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  public static String formatDecimal(BigDecimal amount) {
    if (amount == null) {
      return "0.00";
    }
    return String.format("%.2f", amount);
  }
}
