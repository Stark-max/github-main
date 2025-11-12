package com.axelor.apps.stock.web;

import com.axelor.apps.base.db.Product;
import com.axelor.apps.stock.service.TariffsHistoryService;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;

public class TariffsHistoryController {

  public void addNewTariffUpdatesToHistory(ActionRequest request, ActionResponse response) {
    Product newTariffUpdate = request.getContext().asType(Product.class);
    Beans.get(TariffsHistoryService.class).addNewTariffUpdatesToHistory(newTariffUpdate);
  }
}
