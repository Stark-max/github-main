package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.DarekStreet;
import com.axelor.db.Query;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DarekStreetManagementRepository extends BaseManagementRepository<DarekStreet> {

  private static final Logger logger =
      LoggerFactory.getLogger(DarekStreetManagementRepository.class);

  public DarekStreetManagementRepository() {
    super(DarekStreet.class);
  }

  public void saveAll(List<DarekStreet> entities) {
    saveAllInBatches(entities);
  }

  public static DarekStreet findStreet(Map<String, Object> values) {

    values.forEach((key, value) -> logger.info("Entry Key: '{}' = '{}'", key, value));

    String nameKg = (String) values.get("cell2");
    logger.info("findStreet: cell2(nameKg) = {}", nameKg);

    if (nameKg == null || nameKg.trim().isEmpty()) {
      logger.warn("NameKg is null or empty. Street won't be searched in DB.");
      return null;
    }

    DarekStreet existingStreet =
        Query.of(DarekStreet.class)
            .filter("self.nameKg = :nameKg")
            .bind("nameKg", nameKg)
            .fetchOne();

    logger.info("Street found: {}", existingStreet);

    return existingStreet;
  }
}
