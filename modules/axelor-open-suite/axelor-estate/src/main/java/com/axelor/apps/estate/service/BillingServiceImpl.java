package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.EstateZone;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.db.repo.EstateZoneRepository;
import com.axelor.apps.estate.rest.BillingTokmokMP;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.google.inject.persist.Transactional;
import java.math.BigDecimal;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class BillingServiceImpl implements BillingService {

  private static final Logger logger = LoggerFactory.getLogger(BillingServiceImpl.class);

  @Inject private BillingTokmokMP billingClient;
  @Inject private EstateZoneRepository zoneRepo;
  @Inject private EstateRepository estateRepo;

  @Override
  @Transactional
  public void syncEstateWithBilling(Estate estate) throws Exception {
    BillingTokmokMP.AddressRequest req = createAddressRequest(estate);
    BillingTokmokMP.BillingDTO dto = billingClient.lookup(req);
    if (dto == null) {
      logger.warn("Нет данных от Водоканала для заявки: {}", estate.getId());
      return;
    }
    EstateZone zone = findOrCreateZone(dto.area());

    Estate originalEstate = estateRepo.find(estate.getId());
    if (originalEstate == null) {
      throw new IllegalStateException("Estate not found: ID " + estate.getId());
    }

    if (isEstateChanged(originalEstate, dto)) {
      logger.info("Данные успешно синхронизированы с Водоканалом.");
    } else {
      logger.info("Данные уже актуальны, синхронизация не требуется.");
    }

    updateEstate(originalEstate, dto, zone);
    estateRepo.save(originalEstate);
  }

  private BillingTokmokMP.AddressRequest createAddressRequest(Estate estate) {
    return new BillingTokmokMP.AddressRequest(
        estate.getEstateDarekStreet().getFullStreet(),
        estate.getEstateNum().toString(),
        estate.getEstateSubNum() != null ? estate.getEstateSubNum().toString() : null);
  }

  private boolean isEstateChanged(Estate estate, BillingTokmokMP.BillingDTO dto) {
    return !Objects.equals(estate.getEstateWaterBalance(), new BigDecimal(dto.balance()))
        || !Objects.equals(estate.getWaterResident(), dto.full_name())
        || !Objects.equals(estate.getWaterAccount(), dto.account_number());
  }

  private void updateEstate(Estate estate, BillingTokmokMP.BillingDTO dto, EstateZone zone) {
    estate.setWaterResident(dto.full_name());
    estate.setWaterAccount(dto.account_number());
    estate.setEstateWaterBalance(new BigDecimal(dto.balance()));
    estate.setEstateDetails(dto.locality());
    estate.setEstateZone(zone);
    estate.setInBillingVodokanal(true);
  }

  private EstateZone findOrCreateZone(String area) {
    EstateZone zone = zoneRepo.all().filter("self.zone = :area").bind("area", area).fetchOne();
    if (zone == null) {
      zone = new EstateZone();
      zone.setZone(area);
      zoneRepo.save(zone);
    }
    return zone;
  }
}
