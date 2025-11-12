package com.axelor.apps.chat.utils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Chat2DeskUtils {

  private static final Logger logger = LoggerFactory.getLogger(Chat2DeskUtils.class);
  private static final Pattern EMOJI_PATTERN =
      Pattern.compile(
          "([\\u2700-\\u27BF]|[\\uE000-\\uF8FF]|\\uD83C[\\uDC00-\\uDFFF]|\\uD83D[\\uDC00-\\uDFFF]|[\\u2011-\\u26FF]|\\uD83E[\\uDD10-\\uDDFF])");
  private static final DateTimeFormatter DEFAULT_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private Chat2DeskUtils() {}

  public static LocalDateTime calcTime(int offset) {
    try {
      ZonedDateTime nowUtc = ZonedDateTime.now(ZoneId.of("UTC"));
      ZonedDateTime target =
          nowUtc.withZoneSameInstant(ZoneId.ofOffset("UTC", java.time.ZoneOffset.ofHours(offset)));
      return target.toLocalDateTime();
    } catch (Exception e) {
      logger.error("Error calculating time with offset {}", offset, e);
      return LocalDateTime.now();
    }
  }

  public static String calcTimeFormatted(int offset) {
    return calcTime(offset).format(DEFAULT_FORMATTER);
  }

  public static String removeEmojis(String text) {
    if (text == null || text.isEmpty()) return text;
    try {
      return EMOJI_PATTERN.matcher(text).replaceAll("");
    } catch (Exception e) {
      logger.error("Error removing emojis", e);
      return text;
    }
  }

  public static String cleanText(String text) {
    if (text == null || text.isEmpty()) return text;
    try {
      return removeEmojis(text).trim().replaceAll("\\s+", " ");
    } catch (Exception e) {
      logger.error("Error cleaning text", e);
      return text;
    }
  }

  public static LocalDateTime convertTimeZone(
      LocalDateTime dateTime, int sourceOffset, int targetOffset) {
    if (dateTime == null) return null;
    try {
      ZoneId sourceZone = ZoneId.ofOffset("UTC", java.time.ZoneOffset.ofHours(sourceOffset));
      ZoneId targetZone = ZoneId.ofOffset("UTC", java.time.ZoneOffset.ofHours(targetOffset));
      return dateTime.atZone(sourceZone).withZoneSameInstant(targetZone).toLocalDateTime();
    } catch (Exception e) {
      logger.error("Error converting time zone from {} to {}", sourceOffset, targetOffset, e);
      return dateTime;
    }
  }
}
