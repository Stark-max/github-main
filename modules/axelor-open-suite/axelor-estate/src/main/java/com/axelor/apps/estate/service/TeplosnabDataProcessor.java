package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.estate.util.UnifiedReceiptServiceUtil;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TeplosnabDataProcessor implements SupplierDataProcessor {

  private static final Logger log = LoggerFactory.getLogger(TeplosnabDataProcessor.class);

  @Override
  public boolean supports(Partner supplier) {
    String name = supplier.getName().toLowerCase();
    return name.contains("теплоснабжение") || name.contains("тепло");
  }

  @Override
  public Map<String, String> getHeaderMapping() {
    Map<String, String> mapping = new HashMap<>();

    mapping.put("accountNumber", "Лиц. счет");
    mapping.put("fullName", "Фамилия");
    mapping.put("address", "Адрес");

    mapping.put("startBalance", "Сальдо на начало");
    mapping.put("startPenaltyBalance", "В т.ч Сальдо по пени");
    mapping.put("chargedForPeriod", "Всего к оплате");
    mapping.put("chargedPenalty", "Пени   Всего");
    mapping.put("paidAmount", "Итого оплачено");
    mapping.put("endBalance", "Сальдо на конец");

    return mapping;
  }

  @Override
  public Set<String> getRequiredCanonicalHeaders() {
    return Set.of("accountNumber", "address");
  }

  @Override
  public UnifiedReceiptServiceImpl.AddrParts parseAddress(String rawAddress) {
    if (UnifiedReceiptServiceUtil.isEmpty(rawAddress)) {
      return null;
    }

    String cleanAddress =
        rawAddress
            .trim()
            .replaceAll("\\s{2,}", " ")
            .replaceAll("(?i)\\s*пр[.]?\\s*", " ")
            .replaceAll("(?<=\\d)\\s*-\\s*(?=[а-яА-Яa-zA-Z])", "")
            .replaceAll("\\s*-\\s*", "-");

    Pattern flatPattern = Pattern.compile("^(.*)-(\\d+)$");
    Matcher flatMatcher = flatPattern.matcher(cleanAddress);

    String addressPart;
    Integer flatNum = null;

    if (flatMatcher.matches()) {
      addressPart = flatMatcher.group(1).trim();
      flatNum = UnifiedReceiptServiceUtil.parseInteger(flatMatcher.group(2));
    } else {
      addressPart = cleanAddress;
    }

    return parseStreetAndHouse(addressPart, rawAddress, flatNum);
  }

  private UnifiedReceiptServiceImpl.AddrParts parseStreetAndHouse(
      String addressPart, String originalAddress, Integer flatNum) {
    Pattern housePattern = Pattern.compile("^(.*?)\\s+([\\d].*)$");
    Matcher houseMatcher = housePattern.matcher(addressPart);

    if (houseMatcher.matches()) {
      String streetPartRaw = houseMatcher.group(1).trim();
      String housePartRaw = houseMatcher.group(2).trim();

      String houseNumberOnly = housePartRaw.replaceAll("\\D+", "");
      String literOnly =
          housePartRaw.replaceAll("\\d+", "").replace("-", "");

      Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(houseNumberOnly);

      return new UnifiedReceiptServiceImpl.AddrParts(
          streetPartRaw, houseNum, !literOnly.isEmpty() ? literOnly.toUpperCase() : null, flatNum);
    }

    log.warn(
        "Не удалось распознать структуру 'Улица + Дом' в адресе: '{}'. Сохраняем целиком.",
        originalAddress);
    return new UnifiedReceiptServiceImpl.AddrParts(originalAddress, null, null, null);
  }

  @Override
  public void normalizeRecord(Map<String, String> record) {
    String accountNumber = record.get("accountNumber");
    log.debug("[TEPLO] Normalizing record for account: {}", accountNumber);

    BigDecimal startBalance = UnifiedReceiptServiceUtil.parseDecimal(record.get("startBalance"));
    BigDecimal chargedForPeriod = UnifiedReceiptServiceUtil.parseDecimal(record.get("chargedForPeriod"));
    BigDecimal chargedPenalty = UnifiedReceiptServiceUtil.parseDecimal(record.get("chargedPenalty"));
    BigDecimal paidAmount = UnifiedReceiptServiceUtil.parseDecimal(record.get("paidAmount"));
    BigDecimal endBalance = UnifiedReceiptServiceUtil.parseDecimal(record.get("endBalance"));

    if (startBalance == null) startBalance = BigDecimal.ZERO;
    if (chargedForPeriod == null) chargedForPeriod = BigDecimal.ZERO;
    if (chargedPenalty == null) chargedPenalty = BigDecimal.ZERO;
    if (paidAmount == null) paidAmount = BigDecimal.ZERO;
    if (endBalance == null) endBalance = BigDecimal.ZERO;

    BigDecimal totalDebtStart = BigDecimal.ZERO;
    BigDecimal totalOverpaymentStart = BigDecimal.ZERO;
    if (startBalance.compareTo(BigDecimal.ZERO) > 0) {
      totalDebtStart = startBalance;
    } else {
      totalOverpaymentStart = startBalance.negate();
    }

    BigDecimal heatingCharged = chargedForPeriod.subtract(chargedPenalty);

    BigDecimal finalAmountToPay = BigDecimal.ZERO;
    if (endBalance.compareTo(BigDecimal.ZERO) > 0) {
      finalAmountToPay = endBalance;
    }

    record.put("totalDebt", UnifiedReceiptServiceUtil.formatDecimal(totalDebtStart));
    record.put("overpayment", UnifiedReceiptServiceUtil.formatDecimal(totalOverpaymentStart));
    record.put("amountForPeriod", UnifiedReceiptServiceUtil.formatDecimal(heatingCharged));
    record.put("penalty", UnifiedReceiptServiceUtil.formatDecimal(chargedPenalty));
    record.put("paidAmount", UnifiedReceiptServiceUtil.formatDecimal(paidAmount));
    record.put("totalAmount", UnifiedReceiptServiceUtil.formatDecimal(finalAmountToPay));

    BigDecimal calculatedEnd = startBalance.add(chargedForPeriod).subtract(paidAmount);
    if (endBalance.subtract(calculatedEnd).abs().compareTo(BigDecimal.valueOf(0.01)) > 0) {
      log.warn("[TEPLO] BALANCE MISMATCH for account {}: file_end={}, calculated_end={}",
              accountNumber, endBalance, calculatedEnd);
    }
  }
}
