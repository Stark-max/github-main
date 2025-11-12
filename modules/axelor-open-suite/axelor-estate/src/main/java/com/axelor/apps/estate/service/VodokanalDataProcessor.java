package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.estate.util.UnifiedReceiptServiceUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VodokanalDataProcessor implements SupplierDataProcessor {

  private static final Logger log = LoggerFactory.getLogger(VodokanalDataProcessor.class);

  @Override
  public boolean supports(Partner supplier) {
    String name = supplier.getName().toLowerCase();
    return name.contains("водоканал")
            || name.contains("вода")
            || name.contains("водоснабжение")
            || name.contains("водоконал");
  }

  @Override
  public Map<String, String> getHeaderMapping() {
    Map<String, String> mapping = new HashMap<>();

    mapping.put("accountNumber", "Код");
    mapping.put("fullName", "ФИО");
    mapping.put("address", "Адрес");
    mapping.put("period", "Месяц");
    mapping.put("controller", "Контролер");
    mapping.put("controllerDetails", "КонтролерДопСведения");
    mapping.put("residents", "КоличествоЧеловек");

    mapping.put("waterDebtStart", "ОстатокНВода");
    mapping.put("waterConsumption", "РасходВода");
    mapping.put("waterTariff", "ТарифВода");
    mapping.put("waterCharged", "НачисленоВода");
    mapping.put("waterTaxes", "НПВода");
    mapping.put("waterRecalculation", "ПерерасчетВода");
    mapping.put("waterPaid", "ОплаченоВода");
    mapping.put("waterTotal", "ИтогоКОплатеВода");
    mapping.put("waterPenalty", "ПеняВода");

    mapping.put("sewerageDebtStart", "ОстатокНСтоки");
    mapping.put("sewerageConsumption", "РасходСтоки");
    mapping.put("sewerageTariff", "ТарифСтоки");
    mapping.put("sewerageCharged", "НачисленоСтоки");
    mapping.put("sewerageTaxes", "НПСтоки");
    mapping.put("sewerageRecalculation", "ПерерасчетСтоки");
    mapping.put("seweragePaid", "ОплаченоСтоки");
    mapping.put("sewerageTotal", "ИтогоКОплатеСтоки");
    mapping.put("seweragePenalty", "ПеняСтоки");

    mapping.put("totalAmount", "ВсегоКОплате");

    mapping.put("organizationAddress", "АдресОрганизации");
    mapping.put("socialNetworks", "СоцСети");

    mapping.put("waterMeter1", "Водомер1");
    mapping.put("waterMeter1StartReading", "Водомер1ПоказанияНач");
    mapping.put("waterMeter1EndReading", "Водомер1ПоказанияТек");
    mapping.put("waterMeter1Volume", "Водомер1Объем");
    mapping.put("waterMeter1VolumeWithCoeff", "Водомер1ОбъемСКоэффицентом");

    mapping.put("waterMeter2", "Водомер2");
    mapping.put("waterMeter2StartReading", "Водомер2ПоказанияНач");
    mapping.put("waterMeter2EndReading", "Водомер2ПоказанияТек");
    mapping.put("waterMeter2Volume", "Водомер2Объем");
    mapping.put("waterMeter2VolumeWithCoeff", "Водомер2ОбъемСКоэффицентом");

    mapping.put("waterMeter3", "Водомер3");
    mapping.put("waterMeter3StartReading", "Водомер3ПоказанияНач");
    mapping.put("waterMeter3EndReading", "Водомер3ПоказанияТек");
    mapping.put("waterMeter3Volume", "Водомер3Объем");
    mapping.put("waterMeter3VolumeWithCoeff", "Водомер3ОбъемСКоэффицентом");

    mapping.put("waterMeter4", "Водомер4");
    mapping.put("waterMeter4StartReading", "Водомер4ПоказанияНач");
    mapping.put("waterMeter4EndReading", "Водомер4ПоказанияТек");
    mapping.put("waterMeter4Volume", "Водомер4Объем");
    mapping.put("waterMeter4VolumeWithCoeff", "Водомер4ОбъемСКоэффицентом");

    return mapping;
  }

  @Override
  public Set<String> getRequiredCanonicalHeaders() {
    return Set.of("accountNumber", "fullName", "address");
  }

  @Override
  public void normalizeRecord(Map<String, String> record) {
    String accountNumber = record.get("accountNumber");
    log.debug("[VODOKANAL] Processing account: {}", accountNumber);

    cleanMoneyFields(record);

    BigDecimal waterDebtStart = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterDebtStart"));
    BigDecimal sewerageDebtStart = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageDebtStart"));

    BigDecimal waterCharged = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterCharged"));
    BigDecimal sewerageCharged = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageCharged"));

    BigDecimal waterTaxes = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterTaxes"));
    BigDecimal sewerageTaxes = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageTaxes"));

    BigDecimal waterRecalculation = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterRecalculation"));
    BigDecimal sewerageRecalculation = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageRecalculation"));

    BigDecimal waterPaid = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterPaid"));
    BigDecimal seweragePaid = UnifiedReceiptServiceUtil.parseDecimal(record.get("seweragePaid"));

    BigDecimal waterPenalty = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterPenalty"));
    BigDecimal seweragePenalty = UnifiedReceiptServiceUtil.parseDecimal(record.get("seweragePenalty"));

    BigDecimal totalAmountFromFile = UnifiedReceiptServiceUtil.parseDecimal(record.get("totalAmount"));

    if (waterDebtStart == null) waterDebtStart = BigDecimal.ZERO;
    if (sewerageDebtStart == null) sewerageDebtStart = BigDecimal.ZERO;
    if (waterCharged == null) waterCharged = BigDecimal.ZERO;
    if (sewerageCharged == null) sewerageCharged = BigDecimal.ZERO;
    if (waterTaxes == null) waterTaxes = BigDecimal.ZERO;
    if (sewerageTaxes == null) sewerageTaxes = BigDecimal.ZERO;
    if (waterRecalculation == null) waterRecalculation = BigDecimal.ZERO;
    if (sewerageRecalculation == null) sewerageRecalculation = BigDecimal.ZERO;
    if (waterPaid == null) waterPaid = BigDecimal.ZERO;
    if (seweragePaid == null) seweragePaid = BigDecimal.ZERO;
    if (waterPenalty == null) waterPenalty = BigDecimal.ZERO;
    if (seweragePenalty == null) seweragePenalty = BigDecimal.ZERO;
    if (totalAmountFromFile == null) totalAmountFromFile = BigDecimal.ZERO;

    BigDecimal startingBalance = waterDebtStart.add(sewerageDebtStart);
    BigDecimal totalDebtStart = startingBalance.compareTo(BigDecimal.ZERO) > 0 ? startingBalance : BigDecimal.ZERO;
    BigDecimal totalOverpaymentStart = startingBalance.compareTo(BigDecimal.ZERO) < 0 ? startingBalance.negate() : BigDecimal.ZERO;

    BigDecimal totalCharged = waterCharged.add(sewerageCharged);
    BigDecimal totalTaxes = waterTaxes.add(sewerageTaxes);
    BigDecimal totalRecalculation = waterRecalculation.add(sewerageRecalculation);

    BigDecimal totalPaid = waterPaid.add(seweragePaid);
    BigDecimal totalPenalty = waterPenalty.add(seweragePenalty);

    BigDecimal totalAmountForPeriod = totalCharged.add(totalTaxes).add(totalRecalculation);

    BigDecimal waterSubtotal = waterCharged.add(waterTaxes).add(waterRecalculation);
    BigDecimal sewerageSubtotal = sewerageCharged.add(sewerageTaxes).add(sewerageRecalculation);


    log.debug("[VODOKANAL] Account {}: fileTotal={}, debtStart={}, overpaymentStart={}, amountForPeriod={}, paid={}, penalty={}",
            accountNumber, totalAmountFromFile, totalDebtStart, totalOverpaymentStart, totalAmountForPeriod, totalPaid, totalPenalty);

    record.put("totalDebt", formatDecimalForStorage(totalDebtStart));
    record.put("overpayment", formatDecimalForStorage(totalOverpaymentStart));
    record.put("penalty", formatDecimalForStorage(totalPenalty));
    record.put("paidAmount", formatDecimalForStorage(totalPaid));
    record.put("amountForPeriod", formatDecimalForStorage(totalAmountForPeriod));
    record.put("totalAmount", formatDecimalForStorage(totalAmountFromFile));

    record.put("waterMeterStartReading", getWaterMeterStartReading(record));
    record.put("waterMeterEndReading", getWaterMeterEndReading(record));
    record.put("waterConsumption", record.get("waterConsumption"));
    record.put("waterTariff", record.get("waterTariff"));
    record.put("waterCharged", formatDecimalForStorage(waterCharged));
    record.put("waterTaxes", formatDecimalForStorage(waterTaxes));
    record.put("waterRecalculation", formatDecimalForStorage(waterRecalculation));
    record.put("waterSubtotal", formatDecimalForStorage(waterSubtotal));

    record.put("sewerageMeterStartReading", getSewerageMeterStartReading(record));
    record.put("sewerageMeterEndReading", getSewerageMeterEndReading(record));
    record.put("sewerageConsumption", record.get("sewerageConsumption"));
    record.put("sewerageTariff", record.get("sewerageTariff"));
    record.put("sewerageCharged", formatDecimalForStorage(sewerageCharged));
    record.put("sewerageTaxes", formatDecimalForStorage(sewerageTaxes));
    record.put("sewerageRecalculation", formatDecimalForStorage(sewerageRecalculation));
    record.put("sewerageSubtotal", formatDecimalForStorage(sewerageSubtotal));
  }

  private String getWaterMeterStartReading(Map<String, String> record) {
    for (int i = 1; i <= 4; i++) {
      String reading = record.get("waterMeter" + i + "StartReading");
      if (!UnifiedReceiptServiceUtil.isEmpty(reading)) {
        return reading;
      }
    }
    return "";
  }

  private String getWaterMeterEndReading(Map<String, String> record) {
    for (int i = 1; i <= 4; i++) {
      String reading = record.get("waterMeter" + i + "EndReading");
      if (!UnifiedReceiptServiceUtil.isEmpty(reading)) {
        return reading;
      }
    }
    return "";
  }

  private String getSewerageMeterStartReading(Map<String, String> record) {
    return getWaterMeterStartReading(record);
  }

  private String getSewerageMeterEndReading(Map<String, String> record) {
    return getWaterMeterEndReading(record);
  }

  private void cleanMoneyFields(Map<String, String> record) {
    String[] moneyFields = {
            "waterDebtStart", "waterCharged", "waterTaxes", "waterRecalculation",
            "waterPaid", "waterTotal", "waterPenalty",
            "sewerageDebtStart", "sewerageCharged", "sewerageTaxes", "sewerageRecalculation",
            "seweragePaid", "sewerageTotal", "seweragePenalty",
            "totalAmount", "waterTariff", "sewerageTariff", "waterConsumption", "sewerageConsumption"
    };

    for (String field : moneyFields) {
      String value = record.get(field);
      if (value != null && !value.trim().isEmpty()) {
        String cleaned = value
                .replace("₽", "").replace("сом", "").replace("som", "")
                .replace("\u00A0", "")
                .replace(" ", "").trim();

        if (cleaned.contains(",") && cleaned.contains(".")) {
          int lastCommaIndex = cleaned.lastIndexOf(",");
          int lastDotIndex = cleaned.lastIndexOf(".");
          if (lastDotIndex > lastCommaIndex) {
            cleaned = cleaned.replace(",", "");
          } else {
            cleaned = cleaned.replace(".", "").replace(",", ".");
          }
        } else if (cleaned.contains(",")) {
          String[] parts = cleaned.split(",");
          if (parts.length == 2 && parts[1].length() <= 2) {
            cleaned = cleaned.replace(",", ".");
          } else {
            cleaned = cleaned.replace(",", "");
          }
        }

        cleaned = cleaned.replaceAll("[^0-9.-]", "");
        record.put(field, cleaned);
      }
    }
  }

  private String formatDecimalForStorage(BigDecimal value) {
    if (value == null) {
      return "0.00";
    }
    return value.toPlainString();
  }

  @Override
  public UnifiedReceiptServiceImpl.AddrParts parseAddress(String rawAddress) {
    if (UnifiedReceiptServiceUtil.isEmpty(rawAddress)) {
      return null;
    }

    String original = rawAddress;

    String cleanAddress = rawAddress.trim()
            .replaceAll("^г\\.?\\s*токмок,?\\s*", "")
            .replaceAll("^город\\s*токмок,?\\s*", "")
            .replaceAll("^токмок,?\\s*", "")
            .replaceAll("^г\\.?\\s*бишкек,?\\s*", "")
            .replaceAll("^город\\s*бишкек,?\\s*", "")
            .replaceAll("^бишкек,?\\s*", "")
            .replaceAll("^с\\.?\\s*", "")
            .replaceAll("^село\\s*", "")
            .replaceAll("^с-о\\s*", "")
            .replaceAll("^кооп\\.?\\s*", "");

    String clean = cleanAddress
            .replaceAll("\\s+", " ")
            .replaceAll("\\bд\\.?\\s*", "д.")
            .replaceAll("\\bкв\\.?\\s*", "кв.")
            .toLowerCase();

    log.debug("[VODOKANAL] Parsing address: '{}' -> cleaned: '{}'", original, clean);

    Pattern fullPattern = Pattern.compile(
            "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?\\s+кв\\.(.*?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    Matcher m = fullPattern.matcher(clean);
    if (m.matches()) {
      String streetPart = m.group(1).trim();
      Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
      String liter = m.group(3);
      String flatPart = m.group(4).trim();

      Integer flatNum = null;
      if (!flatPart.isEmpty()) {
        String flatNumStr = flatPart.split("[/\\-\\s]")[0].trim();
        flatNum = UnifiedReceiptServiceUtil.parseInteger(flatNumStr);
      }

      log.debug("[VODOKANAL] Full pattern matched: street='{}', house={}, liter='{}', flat={}",
              streetPart, houseNum, liter, flatNum);
      return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, flatNum);
    }

    Pattern slashPattern = Pattern.compile(
            "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?\\s*[/\\-]\\s*(\\d+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    m = slashPattern.matcher(clean);
    if (m.matches()) {
      String streetPart = m.group(1).trim();
      Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
      String liter = m.group(3);
      Integer flatNum = UnifiedReceiptServiceUtil.parseInteger(m.group(4));

      log.debug("[VODOKANAL] Slash pattern matched: street='{}', house={}, liter='{}', flat={}",
              streetPart, houseNum, liter, flatNum);
      return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, flatNum);
    }

    Pattern simplePattern = Pattern.compile(
            "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    m = simplePattern.matcher(clean);
    if (m.matches()) {
      String streetPart = m.group(1).trim();
      Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
      String liter = m.group(3);

      log.debug("[VODOKANAL] Simple pattern matched: street='{}', house={}, liter='{}'",
              streetPart, houseNum, liter);
      return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, null);
    }

    log.warn("[VODOKANAL] Не удалось распознать формат адреса: '{}' (cleaned: '{}')", original, clean);
    return null;
  }

}