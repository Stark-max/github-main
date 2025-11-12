package com.axelor.apps.estate.service;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.TraceBackRepository;
import com.axelor.apps.base.exceptions.BaseExceptionMessage;
import com.axelor.apps.estate.db.DarekStreet;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.apps.estate.db.repo.EstateManagementRepository;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.dto.*;
import com.axelor.apps.estate.dto.MeterDataDto;
import com.axelor.apps.estate.dto.MeterDto;
import com.axelor.apps.estate.dto.request.*;
import com.axelor.apps.estate.dto.request.FilterEstateRequest;
import com.axelor.apps.estate.dto.request.GetEstatesByAddressRequest;
import com.axelor.apps.estate.dto.request.SortEstateRequest;
import com.axelor.apps.estate.dto.response.EstateForClientsResponse;
import com.axelor.apps.estate.dto.response.EstateResponse;
import com.axelor.apps.estate.dto.response.ReadingResponse;
import com.axelor.apps.estate.rest.TestRestController;
import com.axelor.auth.AuthUtils;
import com.axelor.db.JPA;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.google.common.base.Strings;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import javax.persistence.EntityManager;
import javax.persistence.Query;
import javax.persistence.TypedQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EstateServiceImpl extends EstateManagementRepository implements EstateService {
  protected EstateRepository estateRepository;
  protected EntityManager em;
  private static final int LENGTH = 8;
  protected Random random;
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  @Inject private BillingService billingService;

  @Inject
  public EstateServiceImpl(EstateRepository estateRepository, EntityManager em, Random random) {
    this.estateRepository = estateRepository;
    this.em = em;
    this.random = random;
  }

  @Override
  public String generateUtilityAccountNumber() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < LENGTH; i++) {
      sb.append(random.nextInt(10));
    }
    return sb.toString();
  }

  public boolean isApartmentNumberAvailable(Integer estateSubNum, String viewTitleEstate) {

    long count =
        estateRepository
            .all()
            .filter("self.estateSubNum =: estateSubNum AND self.viewTitleEstate =: viewTitleEstate")
            .bind("estateSubNum", estateSubNum)
            .bind("viewTitleEstate", viewTitleEstate)
            .count();
    return count == 0;
  }

  public boolean isHouseAvailable(int estateNum, String viewTitleEstate) {

    long count =
        estateRepository
            .all()
            .filter("self.estateNum =: estateNum AND self.viewTitleEstate =: viewTitleEstate")
            .bind("estateNum", estateNum)
            .bind("viewTitleEstate", viewTitleEstate)
            .count();
    return count == 0;
  }

  @Transactional(rollbackOn = {Exception.class})
  public void createEstate(int estateNum, Estate estate) {
    if (isHouseAvailable(estateNum, estate.getViewTitleEstate())) {
      Estate newEstate = copyEstate(estate);
      newEstate.setEstateNum(estateNum);

      String localityName =
          estate.getEstateDarekLocality() != null
              ? estate.getEstateDarekLocality().getNameEn()
              : "Unknown";
      newEstate.setViewTitleEstate(localityName + ", " + estateNum);

      estateRepository.save(newEstate);
      LOG.info("Estate {}", newEstate);
    }
  }

  @Transactional(rollbackOn = {Exception.class})
  public void createApartment(int apartmentNumber, Estate estate) {
    if (isApartmentNumberAvailable(apartmentNumber, estate.getViewTitleEstate())) {
      Estate newEstate = copyEstate(estate);
      newEstate.setEstateNum(estate.getEstateNum());
      newEstate.setEstateSubNum(apartmentNumber);
      estateRepository.save(newEstate);
      LOG.info("Estate {}", newEstate);
    }
  }

  @Override
  @Transactional(rollbackOn = {Exception.class})
  public void createApartmentAndAccount(int i, Estate estate) {
    if (isApartmentNumberAvailable(i, estate.getViewTitleEstate())) {
      Estate newEstate = copyEstate(estate);
      newEstate.setEstateNum(estate.getEstateNum());
      newEstate.setEstateSubNum(i);
      newEstate.setEstateAccount(generateUtilityAccountNumber());
      estateRepository.save(newEstate);
      LOG.info("Estate {}", newEstate);
    }
  }

  @Override
  @Transactional(rollbackOn = {Exception.class})
  public void createEstateAndAccount(int i, Estate estate) {
    if (isHouseAvailable(i, estate.getViewTitleEstate())) {
      Estate newEstate = copyEstate(estate);
      newEstate.setEstateNum(i);
      newEstate.setEstateAccount(generateUtilityAccountNumber());
      estateRepository.save(newEstate);
      LOG.info("Estate {}", newEstate);
    }
  }

  @Override
  public boolean isIncorrectAccountValue(Estate estate) {
    String newName = estate.getEstateAccount();
    if (Strings.isNullOrEmpty(newName) || !newName.matches("\\d+")) {
      LOG.info("Invalid account number: {}", newName);
      return true;
    }
    return false;
  }

  @Override
  public void updateEstateBalance(Estate paymentEstate, BigDecimal paidAmount)
      throws AxelorException {
    if (paymentEstate == null) {
      throw new AxelorException(
          TraceBackRepository.CATEGORY_MISSING_FIELD,
          I18n.get("No estate associated with this payment voucher."),
          I18n.get(BaseExceptionMessage.EXCEPTION));
    }
    LOG.info("Updating estate balance with paid amount: {}", paidAmount);
    LOG.info("Paid amount scale: {}, precision: {}", paidAmount.scale(), paidAmount.precision());

    BigDecimal roundedPaidAmount = paidAmount.setScale(2, RoundingMode.HALF_UP);
    paymentEstate.setEstateBalance(paymentEstate.getEstateBalance().add(roundedPaidAmount));

    Beans.get(EstateRepository.class).save(paymentEstate);

    LOG.info(
        "Updated estate balance for estate {} with amount {}",
        paymentEstate.getId(),
        roundedPaidAmount);
  }

  @Override
  public boolean isThereDuplicateAccountQuery(Estate estate, boolean isInArchived) {
    String newName = estate.getEstateAccount();
    if (Strings.isNullOrEmpty(newName)) {
      return true;
    }
    Long estateId = estate.getId();
    StringBuilder filter =
        new StringBuilder("SELECT e FROM Estate e WHERE lower(e.estateAccount) = lower(:newName)");
    if (estateId != null) {
      filter.append(" AND e.id != :estateId");
    }
    if (isInArchived) {
      filter.append(" AND e.archived = true");
    } else {
      filter.append(" AND (e.archived != true OR e.archived is null)");
    }

    Query query = em.createQuery(filter.toString());
    query.setParameter("newName", newName);
    if (estateId != null) {
      query.setParameter("estateId", estateId);
    }

    return !query.getResultList().isEmpty();
  }

  private Estate copyEstate(Estate estate) {
    Estate newEstate = new Estate();
    newEstate.setEstateSubNum(estate.getEstateSubNum());
    newEstate.setViewTitleEstate(estate.getViewTitleEstate());
    newEstate.setEstateType(estate.getEstateType());
    newEstate.setEstateStatus(estate.getEstateStatus());
    newEstate.setEstateDetails(estate.getEstateDetails());
    newEstate.setEstateSubscriber(null);
    newEstate.setEstateAddLiter(estate.getEstateAddLiter());
    newEstate.setEstateDarekRegion(estate.getEstateDarekRegion());
    newEstate.setEstateDarekLocality(estate.getEstateDarekLocality());
    newEstate.setEstateDarekDistrict(estate.getEstateDarekDistrict());
    newEstate.setEstateDarekStreet(estate.getEstateDarekStreet());
    newEstate.setEstateZone(estate.getEstateZone());
    return newEstate;
  }

  @Override
  public Estate findByAccount(String account) {
    return estateRepository
        .all()
        .filter("self.estateAccount = :account")
        .bind("account", account)
        .fetchOne();
  }

  @Override
  public void addMeterReadings(Estate estate, List<TestRestController.MeterReading> data) {
    if (estate == null || data == null || data.isEmpty()) {
      LOG.warn("Estate or meter reading data is null or empty.");
      return;
    }

    Map<String, Meter> meterMap =
        estate.getMeterList().stream().collect(Collectors.toMap(Meter::getMeterName, m -> m));

    Map<Meter, Reading> lastReadingsMap;
    if (!meterMap.isEmpty()) {
      EntityManager em = JPA.em();
      TypedQuery<Reading> query =
          em.createQuery(
              "SELECT r FROM Reading r WHERE r.readingMeter IN :meters AND r.readingDate = "
                  + "(SELECT MAX(r2.readingDate) FROM Reading r2 WHERE r2.readingMeter = r.readingMeter)",
              Reading.class);
      query.setParameter("meters", meterMap.values());

      lastReadingsMap =
          query.getResultList().stream()
              .collect(Collectors.toMap(Reading::getReadingMeter, reading -> reading));
    } else {
      lastReadingsMap = java.util.Collections.emptyMap();
    }

    for (TestRestController.MeterReading meterReadingDto : data) {
      Meter meter = meterMap.get(meterReadingDto.getMeters());

      if (meter == null) {
        LOG.warn("Meter not found in estate {}: {}", estate.getId(), meterReadingDto.getMeters());
        continue;
      }

      BigDecimal newReadingValue =
          new BigDecimal(meterReadingDto.getReadings()).setScale(2, RoundingMode.HALF_UP);

      Reading lastReading = lastReadingsMap.get(meter);

      if (lastReading != null && newReadingValue.compareTo(lastReading.getReading()) < 0) {
        throw new IllegalArgumentException(
            "Новое показание счётчика '"
                + meter.getMeterName()
                + "' ("
                + newReadingValue
                + ") не может быть меньше последнего показания ("
                + lastReading.getReading()
                + ")");
      }

      //      LocalDateTime newReadingDate = LocalDateTime.now();
      //
      //      LocalDate now = LocalDate.now();
      //
      //      LocalDateTime startReadingsDate = now.withDayOfMonth(20).atStartOfDay();
      //      LocalDateTime endReadingsDate = now.withDayOfMonth(25).atTime(23, 59, 59);
      //
      //      if (newReadingDate.isBefore(startReadingsDate) ||
      // newReadingDate.isAfter(endReadingsDate)) {
      //        throw new IllegalArgumentException("Сейчас нельзя передавать показания");
      //      }

      if (lastReading != null && newReadingValue.compareTo(lastReading.getReading()) == 0) {
        LOG.warn(
            "Skipping duplicate meter reading for meter '{}': {}",
            meter.getMeterName(),
            newReadingValue);
        continue;
      }

      Reading reading = new Reading();
      reading.setReadingMeter(meter);
      reading.setReadingEstate(estate);
      reading.setReading(newReadingValue);
      reading.setReadingDate(LocalDateTime.now());

      JPA.runInTransaction(
          () -> {
            JPA.save(reading);
          });

      LOG.info("Meter reading added successfully: {} - {}", meter.getMeterName(), newReadingValue);
    }
  }

  @Override
  @Transactional(rollbackOn = Exception.class)
  public void pullMEData(List<Estate> estates) {

    if (estates == null || estates.isEmpty()) {
      return;
    }

    // ─── 1. Собираем ID для выборки ─────────────────────────────────────────────
    List<Long> ids = estates.stream().map(Estate::getId).filter(Objects::nonNull).toList();
    if (ids.isEmpty()) {
      return;
    }

    final int CHUNK = 500; // чтобы не перегружать БД/память

    //    for (int from = 0; from < ids.size(); from += CHUNK) {
    //      List<Long> slice = ids.subList(from, Math.min(from + CHUNK, ids.size()));
    //
    //        /* 2. Один SELECT + LEFT JOIN FETCH на пачку
    //              Важно: используем com.axelor.db.Query, а НЕ org.hibernate.query.Query */
    //      List<Estate> batch = Query
    //              .of(Estate.class)
    //              .filter("self.id in :ids")
    //              .bind("ids", slice)
    //              .fetchJoin("estateDarekStreet")   // подтягиваем улицу одной пачкой
    //              .fetch();
    //
    //      /* 3. Параллельная обработка обращения к внешнему API */
    //      batch.parallelStream()
    //              .filter(this::hasValidAddress)
    //              .forEach(e -> {
    //                try {
    //                  billingService.syncEstateWithBilling(e);
    //                } catch (Exception ex) {
    //                  LOG.warn("ME-sync failed for estate {}: {}", e.getId(), ex.getMessage(),
    // ex);
    //                }
    //              });
    //    }
  }

  @Override
  public Estate findByFullAddress(String fullAddress) {
    return com.axelor.db.Query.of(Estate.class)
        .filter("self.viewTitleEstate like :fullAddress")
        .bind("fullAddress", fullAddress)
        .fetchOne();
  }

  @Override
  public Estate findByRegisteredAddress(RegisterDto registerDto) {
    String locality = registerDto.getCity();
    String street = registerDto.getStreet();
    String houseNumber = registerDto.getHouseNumber();
    String apartmentNumber = registerDto.getApartmentNumber();

    System.out.println(
        "Searching for estate with locality: "
            + locality
            + ", street: "
            + street
            + ", houseNumber: "
            + houseNumber
            + ", apartmentNumber: "
            + apartmentNumber);

    return com.axelor.db.Query.of(Estate.class)
        .filter(
            "self.estateDarekLocality.nameRu = :locality AND "
                + "self.estateDarekStreet.fullStreet = :street AND "
                + "self.estateNum = :houseNumber AND "
                + "self.estateSubNum = :apartmentNumber")
        .bind("locality", locality)
        .bind("street", street)
        .bind("houseNumber", houseNumber)
        .bind("apartmentNumber", apartmentNumber)
        .fetchOne();
  }

  @Override
  public List<MeterDto> checkMeter(String address) {
    Estate estate = findByFullAddress(address);
    List<Meter> meters = estate.getMeterList();
    if (meters.isEmpty()) {
      LOG.warn("Estate or meters not found for address: {}", address);
      return Collections.emptyList();
    }
    List<MeterDto> meterDtos = new ArrayList<>();
    for (Meter meter : meters) {
      if (meter.getReadingList() == null || meter.getReadingList().isEmpty()) {
        LOG.warn("No readings found for meter: {}", meter.getMeterName());
        continue;
      }
      MeterDto dto = toDto(meter);
      dto.setAddress(estate.getViewTitleEstate());
      dto.setLastname(estate.getEstateSubscriber().getFullName());
      meterDtos.add(dto);
    }
    return meterDtos;
  }

  private MeterDto toDto(Meter meter) {
    Reading lastReading =
        meter.getReadingList().stream()
            .max(Comparator.comparing(Reading::getReadingDate))
            .orElse(null);
    MeterDto dto = new MeterDto();
    dto.setMeter(meter.getMeterName());
    dto.setLastReading(lastReading.getReading().toString());
    dto.setLastReadingDate(lastReading.getReadingDate());
    return dto;
  }

  @Override
  public Partner checkClient(String address) {
    Estate estate = findByFullAddress(address);
    return estate.getEstateSubscriber();
  }

  @Override
  public List<MeterDataDto> getMetersData(String address, String meterName) {
    Estate estate = findByFullAddress(address);
    if (estate == null) {
      LOG.warn("Estate not found for address: {}", address);
      return Collections.emptyList();
    }

    List<Meter> meters = estate.getMeterList();
    if (meterName != null && !meterName.isEmpty()) {
      meters = meters.stream().filter(m -> m.getMeterName().equalsIgnoreCase(meterName)).toList();
    }

    List<MeterDataDto> meterDataDtos = new ArrayList<>();
    for (Meter meter : meters) {
      for (Reading reading : meter.getReadingList()) {
        MeterDataDto dto = toMeterDataDto(reading);
        meterDataDtos.add(dto);
      }
    }
    return meterDataDtos;
  }

  @Override
  public BlueCardDataDto getBlueCardData(RequestDto requestDto) {
    Estate estate = findByFullAddress(requestDto.getAddress());
    LOG.debug("Fetching blue card data for address: {}", requestDto.getAddress());
    if (estate == null) {
      LOG.warn("Estate not found for address: {}", requestDto.getAddress());
      return null;
    }
    BlueCardDataDto blueCardDataDto = new BlueCardDataDto();
    blueCardDataDto.setEstateStateCode(estate.getEstateStateCode());
    blueCardDataDto.setFullAddress(estate.getViewTitleEstate());
    blueCardDataDto.setFullName(maskFullName(estate.getEstateSubscriber().getFullName()));
    return blueCardDataDto;
  }

  @Override
  public List<YellowCardDataDto> getYellowCards(String address) {
    Estate estate = findByFullAddress(address);
    if (estate == null) {
      LOG.warn("Estate not found for address: {}", address);
      return Collections.emptyList();
    }

    List<YellowCardDataDto> yellowCards = new ArrayList<>();

    if (estate.getIsWater()) {
      YellowCardDataDto waterCard = new YellowCardDataDto();
      waterCard.setName("МП 'ТОКМОК Водоканал'");
      waterCard.setDebt(estate.getEstateWaterBalance());
      waterCard.setSubPersonalAccount(estate.getWaterAccount());
      setAddressData(waterCard, estate);
      yellowCards.add(waterCard);
    }
    if (estate.getIsHeating()) {
      YellowCardDataDto heatingCard = new YellowCardDataDto();
      heatingCard.setName("МП 'ТОКМОК Теплосеть'");
      heatingCard.setDebt(estate.getEstateHeatingBalance());
      heatingCard.setSubPersonalAccount(estate.getHeatingAccount());
      setAddressData(heatingCard, estate);
      yellowCards.add(heatingCard);
    }
    if (estate.getIsSewerage()) {
      YellowCardDataDto sewerageCard = new YellowCardDataDto();
      sewerageCard.setName("МП 'ТОКМОК Канализация'");
      sewerageCard.setDebt(estate.getEstateSewerageBalance());
      sewerageCard.setSubPersonalAccount(estate.getSewerageAccount());
      setAddressData(sewerageCard, estate);
      yellowCards.add(sewerageCard);
    }

    return yellowCards;
  }

  private void setAddressData(YellowCardDataDto card, Estate estate) {
    card.setCityName(estate.getEstateDarekLocality().getNameRu());
    card.setStreetName(estate.getEstateDarekStreet().getNameRu());
    card.setNumber(
        estate.getEstateNum()
            + (estate.getEstateSubNum() != null ? ", кв. " + estate.getEstateSubNum() : ""));
  }

  private String maskFullName(String fullName) {
    if (fullName == null || fullName.isBlank()) return "";
    String[] parts = fullName.trim().split("\\s+");
    StringBuilder sb = new StringBuilder();
    for (String part : parts) {
      if (!part.isEmpty()) {
        sb.append(part.charAt(0)).append("*****").append(" ");
      }
    }
    return sb.toString().trim();
  }

  private MeterDataDto toMeterDataDto(Reading reading) {
    if (reading == null) return null;
    MeterDataDto dto = new MeterDataDto();
    dto.setReadings(reading.getReading().toString());
    dto.setReadingDate(LocalDate.from(reading.getReadingDate()));
    dto.setSystem("");
    return dto;
  }

  /* ──────────────────────── helpers ───────────────────────── */

  private boolean hasValidAddress(Estate e) {
    if (e.getEstateDarekStreet() == null || e.getEstateNum() == null) {
      return false;
    }
    return (e.getEstateDarekStreet().getFullStreet() != null
            && !e.getEstateDarekStreet().getFullStreet().isBlank())
        || (e.getEstateDarekStreet().getNameRu() != null
            && !e.getEstateDarekStreet().getNameRu().isBlank());
  }

  /**
   * Возвращает информацию об объекте недвижимости (Estate) по номеру лицевого счёта и группе
   * контроллера.
   *
   * <p>
   *
   * @param account номер лицевого счёта объекта недвижимости
   * @return объект {@link EstateResponse}, содержащий ID, имя абонента, полный адрес объекта и
   *     баланс; {@code null}, если объект не найден или не соответствует условиям
   */
  @Override
  public EstateResponse findEstateByAccount(String account) {
    String group = AuthUtils.getUser().getGroup().getName();
    Estate estate =
        estateRepository
            .all()
            .filter("self.estateAccount = :account")
            .bind("account", account)
            .fetchOne();
    if (estate == null) return null;
    return EstateResponse.fromEstate(estate, group);
  }

  /**
   * Возвращает список объектов недвижимости (Estate), отфильтрованных по имени абонента и группе
   * контроллера.
   *
   * <p>Результаты сортируются по улице (estateDarekStreet.nameRu), номеру дома (estateNum) и
   * дополнительному номеру (estateSubNum).
   *
   * @param nameForSearch шаблон имени абонента (например, "%Иванов%")
   * @return список {@link EstateResponse}, содержащих ID, имя абонента, полный адрес объекта и
   *     баланс
   */
  @Override
  public List<EstateResponse> findAllEstatesByName(String nameForSearch) {
    String group = AuthUtils.getUser().getGroup().getName();
    String name = "%" + nameForSearch + "%";
    List<Estate> estates =
        estateRepository
            .all()
            .filter("self.estateSubscriber.simpleFullName like :name")
            .bind("name", name)
            .order("estateDarekStreet.nameRu")
            .order("estateNum")
            .order("estateSubNum")
            .fetch();
    return estates.stream().map(estate -> EstateResponse.fromEstate(estate, group)).toList();
  }

  /**
   * Возвращает список объектов недвижимости (Estate) по адресу — зоне, улице и номеру.
   *
   * <p>Поиск поддерживает частичное совпадение по названию улицы и необязательную зону. Если номер
   * дома не указан, он не участвует в фильтрации.
   *
   * <p>Результаты отсортированы по названию улицы, номеру дома и дополнительному номеру.
   *
   * @param request объект запроса с полями zone (зона), street (улица), estateNum (номер дома)
   * @return список {@link EstateResponse}, содержащий ID, имя абонента, полный адрес объекта и
   *     баланс
   */
  @Override
  public List<EstateResponse> findAllEstatesByAddress(GetEstatesByAddressRequest request) {
    String group = AuthUtils.getUser().getGroup().getName();
    String zone = request.zone() == null || request.zone().trim().isEmpty() ? "%" : request.zone();
    String street = request.street().trim().isEmpty() ? "%" : "%" + request.street() + "%";
    Integer estateNum = request.estateNum();
    List<Estate> estates =
        estateNum == null
            ? estateRepository
                .all()
                .filter(
                    "(self.estateZone.zone like :zone or self.estateZone.zone is null) AND "
                        + "self.estateDarekStreet.nameRu like :street")
                .bind("zone", zone)
                .bind("street", street)
                .order("estateDarekStreet.nameRu")
                .order("estateNum")
                .order("estateSubNum")
                .fetch()
            : estateRepository
                .all()
                .filter(
                    "(self.estateZone.zone like :zone or self.estateZone.zone is null) AND "
                        + "self.estateDarekStreet.nameRu like :street AND "
                        + "self.estateNum = :estateNum")
                .bind("zone", zone)
                .bind("street", street)
                .bind("estateNum", estateNum)
                .order("estateDarekStreet.nameRu")
                .order("estateNum")
                .order("estateSubNum")
                .fetch();
    return estates.stream().map(estate -> EstateResponse.fromEstate(estate, group)).toList();
  }

  /**
   * Фильтрует и сортирует список объектов недвижимости по различным критериям.
   *
   * <p>Метод принимает список идентификаторов объектов недвижимости и применяет следующие фильтры:
   *
   * <ul>
   *   <li><b>Фильтрация по задолженности:</b> если {@code debtOnly} = true — выбираются только
   *       объекты с положительным балансом.
   *   <li><b>Фильтрация по наличию счётчиков:</b> если {@code withMeters} = true — выбираются
   *       объекты, у которых есть хотя бы один счётчик, тип которого совпадает с группой текущего
   *       контроллера.
   *   <li><b>Фильтрация по отсутствию счётчиков:</b> если {@code withoutMeters} = true — выбираются
   *       объекты, у которых нет ни одного счётчика, тип которого совпадает с группой текущего
   *       контроллера.
   * </ul>
   *
   * После фильтрации, список сортируется по следующим полям:
   *
   * <ul>
   *   <li>Название улицы (nameRu) — по возрастанию
   *   <li>Номер объекта (estateNum) — по возрастанию, null сначала
   *   <li>Под-номер объекта (estateSubNum) — по возрастанию, null сначала
   * </ul>
   *
   * @param request объект запроса, содержащий:
   *     <ul>
   *       <li>список ID объектов недвижимости ({@code estateIds})
   *       <li>флаг {@code debtOnly} — фильтрация только должников
   *       <li>флаг {@code withMeters} — фильтрация по наличию счётчиков определённого типа
   *       <li>флаг {@code withoutMeters} — фильтрация по отсутствию таких счётчиков
   *     </ul>
   *
   * @return список объектов недвижимости, преобразованных в {@link EstateResponse}, отсортированных
   *     по заданным критериям; {@code null}, если среди полученных объектов встречается {@code
   *     null}.
   */
  @Override
  public List<EstateResponse> filterEstate(FilterEstateRequest request) {
    String group = AuthUtils.getUser().getGroup().getName();
    List<Estate> estates = estateRepository.findByIds(request.estateIds());
    if (estates.contains(null)) {
      return null;
    }
    if (request.debtOnly()) {
      switch (group) {
        case "Water" ->
            estates =
                estates.stream()
                    .filter(
                        e ->
                            e.getEstateWaterBalance() != null
                                && e.getEstateWaterBalance().compareTo(BigDecimal.ZERO) > 0)
                    .toList();
        case "Electricity" ->
            estates =
                estates.stream()
                    .filter(
                        e ->
                            e.getEstateElectricityBalance() != null
                                && e.getEstateElectricityBalance().compareTo(BigDecimal.ZERO) > 0)
                    .toList();
        case "Gas" ->
            estates =
                estates.stream()
                    .filter(
                        e ->
                            e.getEstateGasBalance() != null
                                && e.getEstateGasBalance().compareTo(BigDecimal.ZERO) > 0)
                    .toList();
        case "Heating" ->
            estates =
                estates.stream()
                    .filter(
                        e ->
                            e.getEstateHeatingBalance() != null
                                && e.getEstateHeatingBalance().compareTo(BigDecimal.ZERO) > 0)
                    .toList();
        default -> {
          return null;
        }
      }
    }
    if (request.withMeters()) {
      estates =
          estates.stream()
              .filter(
                  e ->
                      e.getMeterList() != null
                          && e.getMeterList().stream()
                              .anyMatch(
                                  meter ->
                                      meter.getMeterType() != null
                                          && group.equals(meter.getMeterType().getType())))
              .toList();
    }
    if (request.withoutMeters()) {
      estates =
          estates.stream()
              .filter(
                  e ->
                      e.getMeterList() != null
                          && e.getMeterList().stream()
                              .noneMatch(
                                  meter ->
                                      meter.getMeterType() != null
                                          && group.equals(meter.getMeterType().getType())))
              .toList();
    }
    return estates.stream()
        .sorted(
            Comparator.comparing(
                    (Estate e) ->
                        Optional.ofNullable(e.getEstateDarekStreet())
                            .map(DarekStreet::getNameRu)
                            .orElse(""))
                .thenComparing(
                    Estate::getEstateNum, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(
                    Estate::getEstateSubNum, Comparator.nullsFirst(Comparator.naturalOrder())))
        .map(estate -> EstateResponse.fromEstate(estate, group))
        .toList();
  }

  /**
   * Сортирует список объектов недвижимости по заданному направлению.
   *
   * <p>Метод принимает список идентификаторов объектов и направление сортировки:
   *
   * <ul>
   *   <li>Если {@code asc} = true — сортировка по возрастанию
   *   <li>Если {@code desc} = true — сортировка по убыванию
   * </ul>
   *
   * Сортировка выполняется по следующим полям:
   *
   * <ol>
   *   <li>Название улицы (nameRu)
   *   <li>Номер объекта (estateNum)
   *   <li>Под-номер объекта (estateSubNum)
   * </ol>
   *
   * <p>При этом null-значения:
   *
   * <ul>
   *   <li>при сортировке по возрастанию — размещаются в начале списка
   *   <li>при сортировке по убыванию — размещаются в конце списка
   * </ul>
   *
   * <p><b>Важно:</b> допускается установка только одного флага сортировки — либо {@code asc}, либо
   * {@code desc}. Установка обоих флагов одновременно считается логической ошибкой, но не
   * блокируется.
   *
   * @param request объект запроса, содержащий список ID и направление сортировки
   * @return отсортированный список объектов, преобразованных в {@link EstateResponse}; {@code
   *     null}, если среди найденных объектов есть несуществующий (null)
   */
  @Override
  public List<EstateResponse> sortEstate(SortEstateRequest request) {
    String group = AuthUtils.getUser().getGroup().getName();
    List<Estate> estates = estateRepository.findByIds(request.estateIds());
    if (estates.contains(null)) {
      return null;
    }
    if (request.asc()) {
      estates =
          estates.stream()
              .sorted(
                  Comparator.comparing(
                          (Estate e) ->
                              Optional.ofNullable(e.getEstateDarekStreet())
                                  .map(DarekStreet::getNameRu)
                                  .orElse(""))
                      .thenComparing(
                          Estate::getEstateNum, Comparator.nullsFirst(Comparator.naturalOrder()))
                      .thenComparing(
                          Estate::getEstateSubNum,
                          Comparator.nullsFirst(Comparator.naturalOrder())))
              .toList();
    }
    if (request.desc()) {
      estates =
          estates.stream()
              .sorted(
                  Comparator.comparing(
                          (Estate e) ->
                              Optional.ofNullable(e.getEstateDarekStreet())
                                  .map(DarekStreet::getNameRu)
                                  .orElse(""),
                          Comparator.reverseOrder())
                      .thenComparing(
                          Estate::getEstateNum, Comparator.nullsLast(Comparator.reverseOrder()))
                      .thenComparing(
                          Estate::getEstateSubNum, Comparator.nullsLast(Comparator.reverseOrder())))
              .toList();
    }
    return estates.stream().map(estate -> EstateResponse.fromEstate(estate, group)).toList();
  }

  /**
   * Возвращает объект недвижимости по его идентификатору.
   *
   * <p>Если объект с указанным ID не найден, возвращается {@code null}.
   *
   * @param id идентификатор объекта недвижимости
   * @return {@link EstateResponse} с информацией об объекте; {@code null}, если объект не найден
   */
  @Override
  public EstateResponse findEstateById(Long id) {
    String group = AuthUtils.getUser().getGroup().getName();
    Estate estate = estateRepository.find(id);
    if (estate == null) {
      return null;
    }
    return EstateResponse.fromEstate(estate, group);
  }

  @Override
  public List<ReadingResponse> findReadingsByEstateId(Long id) {
    //    String group = AuthUtils.getUser().getGroup().getName();
    //    Estate estate = estateRepository.find(id);
    //    if (estate == null) {
    //      return null;
    //    }
    //    List<Meter> meters = estate.getMeterList().stream()
    //            .filter(meter -> meter.getMeterType().getType().equals(group))
    //            .toList();
    //    List<Reading> readings = meters.stream().map()
    return null;
  }

  /**
   * Ищет объект недвижимости по заданным параметрам (населённый пункт, улица, номер дома) без
   * под-номера.
   *
   * <p>Метод предназначен для поиска недвижимости, добавляемой клиентом, когда отсутствует
   * под-номер. Использует фильтрацию по следующим критериям:
   *
   * <ul>
   *   <li>Название населённого пункта (частичное совпадение, LIKE)
   *   <li>Название улицы (частичное совпадение, LIKE)
   *   <li>Номер дома (точное совпадение)
   *   <li>Под-номер должен быть null
   * </ul>
   *
   * Если объект найден — возвращается преобразованный DTO-ответ для клиента, в противном случае —
   * {@code null}.
   *
   * @param request объект запроса, содержащий данные: населённый пункт, улица, номер дома.
   * @return {@link EstateForClientsResponse} — DTO-ответ с данными объекта недвижимости, или {@code
   *     null}, если ничего не найдено.
   */
  @Override
  public EstateForClientsResponse findEstateForAddWithoutSubNum(
      AddEstateWithoutSubNumByClientsRequest request) {
    Estate estate =
        estateRepository
            .all()
            .filter(
                "self.estateDarekLocality.nameRu like :locality AND "
                    + "self.estateDarekStreet.nameRu like :street AND "
                    + "self.estateNum = :estateNum AND "
                    + "self.estateSubNum is null")
            .bind("locality", request.locality())
            .bind("street", request.street())
            .bind("estateNum", request.estateNum())
            .fetchOne();
    if (estate == null) return null;
    return EstateForClientsResponse.fromEstate(estate);
  }

  /**
   * Ищет объект недвижимости по заданным параметрам (населённый пункт, улица, номер дома и
   * под-номер).
   *
   * <p>Метод предназначен для поиска недвижимости, добавляемой клиентом, когда указан под-номер.
   * Использует фильтрацию по следующим критериям:
   *
   * <ul>
   *   <li>Название населённого пункта (частичное совпадение, LIKE)
   *   <li>Название улицы (частичное совпадение, LIKE)
   *   <li>Номер дома (точное совпадение)
   *   <li>Под-номер (точное совпадение)
   * </ul>
   *
   * Если объект найден — возвращается преобразованный DTO-ответ для клиента, в противном случае —
   * {@code null}.
   *
   * @param request объект запроса, содержащий данные: населённый пункт, улица, номер дома,
   *     под-номер.
   * @return {@link EstateForClientsResponse} — DTO-ответ с данными объекта недвижимости, или {@code
   *     null}, если ничего не найдено.
   */
  @Override
  public EstateForClientsResponse findEstateForAddWithSubNum(
      AddEstateWithSubNumByClientsRequest request) {
    Estate estate =
        estateRepository
            .all()
            .filter(
                "self.estateDarekLocality.nameRu like :locality AND "
                    + "self.estateDarekStreet.nameRu like :street AND "
                    + "self.estateNum = :estateNum AND "
                    + "self.estateSubNum = :estateSubNum")
            .bind("locality", request.locality())
            .bind("street", request.street())
            .bind("estateNum", request.estateNum())
            .bind("estateSubNum", request.estateSubNum())
            .fetchOne();
    if (estate == null) return null;
    return EstateForClientsResponse.fromEstate(estate);
  }

  /**
   * Получает список объектов недвижимости, сохранённых клиентом.
   *
   * <p>Производит выборку по переданному списку идентификаторов объектов. Если в списке результатов
   * есть {@code null} (какой-то объект не найден), возвращается {@code null}. Иначе — возвращается
   * список DTO-ответов для клиента.
   *
   * @param request объект запроса, содержащий список идентификаторов недвижимости, сохранённых
   *     клиентом.
   * @return список {@link EstateForClientsResponse}, представляющих найденные объекты; или {@code
   *     null}, если хотя бы один из объектов не найден.
   */
  @Override
  public List<EstateForClientsResponse> findAllSavedEstatesByClient(
      GetSavedEstatesByClientRequest request) {
    List<Estate> estates = estateRepository.findByIds(request.estateIds());
    if (estates.contains(null)) {
      return null;
    }
    return estates.stream().map(EstateForClientsResponse::fromEstate).toList();
  }

  /**
   * Получает объект недвижимости по его идентификатору.
   *
   * <p>Метод предназначен для отображения карточки объекта. Если объект найден — возвращается DTO с
   * его данными. Если объект не найден (null) — возвращается {@code null}.
   *
   * @param id идентификатор объекта недвижимости
   * @return {@link EstateForClientsResponse} — DTO с данными объекта; или {@code null}, если объект
   *     не найден.
   */
  @Override
  public EstateForClientsResponse findEstateForClientById(Long id) {
    Estate estate = estateRepository.find(id);
    if (estate == null) {
      return null;
    }
    return EstateForClientsResponse.fromEstate(estate);
  }
}
