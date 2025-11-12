package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.apps.telephony.utils.CommonUtils;
import com.axelor.auth.AuditableRunner;
import com.axelor.auth.db.User;
import com.axelor.auth.db.repo.UserRepository;
import com.axelor.db.JPA;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import org.asteriskjava.manager.event.BridgeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BridgeEventUpdater extends AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(BridgeEventUpdater.class);

  private final BridgeEvent event;
  private final TelephonyCallManagementRepository callRepo;

  public BridgeEventUpdater(BridgeEvent event, TelephonyCallManagementRepository callRepo) {
    this.event = event;
    this.callRepo = callRepo;
  }

  @Override
  public void update() throws Exception {
    String uniqueId1 = CommonUtils.normalizeSourceIdentifier(event.getUniqueId1());
    TelephonyCall call = callRepo.findBySourceIdentifier(uniqueId1);
    Partner telephoneUser =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", event.getCallerId1())
            .fetchOne();
    Partner responsibleUser =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", event.getCallerId2())
            .fetchOne();
    User user = null;
    if (telephoneUser != null && responsibleUser != null) {
      UserRepository userRepo = Beans.get(UserRepository.class);
      user = userRepo.findByName(responsibleUser.getName());
    }

    if (call == null) {
      call = new TelephonyCall();
      call.setSourceIdentifier(uniqueId1);
    }

    call.setTelephoneUser(telephoneUser);
    call.setClientName(telephoneUser != null ? telephoneUser.getName() : "Unknown");
    call.setClientPhone(event.getCallerId1());
    call.setVerified(telephoneUser != null);
    call.setResponsibleUser(responsibleUser);
    call.setUser(user);
    call.setCaller(event.getCallerId1());
    call.setDialedNumber(event.getCallerId2());
    call.setInternalStatus("BridgeEvent");
    //        Beans.get(Callre).saveCallRecording(call, event.getRecordingPath2())
    // Специфичная логика обновления для BridgeEvent
    String bridgeState = event.getBridgeState();
    String bridgeType = event.getBridgeType();

    // Обновляем attrs с состоянием и типом мостика
    if (bridgeState != null) {
      updateAttrs(call, "bridgeState", bridgeState);
    }
    if (bridgeType != null) {
      updateAttrs(call, "bridgeType", bridgeType);
    }

    // Обработка записи звонка, если необходимо
    //        if (event.getRecordingPath2() != null && !event.getRecordingPath2().isEmpty()) {
    //            RecordingAction recordingAction = new RecordingAction(call,
    // event.getRecordingPath2());
    //            recordingAction.execute();
    //        }
    fillDataFromJson(call);
    // Пример интеграции с другими функциональностями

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

    logger.debug("BridgeEventUpdater saved call with sourceId={}", call.getSourceIdentifier());
  }
}
