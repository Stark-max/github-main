package com.axelor.csv.script;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.service.ImportEstateHelper;
import com.axelor.db.Query;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SuppressWarnings("unused")
public class ImportEstate {

  private static final Pattern HOUSE_REGEX =
      Pattern.compile("^([0-9]+)([A-ZА-Я])?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern HOUSE_RE = Pattern.compile("^([0-9]+)(?:/([0-9]+))?$");
  private static final Pattern ADDRESS_REGEX = // «1 мкр, д 1 2»
      Pattern.compile(
          "^\\s*(.+?)\\s*,?\\s*д\\.?\\s*([0-9]+(?:/[0-9]+)?)([A-ZА-Я]?)"
              + // дом
              "(?:\\s+([0-9A-ZА-Я]+))?\\s*$", // под-/кв-ра
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  private static final Logger log = LoggerFactory.getLogger(ImportEstate.class);
  @Inject private ImportEstateHelper helper;

  @Transactional(rollbackOn = Exception.class)
  public Object afterBind(Object bean, Map<String, Object> rawValues) {
    rawValues.remove(null);
    var row = mapToRow(rawValues);
    var managed = helper.findOrCreateEstate(row);
    return managed;
  }

  private ImportEstateHelper.EstateCsvRow mapToRow(Map<String, Object> v) {
    var r = new ImportEstateHelper.EstateCsvRow();

    r.importId = toString(v.get("importId"));
    r.estateStateCode = toString(v.get("estateStateCode"));
    r.estateDarekStreet = toString(v.get("estateDarekStreet"));

    String rawNum = Objects.toString(v.get("estateNum"), "").trim();
    Matcher m = HOUSE_REGEX.matcher(rawNum);
    if (m.matches()) {
      r.estateNum = Integer.valueOf(m.group(1));
      r.estateAddLiter = m.group(2) != null ? m.group(2).toUpperCase(Locale.ROOT) : null;
    } else {
      r.estateNum = null;
      r.estateAddLiter = null;
    }

    r.estateSubNum = parseInteger(v.get("estateSubNum"));

    r.estateArea = parseDecimal(v.get("estateArea"));
    r.floor = parseInteger(v.get("floor"));
    r.sewerage = parseBoolean(v.get("isSewerage"));
    r.water = parseBoolean(v.get("isWater"));
    r.heating = parseBoolean(v.get("isHeating"));

    r.estateType = toString(v.get("estateType"));
    r.supplyType = toString(v.get("supplyType"));
    r.estateSubscriber = toString(v.get("estateSubscriber"));
    r.estateDarekLocality = toString(v.get("estateDarekLocality"));
    r.estateDarekRegion = toString(v.get("estateDarekRegion"));
    r.estateDarekDistrict = toString(v.get("estateDarekDistrict"));
    r.estateZone = toString(v.get("estateZone"));

    return r;
  }

  private Integer parseInteger(Object raw) {
    if (raw == null) {
      return null;
    }
    String s = raw.toString().trim();
    int i = 0, len = s.length();
    while (i < len && Character.isDigit(s.charAt(i))) {
      i++;
    }
    Integer result = (i > 0) ? Integer.valueOf(s.substring(0, i)) : null;
    return result;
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

  private boolean parseBoolean(Object raw) {
    boolean val = false;
    if (raw != null) {
      String s = raw.toString().toLowerCase(Locale.ROOT);
      val = s.equals("true") || s.equals("1") || s.equals("yes") || s.equals("y") || s.equals("да");
    }
    return val;
  }

  private String toString(Object raw) {
    return raw != null ? raw.toString().trim() : null;
  }

  @Transactional(rollbackOn = Exception.class)
  public Object afterBindHeating(Object bean, Map<String, Object> raw) {
    String rawAddress = toString(raw.get("address"));
    if (rawAddress == null) {
      return null;
    }

    AddrParts p = parseAddress(rawAddress);
    if (p == null) {
      return null;
    }

    Estate estate = findEstate(p);
    if (estate == null) {
      return null;
    }

    fillHeatingInfo(estate, raw);

    return estate;
  }

  private void fillHeatingInfo(Estate estate, Map<String, Object> raw) {
    String resident = toString(raw.get("heatingResident"));
    if (resident != null && !resident.isBlank()) {
      estate.setHeatingResident(resident);
    }

    String account = toString(raw.get("heatingAccount"));
    if (account != null && !account.isBlank()) {
      estate.setHeatingAccount(account);
    }

    Integer act = parseInteger(raw.get("actualResidents"));
    if (act != null) {
      estate.setActualResidents(act);
    }
    boolean allFilled =
        resident != null
            && !resident.isBlank()
            && account != null
            && !account.isBlank()
            && act != null;
    if (allFilled) {
      estate.setInBillingTazalyk(Boolean.TRUE);
    }
  }

  private AddrParts parseAddress(String raw) {

    Matcher m = ADDRESS_REGEX.matcher(raw);
    if (!m.matches()) {
      return null;
    }

    String street = m.group(1).trim(); // «1 мкр»
    String houseRaw = m.group(2).trim(); // «3/2»  или  «25»
    String literRaw = m.group(3); // «А»
    String subRaw = m.group(4); // «1»  (может быть null)

    Matcher mh = HOUSE_RE.matcher(houseRaw);
    if (!mh.matches()) {
      return null;
    }

    int houseNum = Integer.parseInt(mh.group(1)); // 3
    String liter =
        (literRaw == null || literRaw.isBlank()) ? null : literRaw.toUpperCase(Locale.ROOT);

    Integer subNum = null;
    if (mh.group(2) != null) {
      subNum = Integer.parseInt(mh.group(2));
    }
    if (subRaw != null && subRaw.matches("\\d+")) {
      subNum = Integer.parseInt(subRaw);
    }

    return new AddrParts(street, houseNum, liter, subNum);
  }

  private Estate findEstate(AddrParts p) {
    StringBuilder jpql =
        new StringBuilder(
            "(self.estateDarekStreet.fullStreet = :street OR "
                + " self.estateDarekStreet.nameRu    = :street) "
                + "AND self.estateNum = :num");

    if (p.subNum != null) jpql.append(" AND self.estateSubNum  = :sub");
    else jpql.append(" AND self.estateSubNum IS NULL");

    if (p.liter != null) jpql.append(" AND self.estateAddLiter = :lit");
    else jpql.append(" AND self.estateAddLiter IS NULL");

    Query<Estate> q =
        Query.of(Estate.class)
            .filter(jpql.toString())
            .bind("street", p.streetFull)
            .bind("num", p.houseNum);

    if (p.subNum != null) q.bind("sub", p.subNum);
    if (p.liter != null) q.bind("lit", p.liter);

    return q.fetchOne();
  }

  private static String norm(String s) {
    if (s == null) return "";
    String n =
        Normalizer.normalize(s, Normalizer.Form.NFKD)
            .toLowerCase(Locale.ROOT)
            .replaceAll("[\\s\\-\\.]", "");
    return n;
  }

  private record AddrParts(String streetFull, Integer houseNum, String liter, Integer subNum) {}
}
