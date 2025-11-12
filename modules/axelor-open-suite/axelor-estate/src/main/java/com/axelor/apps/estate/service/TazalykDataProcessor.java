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

public class TazalykDataProcessor implements SupplierDataProcessor {

    private static final Logger log = LoggerFactory.getLogger(TazalykDataProcessor.class);

    public boolean isLegalEntityFile = false;

    @Override
    public boolean supports(Partner supplier) {
        String name = supplier.getName().toLowerCase();
        return name.contains("тазалык") || name.contains("экологист");
    }

    @Override
    public Map<String, String> getHeaderMapping() {
        return isLegalEntityFile ? getLegalEntityHeaderMapping() : getIndividualHeaderMapping();
    }

    public Map<String, String> getRequiredHeaderMapping() {
        return getHeaderMapping();
    }

    @Override
    public Set<String> getRequiredCanonicalHeaders() {
        return Set.of("accountNumber", "address");
    }

    private Map<String, String> getLegalEntityHeaderMapping() {
        Map<String, String> mapping = new HashMap<>();
        mapping.put("accountNumber", "Л/счет");
        mapping.put("fullName", "Абонент");
        mapping.put("address", "Адрес");
        mapping.put("startDebit", "Дебет нач. месяца");
        mapping.put("startCredit", "Кредит нач. месяца");
        mapping.put("totalCharged", "Итого начислено");
        mapping.put("totalPaid", "Итого оплата");
        mapping.put("endDebit", "Дебет на конец месяца");
        mapping.put("endCredit", "Кредит на конец месяца");
        return mapping;
    }

    private Map<String, String> getIndividualHeaderMapping() {
        Map<String, String> mapping = new HashMap<>();
        mapping.put("accountNumber", "Л/счет");
        mapping.put("fullName", "Ф.И.О.");
        mapping.put("address", "Адрес");
        mapping.put("startDebit", "Дебет нач. месяца");
        mapping.put("startCredit", "Кредит нач. месяца");
        mapping.put("chargedTbo", "Начислено вывоз ТБО");
        mapping.put("chargedPenalty", "Начислено пени");
        mapping.put("paidAmount", "Оплачено");
        mapping.put("endDebit", "Дебет на конец месяца");
        mapping.put("endCredit", "Кредит на конец месяца");
        mapping.put("residents", "Проживает");
        mapping.put("tariff", "Тариф на 1-го жителя");
        return mapping;
    }

    public void detectFileType(Set<String> headers) {
        this.isLegalEntityFile = headers.contains("Абонент") && headers.contains("Итого начислено");
    }

    @Override
    public void normalizeRecord(Map<String, String> record) {
        cleanMoneyFields(record);

        if (isLegalEntityFile) {
            normalizeLegalEntityRecord(record);
        } else {
            normalizeIndividualRecord(record);
        }
    }

    private void normalizeLegalEntityRecord(Map<String, String> record) {
        BigDecimal startDebit = UnifiedReceiptServiceUtil.parseDecimal(record.get("startDebit"));
        BigDecimal startCredit = UnifiedReceiptServiceUtil.parseDecimal(record.get("startCredit"));
        BigDecimal totalCharged = UnifiedReceiptServiceUtil.parseDecimal(record.get("totalCharged"));
        BigDecimal totalPaid = UnifiedReceiptServiceUtil.parseDecimal(record.get("totalPaid"));
        BigDecimal endDebit = UnifiedReceiptServiceUtil.parseDecimal(record.get("endDebit"));
        BigDecimal endCredit = UnifiedReceiptServiceUtil.parseDecimal(record.get("endCredit"));

        BigDecimal startBalance = startDebit.subtract(startCredit);
        BigDecimal debtAtStart = startBalance.compareTo(BigDecimal.ZERO) > 0 ? startBalance : BigDecimal.ZERO;
        BigDecimal overpaymentAtStart = startBalance.compareTo(BigDecimal.ZERO) < 0 ? startBalance.negate() : BigDecimal.ZERO;

        BigDecimal endBalance = endDebit.subtract(endCredit);
        BigDecimal finalAmountToPay = endBalance.compareTo(BigDecimal.ZERO) > 0 ? endBalance : BigDecimal.ZERO;

        record.put("totalDebt", formatDecimalForStorage(debtAtStart));
        record.put("overpayment", formatDecimalForStorage(overpaymentAtStart));
        record.put("amountForPeriod", formatDecimalForStorage(totalCharged));
        record.put("penalty", "0.00");
        record.put("paidAmount", formatDecimalForStorage(totalPaid));
        record.put("totalAmount", formatDecimalForStorage(finalAmountToPay));
        record.put("residents", "1");
        record.put("tariff", formatDecimalForStorage(totalCharged));
    }

    private void normalizeIndividualRecord(Map<String, String> record) {
        String startDebitStr = record.get("startDebit");
        String startCreditStr = record.get("startCredit");
        String chargedTboStr = record.get("chargedTbo");
        String chargedPenaltyStr = record.get("chargedPenalty");
        String paidAmountStr = record.get("paidAmount");
        String endDebitStr = record.get("endDebit");
        String endCreditStr = record.get("endCredit");

        log.debug("[Tazalyk] Normalizing record: startDebit={}, startCredit={}, chargedTbo={}, chargedPenalty={}, paidAmount={}, endDebit={}, endCredit={}",
                startDebitStr, startCreditStr, chargedTboStr, chargedPenaltyStr, paidAmountStr, endDebitStr, endCreditStr);

        BigDecimal startDebit = UnifiedReceiptServiceUtil.parseDecimal(record.get("startDebit"));
        BigDecimal startCredit = UnifiedReceiptServiceUtil.parseDecimal(record.get("startCredit"));
        BigDecimal chargedTbo = UnifiedReceiptServiceUtil.parseDecimal(record.get("chargedTbo"));
        BigDecimal chargedPenalty = UnifiedReceiptServiceUtil.parseDecimal(record.get("chargedPenalty"));
        BigDecimal paidAmount = UnifiedReceiptServiceUtil.parseDecimal(record.get("paidAmount"));
        BigDecimal endDebit = UnifiedReceiptServiceUtil.parseDecimal(record.get("endDebit"));
        BigDecimal endCredit = UnifiedReceiptServiceUtil.parseDecimal(record.get("endCredit"));

        BigDecimal startBalance = startDebit.subtract(startCredit);
        BigDecimal debtAtStart = startBalance.compareTo(BigDecimal.ZERO) > 0 ? startBalance : BigDecimal.ZERO;
        BigDecimal overpaymentAtStart = startBalance.compareTo(BigDecimal.ZERO) < 0 ? startBalance.negate() : BigDecimal.ZERO;

        BigDecimal endBalanceFromFile = endDebit.subtract(endCredit);
        BigDecimal realEndBalance = endBalanceFromFile.add(chargedPenalty);
        BigDecimal finalAmountToPay = realEndBalance.compareTo(BigDecimal.ZERO) > 0 ? realEndBalance : BigDecimal.ZERO;

        log.debug("startBalance: {}, chargedTbo: {}, chargedPenalty: {}, paidAmount: {}, endBalanceFromFile: {}, realEndBalance: {}, finalAmountToPay: {}",
                startBalance, chargedTbo, chargedPenalty, paidAmount, endBalanceFromFile, realEndBalance, finalAmountToPay);

        record.put("totalDebt", formatDecimalForStorage(debtAtStart));
        record.put("overpayment", formatDecimalForStorage(overpaymentAtStart));
        record.put("amountForPeriod", formatDecimalForStorage(chargedTbo));
        record.put("penalty", formatDecimalForStorage(chargedPenalty));
        record.put("paidAmount", formatDecimalForStorage(paidAmount));
        record.put("totalAmount", formatDecimalForStorage(finalAmountToPay));
        record.put("residents", record.get("residents"));
        record.put("tariff", record.get("tariff"));
    }

    private String formatDecimalForStorage(BigDecimal value) {
        if (value == null) {
            return "0.00";
        }
        return value.toPlainString();
    }

    private void cleanMoneyFields(Map<String, String> record) {
        String[] moneyFields = {
                "debtAtStart",
                "overpaymentAtStart",
                "baseCharged",
                "paidAmount",
                "recalculation",
                "debtAtEnd",
                "overpaymentAtEnd",
                "taxOnService",
                "taxOnPayment",
                "penalty",
                "tariff",
                "pensionerTariff",
                "apartmentArea",
                "nspOnService",
                "vatOnService",
                "totalCharged",
                "nspOnPayment",
                "vatOnPayment",
                "totalPayment",
                "chargedTbo",
                "endCredit",
                "endDebit",
                "startDebit",
                "startCredit",
                "totalPaid",
                "chargedPenalty"

        };

        for (String field : moneyFields) {
            String value = record.get(field);
            if (value != null && !value.trim().isEmpty()) {
                String original = value;

                String cleaned =
                        value
                                .replace("₽", "")
                                .replace("сом", "")
                                .replace("som", "")
                                .replace("\u00A0", "")
                                .replace(" ", "")
                                .trim();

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

                if (!original.equals(cleaned)) {
                }
            }
        }
    }

    @Override
    public UnifiedReceiptServiceImpl.AddrParts parseAddress(String rawAddress) {
        if (UnifiedReceiptServiceUtil.isEmpty(rawAddress)) {
            return null;
        }

        String original = rawAddress;

        String cleanAddress =
                rawAddress
                        .trim()
                        .replaceAll("^г\\.?\\s*токмок,?\\s*", "")
                        .replaceAll("^город\\s*токмок,?\\s*", "")
                        .replaceAll("^токмок,?\\s*", "")
                        .replaceAll("^г\\.?\\s*бишкек,?\\s*", "")
                        .replaceAll("^город\\s*бишкек,?\\s*", "")
                        .replaceAll("^бишкек,?\\s*", "")

                        .replaceAll("^с\\s+искра\\s+ул\\s+", "искра ")
                        .replaceAll(
                                "^с-о\\s+лебединовка\\s+ул\\.?", "лебединовка")
                        .replaceAll("^с\\.?\\s+ак-бешим\\s*", "акбешим ")
                        .replaceAll("^с\\.?\\s*прогресс\\s*", "прогресс ")
                        .replaceAll("^с\\.?\\s*чуй\\s+", "чуй ")

                        .replaceAll("^с\\.?\\s*", "")
                        .replaceAll("^село\\s*", "")
                        .replaceAll("^с-о\\s*", "")
                        .replaceAll("^кооп\\.?\\s*", "");

        String clean =
                cleanAddress
                        .replaceAll("\\s+", " ")
                        .replaceAll("\\bд\\.?\\s*", "д.")
                        .replaceAll("\\bкв\\.?\\s*", "кв.")
                        .toLowerCase();

        boolean isComplex =
                original.contains("искра")
                        || original.contains("лебединовка")
                        || original.contains("ак-бешим")
                        || original.contains("прогресс")
                        || original.contains("чуй")
                        || original.contains("кирова")
                        || original.contains("ленина-")
                        || original.contains("советская-");

        Pattern fullPattern =
                Pattern.compile(
                        "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?" +
                                "\\s+кв\\.(.*?)$",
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

            return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, flatNum);
        }

        Pattern slashPattern =
                Pattern.compile(
                        "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?\\s*[/\\-]\\s*(\\d+)$",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        m = slashPattern.matcher(clean);
        if (m.matches()) {
            String streetPart = m.group(1).trim();
            Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
            String liter = m.group(3);
            Integer flatNum = UnifiedReceiptServiceUtil.parseInteger(m.group(4));

            return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, flatNum);
        }

        Pattern slashLiterPattern =
                Pattern.compile(
                        "^(.*?)\\s+д\\.(\\d+)\\s*[/\\-]\\s*([а-яё])\\s*$",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        m = slashLiterPattern.matcher(clean);
        if (m.matches()) {
            String streetPart = m.group(1).trim();
            Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
            String liter = m.group(3);

            return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, null);
        }

        Pattern simplePattern =
                Pattern.compile(
                        "^(.*?)\\s+д\\.(\\d+)\\s*([а-яё])?\\s*$",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        m = simplePattern.matcher(clean);
        if (m.matches()) {
            String streetPart = m.group(1).trim();
            Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
            String liter = m.group(3);

            return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, null);
        }

        Pattern alternativePattern =
                Pattern.compile(
                        "^(.*?)\\s+(\\d+)\\s*([а-яё])?\\s+кв\\.(.*?)$",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        m = alternativePattern.matcher(clean);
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

            return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, flatNum);
        }

        Pattern simpleAltPattern =
                Pattern.compile(
                        "^(.*?)\\s+(\\d+)\\s*([а-яё])?\\s*$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

        m = simpleAltPattern.matcher(clean);
        if (m.matches()) {
            String streetPart = m.group(1).trim();
            Integer houseNum = UnifiedReceiptServiceUtil.parseInteger(m.group(2));
            String liter = m.group(3);

            if (streetPart.contains("ул")
                    || streetPart.contains("мкр")
                    || streetPart.contains("проспект")
                    || streetPart.contains("переулок")
                    || streetPart.length() > 3) {

                return new UnifiedReceiptServiceImpl.AddrParts(streetPart, houseNum, liter, null);
            }
        }

        if (isComplex) {
            log.warn(
                    "[Tazalyk] Complex address parsing FAILED: '{}' (after prefix removal: '{}', cleaned: '{}')",
                    original,
                    cleanAddress,
                    clean);
        } else {
            log.warn(
                    "[Tazalyk] Не удалось распознать формат адреса: '{}' (after prefix removal: '{}', cleaned: '{}')",
                    original,
                    cleanAddress,
                    clean);
        }
        return null;
    }
}
