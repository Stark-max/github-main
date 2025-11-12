package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.telephony.db.CallStatus;
import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.apps.telephony.utils.CommonUtils;
import com.axelor.auth.AuditableRunner;
import com.axelor.db.JPA;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.HangupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HangupEventUpdater extends AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(HangupEventUpdater.class);

  private final HangupEvent event;
  private final TelephonyCallManagementRepository callRepo;

  public HangupEventUpdater(HangupEvent event, TelephonyCallManagementRepository callRepo) {
    this.event = event;
    this.callRepo = callRepo;
  }

  @Override
  public void update() throws Exception {
    String uniqueId = CommonUtils.normalizeSourceIdentifier(event.getUniqueId()); // Normalize
    TelephonyCall call = callRepo.findBySourceIdentifier(uniqueId);

    if (call == null) {
      call = new TelephonyCall();
      call.setSourceIdentifier(uniqueId);
      call.setInternalStatus("HangupEvent");
    } else {
      call.setInternalStatus("HangupEvent");
      CallStatus callStatus = CommonUtils.mapStatus(event);
      if (callStatus != null) {
        call.setStatus(Integer.valueOf(callStatus.getValue()));
      } else {
        // либо задать какое-то значение по умолчанию
        // либо обработать ситуацию, когда статус не найден
        logger.warn("Не удалось определить статус для события HangupEvent");
      }
    }
    fillDataFromJson(call);
    final TelephonyCall finalCall = call;
    JPA.runInTransaction(
        () -> {
          AuditableRunner runner = Beans.get(AuditableRunner.class);
          try {
            runner.run(
                () -> {
                  Beans.get(TelephonyCallManagementRepository.class).save(finalCall);
                  return null;
                });
          } catch (Exception e) {
            throw new RuntimeException(e);
          }
        });

    logger.debug("HangupEventUpdater saved call with sourceId={}", call.getSourceIdentifier());
  }
}
