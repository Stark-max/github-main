package com.axelor.apps.stock.service;

import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.db.TariffsHistory;
import com.axelor.apps.base.db.repo.TariffsHistoryRepository;
import com.axelor.inject.Beans;
import com.google.inject.persist.Transactional;
import java.time.LocalDateTime;

public class TariffsHistoryServiceImpl implements TariffsHistoryService {

  @Override
  @Transactional
  public void addNewTariffUpdatesToHistory(Product product) {

    TariffsHistoryRepository oldTariffsHistoryRepo = Beans.get(TariffsHistoryRepository.class);
    TariffsHistory oldTariffsHistory =
        oldTariffsHistoryRepo
            .all()
            .filter("self.title = ?1", product.getName())
            .order("-id")
            .fetchOne();

    if (oldTariffsHistory != null) {

      if (product.getTariffStatus().equals("Active")) {
        oldTariffsHistory.setTariffStatus("Cancelled");
      }

      oldTariffsHistory.setApplicationEndDateTime(product.getStartDateTime());
      oldTariffsHistory.setChangedOn(LocalDateTime.now());
      oldTariffsHistoryRepo.save(oldTariffsHistory);
    }

    TariffsHistory tariffsHistory = new TariffsHistory();
    TariffsHistoryRepository tariffsHistoryRepo = Beans.get(TariffsHistoryRepository.class);

    tariffsHistory.setTariffId(product.getId());
    tariffsHistory.setTitle(product.getName());
    tariffsHistory.setSalePrice(product.getSalePrice());
    tariffsHistory.setTariffStatus(product.getTariffStatus());
    tariffsHistory.setApplicationBeginDateTime(product.getStartDateTime());
    tariffsHistory.setApplicationEndDateTime(product.getEndDateTime());

    tariffsHistoryRepo.save(tariffsHistory);
  }
}
