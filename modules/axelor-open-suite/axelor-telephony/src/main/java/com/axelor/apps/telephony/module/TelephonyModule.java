package com.axelor.apps.telephony.module;

import com.axelor.app.AxelorModule;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.apps.telephony.db.repo.TelephonyCallRepository;
import com.axelor.apps.telephony.service.AtcService;
import com.axelor.apps.telephony.service.AtcServiceImpl;
import com.axelor.apps.telephony.web.StartupListener;
import com.google.inject.Singleton;

public class TelephonyModule extends AxelorModule {
  @Override
  protected void configure() {
    bind(TelephonyCallRepository.class)
        .to(TelephonyCallManagementRepository.class)
        .in(Singleton.class);
    bind(StartupListener.class).asEagerSingleton();
    bind(AtcService.class).to(AtcServiceImpl.class);
  }
}
