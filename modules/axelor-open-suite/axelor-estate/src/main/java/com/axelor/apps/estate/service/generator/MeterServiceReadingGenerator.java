package com.axelor.apps.estate.service.generator;

import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.apps.estate.db.ReadingSource;
import com.axelor.apps.estate.db.repo.ReadingManagementRepository;
import com.axelor.apps.estate.db.repo.ReadingSourceRepository;
import com.axelor.apps.estate.service.MeterService;
import com.axelor.auth.db.User;
import com.axelor.auth.db.repo.UserRepository;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wslite.json.JSONArray;
import wslite.json.JSONException;
import wslite.json.JSONObject;

public class MeterServiceReadingGenerator {
  private static final Logger LOG = LoggerFactory.getLogger(MeterServiceReadingGenerator.class);

  protected MeterService meterService;
  protected ReadingManagementRepository readingRepository;
  protected ReadingSourceRepository readingSourceRepository;
  protected UserRepository userRepository;

  @Inject
  public MeterServiceReadingGenerator(
      MeterService meterService,
      ReadingManagementRepository readingRepository,
      ReadingSourceRepository readingSourceRepository,
      UserRepository userRepository) {
    this.meterService = meterService;
    this.readingRepository = readingRepository;
    this.readingSourceRepository = readingSourceRepository;
    this.userRepository = userRepository;
  }

  @Transactional(rollbackOn = {Exception.class})
  public void generateReadingForMeter(List<Meter> meters) {
    List<Reading> readingsToSave = new ArrayList<>();

    for (Meter estateMeter : meters) {
      try {
        JSONArray jsonArray = meterService.checkMeter(estateMeter);
        if (jsonArray == null) {
          LOG.warn("No data returned for meter: {}", estateMeter.getMeterName());
          continue;
        }
        processMeterData(jsonArray, estateMeter, readingsToSave);
      } catch (IOException e) {
        LOG.error("Error fetching meter data for meter: {}", estateMeter.getMeterName(), e);
      }
    }

    if (!readingsToSave.isEmpty()) {
      readingsToSave.forEach(readingRepository::save);
    }
  }

  @Transactional(rollbackOn = {Exception.class})
  private void processMeterData(
      JSONArray jsonArray, Meter estateMeter, List<Reading> readingsToSave) {
    for (int i = 0; i < jsonArray.length(); i++) {
      JSONObject jsonObject = jsonArray.optJSONObject(i);
      if (jsonObject != null) {
        try {
          BigDecimal meterValue = BigDecimal.valueOf(jsonObject.getDouble("value"));
          ReadingSource emailSource = readingSourceRepository.findByName("Telegram bot.");
          User admin = userRepository.findByName("Admin");
          LOG.info("Source: {}", emailSource);

          Reading reading = createNewReading(estateMeter, meterValue, emailSource, admin);
          readingsToSave.add(reading);
        } catch (JSONException e) {
          LOG.error("Error parsing JSON object: {}", jsonObject, e);
        }
      } else {
        LOG.warn("Invalid JSON object at index {}", i);
      }
    }
  }

  private Reading createNewReading(
      Meter meterId, BigDecimal readingValue, ReadingSource readingSourceId, User admin) {
    LOG.info("Merged meter: {}", meterId);
    Reading newReading = new Reading();
    newReading.setReading(readingValue);
    newReading.setReadingCreatedBy(admin);
    newReading.setReadingCreatedtime(LocalDateTime.now());
    newReading.setReadingDate(LocalDateTime.now());
    newReading.setReadingMeter(meterId);
    newReading.setReadingSource(readingSourceId);
    return newReading;
  }
}
