package com.axelor.csv.script;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.service.ImportEstateHelper;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ImportEstateByEni {

  private static final Logger log = LoggerFactory.getLogger(ImportEstateByEni.class);

  @Inject private ImportEstateHelper helper;

  @Transactional(rollbackOn = Exception.class)
  public Object afterBind(Object bean, Map<String, Object> rawValues) {
    ClassLoader originalContextClassLoader = Thread.currentThread().getContextClassLoader();

    try {
      Thread.currentThread().setContextClassLoader(this.getClass().getClassLoader());

      rawValues.remove(null);
      String rawAddress = toString(rawValues.get("address"));

      if (rawAddress == null || rawAddress.isBlank()) {
        log.warn("Строка пропущена: отсутствует адрес. Данные: {}", rawValues);
        return null;
      }

      AddrParts addrParts = helper.parseAddress(rawAddress);

      String estateStateCode = rawValues.get("estateStateCode").toString();
      Integer floor =
          rawValues.get("floor") != null
              ? Integer.valueOf(rawValues.get("floor").toString())
              : null;
      BigDecimal estateArea = parseDecimal(rawValues.get("estateArea"));
      String estateType =
          rawValues.get("estateType") != null ? rawValues.get("estateType").toString() : null;

      addrParts =
          new AddrParts(
              addrParts.street(),
              addrParts.houseNum(),
              addrParts.apartmentNum(),
              addrParts.liter(),
              addrParts.needsReview(),
              addrParts.reviewComment(),
              estateStateCode,
              floor,
              estateArea,
              estateType);

      if (addrParts.street != null) {
        if (addrParts.street.equals("1 мкр")) {
          addrParts =
              new AddrParts(
                  "1 мкр.",
                  addrParts.houseNum(),
                  addrParts.apartmentNum(),
                  addrParts.liter(),
                  addrParts.needsReview(),
                  addrParts.reviewComment(),
                  estateStateCode,
                  floor,
                  estateArea,
                  estateType);
        } else if (addrParts.street.equals("3 мкр")) {
          addrParts =
              new AddrParts(
                  "3 мкр.",
                  addrParts.houseNum(),
                  addrParts.apartmentNum(),
                  addrParts.liter(),
                  addrParts.needsReview(),
                  addrParts.reviewComment(),
                  estateStateCode,
                  floor,
                  estateArea,
                  estateType);
        } else if (addrParts.street.equals("мкр")) {
          addrParts =
              new AddrParts(
                  "мкр.",
                  addrParts.houseNum(),
                  addrParts.apartmentNum(),
                  addrParts.liter(),
                  addrParts.needsReview(),
                  addrParts.reviewComment(),
                  estateStateCode,
                  floor,
                  estateArea,
                  estateType);
        }
      }

      Estate estate = null;

      estate = helper.findEstateByAddress(addrParts);

      if (estate == null) {
        estate = new Estate();
      }
      helper.fillEstateFromCsvRow(estate, rawValues, addrParts);
      return helper.saveEstate(estate);
    } catch (Exception e) {
      log.error(
          "КРИТИЧЕСКАЯ ОШИБКА: Не удалось обработать строку. Транзакция отменена. Данные: {}",
          e.getMessage());
      return null;
    } finally {
      Thread.currentThread().setContextClassLoader(originalContextClassLoader);
    }
  }

  private String toString(Object raw) {
    return raw != null ? Objects.toString(raw, "").trim() : null;
  }

  public record AddrParts(
      String street,
      Integer houseNum,
      Integer apartmentNum,
      String liter,
      boolean needsReview,
      String reviewComment,
      String estateStateCode,
      Integer floor,
      BigDecimal estateArea,
      String estateType) {

    public AddrParts(
        String street,
        Integer houseNum,
        Integer apartmentNum,
        String liter,
        boolean needsReview,
        String reviewComment) {
      this(
          street,
          houseNum,
          apartmentNum,
          liter,
          needsReview,
          reviewComment,
          null,
          null,
          null,
          null);
    }
  }

  private BigDecimal parseDecimal(Object raw) {
    if (raw == null) {
      return null;
    }
    try {
      BigDecimal bd = new BigDecimal(raw.toString().replace(',', '.'));
      return bd;
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
