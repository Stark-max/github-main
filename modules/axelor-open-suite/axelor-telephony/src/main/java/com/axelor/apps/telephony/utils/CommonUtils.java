package com.axelor.apps.telephony.utils;

import com.axelor.apps.telephony.db.CallStatus;
import com.axelor.apps.telephony.db.CallType;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.asteriskjava.manager.event.*;

public class CommonUtils {

  private CommonUtils() {}

  private static final Map<String, CallType> CALL_TYPE_MAP;

  static {
    Map<String, CallType> map = new HashMap<>();
    map.put("outbound", CallType.OUTBOUND);
    map.put("inbound", CallType.INBOUND);
    map.put("missed", CallType.MISSED);
    // Добавьте дополнительные типы по мере необходимости
    CALL_TYPE_MAP = Collections.unmodifiableMap(map);
  }

  public static String normalizeSourceIdentifier(String uniqueId) {
    if (uniqueId == null) return null;
    int dotIndex = uniqueId.indexOf('.');
    if (dotIndex != -1) {
      return uniqueId.substring(0, dotIndex);
    }
    return uniqueId;
  }

  public static interface DialStatusExtractor {
    String extract(ManagerEvent event);
  }

  // "Заглушка", которая всегда возвращает null.
  private static final DialStatusExtractor DUMMY_EXTRACTOR =
      new DialStatusExtractor() {
        @Override
        public String extract(ManagerEvent event) {
          return null;
        }
      };

  // Карта сопоставления классов событий с их извлекателями.
  private static final Map<Class<? extends ManagerEvent>, DialStatusExtractor> EXTRACTORS;

  static {
    Map<Class<? extends ManagerEvent>, DialStatusExtractor> map = new HashMap<>();
    map.put(
        DialEvent.class,
        new DialStatusExtractor() {
          @Override
          public String extract(ManagerEvent event) {
            return ((DialEvent) event).getDialStatus();
          }
        });
    map.put(
        DialBeginEvent.class,
        new DialStatusExtractor() {
          @Override
          public String extract(ManagerEvent event) {
            return ((DialBeginEvent) event).getDialStatus();
          }
        });
    EXTRACTORS = Collections.unmodifiableMap(map);
  }

  // Карта сопоставления нормализованных значений dialStatus с CallStatus.
  private static final Map<String, CallStatus> DISPOSITION_MAP;

  static {
    Map<String, CallStatus> map = new HashMap<>();
    map.put("ANSWER", CallStatus.ANSWERED);
    map.put("BUSY", CallStatus.BUSY);
    map.put("CHANUNAVAIL", CallStatus.BUSY);
    map.put("CONGESTION", CallStatus.BUSY);
    map.put("NOANSWER", CallStatus.NO_ANSWER);
    map.put("FAILED", CallStatus.FAILED);
    map.put("CANCEL", CallStatus.FAILED);
    map.put("DONTCALL", CallStatus.FAILED);
    map.put("TORTURE", CallStatus.FAILED);
    map.put("INVALIDARGS", CallStatus.FAILED);
    DISPOSITION_MAP = Collections.unmodifiableMap(map);
  }

  // Переписанный метод без явных условных операторов и лямбда-выражений.
  public static CallStatus mapStatus(ManagerEvent event) {
    DialStatusExtractor extractor = EXTRACTORS.getOrDefault(event.getClass(), DUMMY_EXTRACTOR);
    String dialStatus = extractor.extract(event);
    String normalizedStatus =
        Optional.ofNullable(dialStatus)
            .map(
                new Function<String, String>() {
                  @Override
                  public String apply(String s) {
                    return s.toUpperCase();
                  }
                })
            .orElse(null);
    return DISPOSITION_MAP.get(normalizedStatus);
  }

  public static CallType mapCallType(String type) {
    if (type == null) {
      return CallType.MISSED;
    }
    CallType callType = CALL_TYPE_MAP.get(type.toLowerCase());
    return callType != null ? callType : CallType.MISSED;
  }
}
