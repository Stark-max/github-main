package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.PartnerRepository;
import com.axelor.apps.estate.db.*;
import com.axelor.apps.estate.db.repo.*;
import com.axelor.csv.script.ImportEstateByEni;
import com.axelor.db.JPA;
import com.axelor.db.Model;
import com.axelor.db.Query;
import com.google.common.base.Strings;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hibernate.proxy.HibernateProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class ImportEstateHelperImpl implements ImportEstateHelper {

  private static final Logger log = LoggerFactory.getLogger(ImportEstateHelperImpl.class);

  @Inject private DarekRegionRepository regionRepo;
  @Inject private DarekLocalityRepository localityRepo;
  @Inject private DarekDistrictRepository districtRepo;
  @Inject private DarekStreetRepository streetRepo;
  @Inject private EstateTypeRepository typeRepo;
  @Inject private EstateZoneRepository zoneRepo;
  @Inject private SupplyTypeRepository supplyRepo;
  @Inject private PartnerRepository partnerRepo;
  @Inject private EstateRepository estateRepo;

  private final Map<String, DarekRegion> regionCache = new ConcurrentHashMap<>();
  private final Map<String, DarekLocality> localityCache = new ConcurrentHashMap<>();
  private final Map<String, DarekDistrict> districtCache = new ConcurrentHashMap<>();
  private final Map<String, DarekStreet> streetCache = new ConcurrentHashMap<>();
  private final Map<String, EstateType> typeCache = new ConcurrentHashMap<>();
  private final Map<String, EstateZone> zoneCache = new ConcurrentHashMap<>();
  private final Map<String, SupplyType> supplyCache = new ConcurrentHashMap<>();
  private final Map<String, Partner> partnerCache = new ConcurrentHashMap<>();
  private final Map<String, Estate> estateCache = new ConcurrentHashMap<>();

  private static final Pattern WS = Pattern.compile("\\s+");

  @Override
  public ImportEstateByEni.AddrParts parseAddress(String rawAddress) {
    if (rawAddress == null || rawAddress.isBlank()) {
      return new ImportEstateByEni.AddrParts(null, null, null, null, true, "Адрес отсутствует");
    }
    String cleanAddress = rawAddress.trim();

    String street;
    String numberPart;

    Matcher separatorMatcher =
        Pattern.compile("^(.*?)(?:,\\s*(?:д|дом)\\.?\\s*)(.*)$", Pattern.CASE_INSENSITIVE)
            .matcher(cleanAddress);

    if (separatorMatcher.matches()) {
      street = separatorMatcher.group(1).trim();
      numberPart = separatorMatcher.group(2).trim();
    } else {
      String[] parts = cleanAddress.split(",", 2);
      street = parts[0].trim();

      if (parts.length > 1) {
        numberPart = parts[1].trim();
        numberPart = numberPart.replaceAll("^(уч|участок|б/н)\\.?\\s*", "").trim();
      } else {
        numberPart = "";
      }
    }

    if (numberPart.isEmpty()) {
      return new ImportEstateByEni.AddrParts(
          street, null, null, "б/н", false, "Адрес без явного номера дома");
    }

    if (!Character.isDigit(numberPart.charAt(0))) {
      return new ImportEstateByEni.AddrParts(
          street, null, null, numberPart, true, "Описательный адрес: " + rawAddress);
    }

    Matcher houseRangeMatcher = Pattern.compile("^(\\d+)\\s*[-–—].*").matcher(numberPart);
    if (houseRangeMatcher.matches()) {
      return new ImportEstateByEni.AddrParts(
          street,
          Integer.parseInt(houseRangeMatcher.group(1)),
          null,
          null,
          true,
          "Диапазон домов: " + rawAddress);
    }

    Matcher m = Pattern.compile("^(\\d+)(.*)").matcher(numberPart);
    if (!m.find()) {
      return new ImportEstateByEni.AddrParts(
          street, null, null, numberPart, true, "Не удалось извлечь номер дома");
    }

    Integer houseNum = Integer.parseInt(m.group(1));
    String rest = m.group(2).split(",")[0].trim();

    if (rest.isEmpty()) {
      return new ImportEstateByEni.AddrParts(street, houseNum, null, null, false, null);
    }

    Matcher apartmentRangeMatcher = Pattern.compile("^(\\d+)\\s*[-–—].*").matcher(rest);
    if (apartmentRangeMatcher.matches()) {
      return new ImportEstateByEni.AddrParts(
          street,
          houseNum,
          Integer.parseInt(apartmentRangeMatcher.group(1)),
          null,
          true,
          "Диапазон квартир: " + rawAddress);
    }

    try {
      int subNum = Integer.parseInt(rest);
      return new ImportEstateByEni.AddrParts(street, houseNum, subNum, null, false, null);
    } catch (NumberFormatException ignored) {
    }

    Matcher literAndApartmentMatcher = Pattern.compile("^(\\S+)\\s+(\\d+)(.*)").matcher(rest);
    if (literAndApartmentMatcher.matches()) {
      String liter = literAndApartmentMatcher.group(1);
      int subNum = Integer.parseInt(literAndApartmentMatcher.group(2));
      boolean needsReview = !literAndApartmentMatcher.group(3).trim().isEmpty();
      String comment = needsReview ? "Отброшен литерал у квартиры. Адрес: " + rawAddress : null;
      return new ImportEstateByEni.AddrParts(street, houseNum, subNum, liter, needsReview, comment);
    }

    boolean needsReview = rest.contains(" ") || rest.contains("-");
    String comment = needsReview ? "Сложный формат литерала: " + rawAddress : null;
    return new ImportEstateByEni.AddrParts(street, houseNum, null, rest, needsReview, comment);
  }

  @Override
  public Estate findEstateByAddress(ImportEstateByEni.AddrParts parts) {
    StringBuilder jpql = new StringBuilder();
    Query<Estate> q;

    if (parts.street() == null) {
      jpql.append("self.estateDarekStreet is NULL ")
          .append("AND (self.estateNum IS NULL) ")
          .append("AND self.estateStateCode = :estateStateCode ");

      q =
          Query.of(Estate.class)
              .filter(jpql.toString())
              .bind("estateStateCode", parts.estateStateCode());
    } else if (parts.houseNum() == null) {
      jpql.append("self.estateDarekStreet.nameRu = :street ")
          .append("AND (self.estateNum IS NULL) ")
          .append("AND self.estateStateCode = :estateStateCode ");

      q =
          Query.of(Estate.class)
              .filter(jpql.toString())
              .bind("street", parts.street())
              .bind("estateStateCode", parts.estateStateCode());
    } else {
      jpql.append("self.estateDarekStreet.nameRu = :street " + "AND self.estateNum = :num ");

      if (parts.apartmentNum() != null) jpql.append(" AND self.estateSubNum  = :sub");
      else jpql.append(" AND self.estateSubNum IS NULL");

      if (parts.liter() != null) jpql.append(" AND self.estateAddLiter = :lit");
      else jpql.append(" AND self.estateAddLiter IS NULL");

      q =
          Query.of(Estate.class)
              .filter(jpql.toString())
              .bind("street", parts.street())
              .bind("num", parts.houseNum())
              .bind("estateStateCode", parts.estateStateCode());

      if (parts.apartmentNum() != null) q.bind("sub", parts.apartmentNum());
      if (parts.liter() != null) q.bind("lit", parts.liter());
    }

    Estate estate = q.fetchOne();
    return estate;
  }

  @Override
  public void fillEstateFromCsvRow(
      Estate estate, Map<String, Object> rawValues, ImportEstateByEni.AddrParts addrParts) {
    DarekRegion region = findOrCreateRegion("Чуйская обл.");
    DarekLocality locality = findOrCreateLocality("г. Токмок", region);
    DarekStreet street = findOrCreateStreet(addrParts.street(), null, locality);

    estate.setEstateDarekRegion(managed(region));
    estate.setEstateDarekLocality(managed(locality));
    //        estate.setEstateDarekDistrict(managed(district));
    estate.setEstateDarekStreet(managed(street));

    estate.setEstateNum(addrParts.houseNum());
    estate.setEstateAddLiter(addrParts.liter());
    estate.setEstateSubNum(addrParts.apartmentNum());

    boolean needsReview = addrParts.needsReview() || parseBoolean(rawValues.get("manualCheck"));
    String comment = addrParts.reviewComment() != null ? addrParts.reviewComment() : "";

    String allSubscribersRaw = toString(rawValues.get("estateSubscriber"));
    if (allSubscribersRaw != null && !allSubscribersRaw.isBlank()) {
      String[] subscriberNames = allSubscribersRaw.split("[,;]");
      Set<String> uniqueNames = new LinkedHashSet<>();
      for (String name : subscriberNames) {
        if (name != null && !name.trim().isEmpty()) uniqueNames.add(name.trim());
      }

      Partner foundSubscriber = null;
      if (!uniqueNames.isEmpty()) {
        for (String name : uniqueNames) {
          Partner p = findPartnerBySimpleFullName(name);
          if (p != null) {
            foundSubscriber = p;
            break;
          }
        }
      }
      estate.setEstateSubscriber(managed(foundSubscriber));

      if (uniqueNames.size() > 1) {
        needsReview = true;
        String ownerComment = "Несколько владельцев: " + allSubscribersRaw;
        comment = comment.isEmpty() ? ownerComment : comment + " | " + ownerComment;
      }
    } else {
      estate.setEstateSubscriber(null);
    }
    estate.setImportComment(comment.isEmpty() ? null : comment);
    estate.setNeedsManualReview(needsReview);

    estate.setEstateStateCode(toString(rawValues.get("estateStateCode")));
    estate.setEstateArea(parseDecimal(rawValues.get("estateArea")));
    estate.setFloor(parseInteger(rawValues.get("floor")));
    estate.setIsSewerage(parseBoolean(rawValues.get("isSewerage")));
    estate.setIsWater(parseBoolean(rawValues.get("isWater")));
    estate.setIsHeating(parseBoolean(rawValues.get("isHeating")));

    estate.setEstateType(managed(findOrCreateEstateType(toString(rawValues.get("estateType")))));
    estate.setSupplyType(managed(findOrCreateSupplyType(toString(rawValues.get("supplyType")))));
    estate.setEstateZone(managed(findOrCreateZone(toString(rawValues.get("estateZone")))));
  }

  @Override
  public Estate saveEstate(Estate estate) {
    return estateRepo.save(estate);
  }

  private Integer parseInteger(Object raw) {
    if (raw == null) return null;
    String s = raw.toString().trim();
    if (s.isEmpty()) return null;
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private BigDecimal parseDecimal(Object raw) {
    if (raw == null) return null;
    try {
      return new BigDecimal(raw.toString().replace(',', '.').trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private boolean parseBoolean(Object raw) {
    if (raw == null) return false;
    String s = raw.toString().toLowerCase().trim();
    return s.equals("Y") || s.equals("1") || s.equals("yes") || s.equals("да");
  }

  private String toString(Object raw) {
    return raw != null ? Objects.toString(raw, "").trim() : null;
  }

  public <T extends Model> T managed(T entity) {
    if (entity == null) return null;
    if (JPA.em().contains(entity)) return entity;
    if (entity.getId() != null) {
      @SuppressWarnings("unchecked")
      Class<T> clazz =
          (Class<T>)
              (entity instanceof HibernateProxy
                  ? ((HibernateProxy) entity).getHibernateLazyInitializer().getPersistentClass()
                  : entity.getClass());
      T managedEntity = JPA.em().find(clazz, entity.getId());
      return managedEntity != null ? managedEntity : entity;
    }
    return entity;
  }

  @Override
  public Estate findOrCreateEstate(ImportEstateHelper.EstateCsvRow row) {
    if (row == null) {
      return null;
    }

    DarekRegion reg = managed(findOrCreateRegion(row.estateDarekRegion));
    DarekLocality loc = managed(findOrCreateLocality(row.estateDarekLocality, reg));
    DarekDistrict dist = managed(findOrCreateDistrict(row.estateDarekDistrict, loc));
    DarekStreet str = managed(findOrCreateStreet(row.estateDarekStreet, null, loc));

    StringBuilder jpql = new StringBuilder();
    List<Object> params = new ArrayList<>();

    jpql.append("self.estateDarekRegion    = ?1");
    params.add(reg);
    jpql.append(" AND self.estateDarekLocality = ?2");
    params.add(loc);
    if (dist != null) {
      jpql.append(" AND self.estateDarekDistrict = ?3");
      params.add(dist);
    }
    jpql.append(" AND self.estateDarekStreet   = ?" + (params.size() + 1));
    params.add(str);
    jpql.append(" AND self.estateNum           = ?" + (params.size() + 1));
    params.add(row.estateNum);

    if (row.estateSubNum != null) {
      jpql.append(" AND self.estateSubNum = ?" + (params.size() + 1));
      params.add(row.estateSubNum);
    } else {
      jpql.append(" AND self.estateSubNum IS NULL");
    }

    if (row.estateAddLiter != null && !row.estateAddLiter.trim().isEmpty()) {
      jpql.append(" AND self.estateAddLiter = ?" + (params.size() + 1));
      params.add(row.estateAddLiter.trim());
    } else {
      jpql.append(" AND self.estateAddLiter IS NULL");
    }

    Estate e = estateRepo.all().filter(jpql.toString(), params.toArray()).fetchOne();

    if (e == null) {
      e = new Estate();
      e.setEstateStateCode(row.estateStateCode);
      e.setEstateNum(row.estateNum);
      e.setEstateSubNum(row.estateSubNum);
      e.setEstateAddLiter(row.estateAddLiter);
      e.setEstateArea(row.estateArea);
      e.setFloor(row.floor);

      e.setEstateDarekRegion(reg);
      e.setEstateDarekLocality(loc);
      e.setEstateDarekDistrict(dist);
      e.setEstateDarekStreet(str);

      e.setEstateZone(managed(findOrCreateZone(row.estateZone)));
      e.setEstateType(managed(findOrCreateEstateType(row.estateType)));
      e.setSupplyType(managed(findOrCreateSupplyType(row.supplyType)));
      Partner subscriber = findPartnerBySimpleFullName(row.estateSubscriber);
      if (subscriber != null) {
        e.setEstateSubscriber(managed(subscriber));
      }

      e.setIsSewerage(row.sewerage);
      e.setIsWater(row.water);
      e.setIsHeating(row.heating);

      e.setEstateWaterBalance(BigDecimal.ZERO);
      e.setEstateHeatingBalance(BigDecimal.ZERO);
      e.setEstateSewerageBalance(BigDecimal.ZERO);
      e.setEstateElectricityBalance(BigDecimal.ZERO);
      e.setEstateGasBalance(BigDecimal.ZERO);

      e.setAccountGenerate(Boolean.TRUE);
      e = estateRepo.save(e);
    }

    String natKey = naturalKey(row, reg, loc, str);
    estateCache.putIfAbsent(natKey, e);

    return e;
  }

  private static String naturalKey(
      ImportEstateHelper.EstateCsvRow r, DarekRegion reg, DarekLocality loc, DarekStreet str) {

    return "%s|%s|%s|%s|%s|%s"
        .formatted(
            reg != null ? reg.getId().toString() : "",
            loc != null ? loc.getId().toString() : "",
            str != null ? str.getId().toString() : "",
            r.estateNum != null ? r.estateNum.toString() : "",
            r.estateSubNum != null ? r.estateSubNum.toString() : "",
            r.estateAddLiter != null ? r.estateAddLiter.trim() : "");
  }

  private String buildFullStreet(String nameRu, String typeRu) {
    return Strings.isNullOrEmpty(typeRu)
        ? nameRu.trim()
        : (typeRu.trim() + " " + nameRu.trim()).trim();
  }

  @Override
  public DarekRegion findOrCreateRegion(String nameRu) {
    if (Strings.isNullOrEmpty(nameRu)) return null;
    String key = nameRu.trim().toLowerCase();

    return regionCache.computeIfAbsent(
        key,
        k -> {
          DarekRegion r = regionRepo.all().filter("self.nameRu = ?1", nameRu.trim()).fetchOne();
          if (r == null) {
            r = new DarekRegion();
            r.setNameRu(nameRu.trim());
            regionRepo.save(r);
          }
          return r;
        });
  }

  @Override
  public DarekLocality findOrCreateLocality(String nameRu, DarekRegion region) {
    if (Strings.isNullOrEmpty(nameRu)) return null;
    String key = (region == null ? "_" : region.getId()) + "|" + nameRu.trim().toLowerCase();

    return localityCache.computeIfAbsent(
        key,
        k -> {
          DarekLocality l =
              localityRepo
                  .all()
                  .filter(
                      "self.nameRu = ?1 AND self.darekRegionLocalityId = ?2", nameRu.trim(), region)
                  .fetchOne();
          if (l == null) {
            l = new DarekLocality();
            l.setNameRu(nameRu.trim());
            l.setDarekRegionLocalityId(region);
            localityRepo.save(l);
          }
          return l;
        });
  }

  @Override
  public DarekDistrict findOrCreateDistrict(String nameRu, DarekLocality locality) {
    if (Strings.isNullOrEmpty(nameRu) || locality == null) return null;
    String key = locality.getId() + "|" + nameRu.trim().toLowerCase();

    return districtCache.computeIfAbsent(
        key,
        k -> {
          DarekDistrict d =
              districtRepo
                  .all()
                  .filter(
                      "self.nameRu = ?1 AND self.darekLocalityDistrictId = ?2",
                      nameRu.trim(),
                      locality)
                  .fetchOne();
          if (d == null) {
            d = new DarekDistrict();
            d.setNameRu(nameRu.trim());
            d.setDarekLocalityDistrictId(locality);
            districtRepo.save(d);
          }
          return d;
        });
  }

  @Override
  public DarekStreet findOrCreateStreet(String nameRu, String typeRu, DarekLocality locality) {
    if (Strings.isNullOrEmpty(nameRu) || locality == null) return null;
    String key =
        locality.getId()
            + "|"
            + (typeRu == null ? "_" : typeRu.trim().toLowerCase())
            + "|"
            + nameRu.trim().toLowerCase();

    return streetCache.computeIfAbsent(
        key,
        k -> {
          String full = buildFullStreet(nameRu, typeRu);

          String jpql = "self.fullStreet = ?1 AND self.darekLocalityStreetId = ?2";

          Query<DarekStreet> q = streetRepo.all().filter(jpql, full, locality);

          DarekStreet s = q.fetchOne();
          if (s == null) {
            jpql = "self.nameRu = ?1 AND self.darekLocalityStreetId = ?2";

            q = streetRepo.all().filter(jpql, nameRu.trim(), locality);

            s = q.fetchOne();
          }

          if (s != null) {
            boolean dirty = false;
            if (!Objects.equals(s.getTypeRu(), typeRu)) {
              s.setTypeRu(typeRu);
              dirty = true;
            }
            if (!Objects.equals(s.getFullStreet(), full)) {
              s.setFullStreet(full);
              dirty = true;
            }
            if (dirty) streetRepo.save(s);
            return s;
          }

          DarekLocality managedLoc =
              JPA.em().contains(locality) ? locality : JPA.em().merge(locality);

          s = new DarekStreet();
          s.setNameRu(nameRu.trim());
          s.setFullStreet(nameRu.trim());
          s.setTypeRu(typeRu);
          s.setDarekLocalityStreetId(managedLoc);
          streetRepo.save(s);

          return s;
        });
  }

  @Override
  public EstateZone findOrCreateZone(String zoneCode) {
    if (Strings.isNullOrEmpty(zoneCode)) return null;
    String key = WS.matcher(zoneCode).replaceAll(" ").trim().toLowerCase();

    return zoneCache.computeIfAbsent(
        key,
        k -> {
          EstateZone z = zoneRepo.all().filter("LOWER(TRIM(self.zone)) = ?1", key).fetchOne();
          if (z == null) {
            z = new EstateZone();
            z.setZone(zoneCode.trim());
            zoneRepo.save(z);
          }
          return z;
        });
  }

  @Override
  public EstateType findOrCreateEstateType(String typeCode) {
    if (Strings.isNullOrEmpty(typeCode)) return null;
    String key = typeCode.trim().toLowerCase();

    return typeCache.computeIfAbsent(
        key,
        k -> {
          EstateType t = typeRepo.all().filter("self.type = ?1", typeCode.trim()).fetchOne();
          if (t == null) {
            t = new EstateType();
            t.setType(typeCode.trim());
            typeRepo.save(t);
          }
          return t;
        });
  }

  @Override
  public SupplyType findOrCreateSupplyType(String typeCode) {
    if (Strings.isNullOrEmpty(typeCode)) return null;
    String key = typeCode.trim().toLowerCase();

    return supplyCache.computeIfAbsent(
        key,
        k -> {
          SupplyType s = supplyRepo.all().filter("self.type = ?1", typeCode.trim()).fetchOne();
          if (s == null) {
            s = new SupplyType();
            s.setType(typeCode.trim());
            supplyRepo.save(s);
          }
          return s;
        });
  }

  @Override
  public Partner findPartnerBySimpleFullName(String fullName) {
    if (Strings.isNullOrEmpty(fullName)) {
      return null;
    }
    String key = fullName.trim().toLowerCase();

    Partner cached = partnerCache.get(key);
    if (cached != null) {
      return cached;
    }
    Partner p = partnerRepo.all().filter("self.simpleFullName = ?1", fullName.trim()).fetchOne();
    if (p != null) {
      partnerCache.put(key, p);
    }
    return p;
  }
}
