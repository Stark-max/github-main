package com.axelor.apps.estate.db.repo;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.persistence.PersistenceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EstateManagementRepository extends EstateRepository {

  private static final Logger logger = LoggerFactory.getLogger(EstateManagementRepository.class);

  @Override
  public Estate save(Estate estate) {
    try {

      if (estate.getEstateAccount() == null) {
        estate.setEstateAccount(Beans.get(EstateService.class).generateUtilityAccountNumber());
      }
      return super.save(estate);
    } catch (Exception e) {
      throw new PersistenceException(e.getMessage(), e);
    }
  }

  public List<Estate> getEstatesByTariff() {
    return Query.of(Estate.class).filter("self.tariff.tariffStatus = 'Active'").fetch();
  }

  public static Estate findByEstate(Map<String, Object> values) {

    values.forEach((key, value) -> logger.info("Entry Key: '{}' = '{}'", key, value));

    String account = (String) values.get("cell1");
    if (account == null || account.trim().isEmpty()) {
      logger.warn(
          "No suitable non-empty value found for estateNum. Entity won't be searched in DB.");
      return null;
    }

    account = account.trim();
    logger.info("Searching Estate by estateNum: {}", account);

    Estate estate =
        Query.of(Estate.class)
            .filter("self.estateAccount = :account")
            .bind("account", account)
            .fetchOne();

    if (estate == null) {
      logger.info("No Estate found for estateNum: {}", account);
    } else {
      logger.info("Estate found: {}", estate);
    }

    return estate;
  }

  public static Estate findEstateByAddress(Map<String, Object> csvData) {
    String streetFull = (String) csvData.get("cell1");
    String houseNumberStr = (String) csvData.get("cell2");
    String apartmentNumberStr = (String) csvData.get("cell3");

    if (streetFull == null
        || streetFull.trim().isEmpty()
        || houseNumberStr == null
        || houseNumberStr.trim().isEmpty()) {
      return null;
    }
    Query<Estate> query =
        Query.of(Estate.class)
            .filter("self.estateDarekStreet.fullStreet = :streetFull")
            .bind("streetFull", streetFull)
            .filter("self.estateNum = :houseNumber")
            .bind("houseNumber", Integer.valueOf(houseNumberStr));

    if (apartmentNumberStr != null && !apartmentNumberStr.trim().isEmpty()) {
      query
          .filter("self.estateSubNum = :apartmentNumber")
          .bind("apartmentNumber", Integer.valueOf(apartmentNumberStr));
    }

    Estate estate = query.fetchOne();
    return estate;
  }

  public Optional<Estate> findByFullStreetOrNameRu(String fullStreet, String nameRu) {
    return Optional.ofNullable(
        Query.of(Estate.class)
            .filter("self.fullStreet = :street OR self.nameRu = :name")
            .bind("street", fullStreet)
            .bind("name", nameRu)
            .fetchOne());
  }
}
