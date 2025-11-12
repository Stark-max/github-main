package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.apps.estate.db.repo.*;
import com.axelor.auth.db.repo.UserRepository;
import com.axelor.db.JPA;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import javax.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ReadingServiceImpl implements ReadingService {

  protected ReadingRepository readingRepository;
  protected EntityManager entityManager;
  protected MeterRepository meterRepository;
  protected UserRepository userRepository;
  protected MeterService meterService;
  protected ReadingSourceRepository sourceRepository;
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Inject
  public ReadingServiceImpl(
      ReadingRepository readingRepository,
      EntityManager entityManager,
      MeterRepository meterRepository,
      UserRepository userRepository,
      ReadingSourceRepository sourceRepository,
      MeterService meterService) {
    this.readingRepository = readingRepository;
    this.entityManager = entityManager;
    this.meterRepository = meterRepository;
    this.userRepository = userRepository;
    this.sourceRepository = sourceRepository;
    this.meterService = meterService;
  }

  @Override
  public BigDecimal getPreviousReadingValue(Meter meter) {

    try {
      LOG.info("Start getting previous reading value for meter ID: {}", meter.getId());
      List<Reading> readings =
          Beans.get(ReadingRepository.class)
              .all()
              .filter("self.readingMeter = :meterInvoice")
              .bind("meterInvoice", meter)
              .fetch();
      LOG.info("Previous reading value: {}", readings);
      if (readings == null || readings.isEmpty()) {
        LOG.warn("No readings found for meter ID: {}", meter.getId());
        return BigDecimal.ZERO;
      }

      readings.sort(Comparator.comparing(Reading::getReadingDate).reversed());

      return readings.size() > 1 ? readings.get(1).getReading() : BigDecimal.ZERO;
    } catch (Exception e) {
      LOG.error("Error fetching previous reading value for meter ID: {}", meter.getId(), e);
      return BigDecimal.ZERO;
    }
  }

  @Override
  public BigDecimal getCurrentReadingValue(Meter meter) {

    try {
      LOG.info("Start getting current reading value for meter ID: {}", meter.getId());
      List<Reading> readings =
          Beans.get(ReadingManagementRepository.class)
              .all()
              .filter("self.readingMeter = :meter")
              .bind("meter", meter)
              .fetch();
      LOG.info("Current reading value: {}", readings);
      if (readings == null || readings.isEmpty()) {
        LOG.warn("No readings found for meter ID: {}", meter.getId());
        return BigDecimal.ZERO;
      }

      readings.sort(Comparator.comparing(Reading::getReadingDate).reversed());

      return readings.get(0).getReading();
    } catch (Exception e) {
      LOG.error("Error fetching current reading value for meter ID: {}", meter.getId(), e);
      return BigDecimal.ZERO;
    }
  }

  @Override
  public BigDecimal getPreviousReadingValueGenerate(Estate estate) {
    try {
      // Получаем список счетчиков (meters) для данного объекта недвижимости
      List<Meter> meters = Beans.get(MeterManagementRepository.class).findMeterByEstate(estate);
      if (meters == null || meters.isEmpty()) {
        LOG.warn("No meters found for estate: {}", estate);
        return BigDecimal.ZERO;
      }

      // Выполняем запрос для получения второго по величине (предыдущего) показания
      // Сортировка по дате чтения в порядке убывания: самое последнее чтение – первым, а предыдущее
      // – вторым
      TypedQuery<Reading> query =
          JPA.em()
              .createQuery(
                  "SELECT r FROM Reading r WHERE r.readingMeter IN :meters ORDER BY r.readingDate DESC",
                  Reading.class);
      query.setParameter("meters", meters);
      query.setFirstResult(1); // Пропускаем самое последнее чтение (текущее)
      query.setMaxResults(1); // Берем только одно предыдущее чтение

      List<Reading> result = query.getResultList();
      if (result.isEmpty()) {
        LOG.warn("Not enough readings found for estate: {}", estate);
        return BigDecimal.ZERO;
      }
      return result.get(0).getReading();
    } catch (Exception e) {
      LOG.error("Error fetching previous reading value for estate: {}", estate, e);
      return BigDecimal.ZERO;
    }
  }

  @Override
  public BigDecimal getCurrentReadingValueGenerate(Estate estate) {
    try {
      List<Meter> meters = Beans.get(MeterManagementRepository.class).findMeterByEstate(estate);
      if (meters == null || meters.isEmpty()) {
        LOG.warn("No meters found for estate: {}", estate);
        return BigDecimal.ZERO;
      }
      // Получаем самую последнюю запись (сортировка по readingDate DESC)
      Reading currentReading =
          Query.of(Reading.class)
              .filter("self.readingMeter IN :meters")
              .bind("meters", meters)
              .order("-readingDate")
              .fetchOne();
      return currentReading != null ? currentReading.getReading() : BigDecimal.ZERO;
    } catch (Exception e) {
      LOG.error("Error fetching current reading value for estate: {}", estate, e);
      return BigDecimal.ZERO;
    }
  }
}
