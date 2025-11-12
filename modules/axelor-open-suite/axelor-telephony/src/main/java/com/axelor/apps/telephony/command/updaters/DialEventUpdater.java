package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.PartnerRepository;
import com.axelor.apps.telephony.db.CallStatus;
import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.apps.telephony.utils.CommonUtils;
import com.axelor.auth.AuditableRunner;
import com.axelor.auth.db.User;
import com.axelor.auth.db.repo.UserRepository;
import com.axelor.db.JPA;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.util.Map;
import java.util.Objects;
import org.asteriskjava.manager.event.DialBeginEvent;
import org.asteriskjava.manager.event.DialEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DialEventUpdater extends AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(DialEventUpdater.class);

  private final DialEvent event;
  private final TelephonyCallManagementRepository callRepo;

  public DialEventUpdater(DialEvent event, TelephonyCallManagementRepository callRepo) {
    this.event = event;
    this.callRepo = callRepo;
  }

  public DialEventUpdater(DialBeginEvent event, TelephonyCallManagementRepository callRepo) {
    this.event = event;
    this.callRepo = callRepo;
  }

  @Override
  public void update() throws Exception {
    String uniqueId = CommonUtils.normalizeSourceIdentifier(event.getUniqueId());
    TelephonyCall call = callRepo.findBySourceIdentifier(uniqueId);
    Partner telephoneUser =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", event.getCallerIdNum())
            .fetchOne();
    Partner responsibleUser =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", event.getDialString())
            .fetchOne();

    User user = null;
    if (telephoneUser != null) {
      UserRepository userRepo = Beans.get(UserRepository.class);
      user = userRepo.findByName(telephoneUser.getName());
    }

    if (call == null) {
      call = new TelephonyCall();
      call.setSourceIdentifier(uniqueId);
    }

    call.setTelephoneUser(telephoneUser);
    call.setClientName(telephoneUser != null ? telephoneUser.getName() : "Unknown");
    call.setClientPhone(event.getCallerIdNum());
    call.setResponsibleUser(responsibleUser);
    call.setVerified(telephoneUser != null);
    call.setUser(user);
    call.setCaller(event.getCallerIdNum());
    call.setDialedNumber(event.getDialString());
    call.setInternalStatus("DialEvent");
    //        call.setCallType(CommonUtils.mapCallType(event.getCallerIdNum(),
    // event.getDialString()));
    call.setClientType(determineClientType(event.getCallerIdNum()));
    call.setResponsibleUser(findResponsibleUser(user));
    //        call.setStatus(Integer.valueOf(CommonUtils.mapStatus(event).getValue()));

    CallStatus dispositionValue = getExtenValue(event.getDestExten());
    if (dispositionValue != null) {
      call.setStatus(Integer.valueOf(dispositionValue.getValue()));
      logger.info("Статус звонка {} установлен как 'Answered'.", call.getSourceIdentifier());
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
    logger.debug("DialEventUpdater saved call with sourceId={}", call.getSourceIdentifier());
  }

  private String determineClientType(String phoneNumber) {
    Partner partner =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", phoneNumber)
            .fetchOne();
    return partner != null ? "Contact" : "Contra gent";
  }

  private Partner findResponsibleUser(User user) {
    if (user != null) {
      PartnerRepository partnerRepo = Beans.get(PartnerRepository.class);
      return partnerRepo.findByName(user.getName());
    }
    return null;
  }

  private static final Map<String, CallStatus> DISPOSITION_MAP =
      Map.of(
          DialEvent.DIALSTATUS_ANSWER.toUpperCase(), CallStatus.ANSWERED,
          DialEvent.DIALSTATUS_BUSY.toUpperCase(), CallStatus.BUSY,
          DialEvent.DIALSTATUS_INVALIDARGS.toUpperCase(), CallStatus.NO_ANSWER,
          DialEvent.DIALSTATUS_NOANSWER.toUpperCase(), CallStatus.FAILED);

  private CallStatus getExtenValue(String disposition) {
    // Если disposition равен null, Objects.toString вернет пустую строку, и метод get вернет null.
    return DISPOSITION_MAP.get(Objects.toString(disposition, "").toUpperCase());
  }
}
