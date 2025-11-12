package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.DarekLocality;
import com.axelor.db.Query;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DarekLocalityManagementRepository extends BaseManagementRepository<DarekLocality> {

  private static final Logger logger =
      LoggerFactory.getLogger(DarekLocalityManagementRepository.class);

  public DarekLocalityManagementRepository() {
    super(DarekLocality.class);
  }

  public void saveAll(List<DarekLocality> entities) {
    saveAllInBatches(entities);
  }

  public static DarekLocality findLocality(Map<String, Object> values) {

    values.forEach((key, value) -> logger.info("Entry Key: '{}' = '{}'", key, value));

    String nameKg = null;

    // Ищем первое непустое строковое значение из всех доступных полей в values
    for (Object value : values.values()) {
      if (value instanceof String && !((String) value).trim().isEmpty()) {
        nameKg = ((String) value).trim();
        break;
      }
    }

    if (nameKg == null) {
      logger.warn(
          "No suitable non-empty value found in provided values. Entity won't be searched in DB.");
      return null;
    }

    logger.info("Searching Locality by nameKg: {}", nameKg);

    DarekLocality existingLocality =
        Query.of(DarekLocality.class)
            .filter("self.nameKg = :nameKg")
            .bind("nameKg", nameKg)
            .fetchOne();

    if (existingLocality == null) {
      logger.info("No locality found for nameKg: {}", nameKg);
    } else {
      logger.info("Locality found: {}", existingLocality);
    }

    return existingLocality;
  }
}
