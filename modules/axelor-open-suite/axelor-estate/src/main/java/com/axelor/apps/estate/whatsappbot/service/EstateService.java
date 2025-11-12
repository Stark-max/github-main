package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;

public interface EstateService {

    Estate findByAccountGarbage(String account);
    Estate findByAccountWater(String account);
    Estate findByAccountHeat(String account);
    UnifiedReceipt findByEstateAccount(String account);
}
