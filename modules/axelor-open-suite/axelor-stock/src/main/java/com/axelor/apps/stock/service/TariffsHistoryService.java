package com.axelor.apps.stock.service;

import com.axelor.apps.base.db.Product;

public interface TariffsHistoryService {
  public void addNewTariffUpdatesToHistory(Product product);
}
