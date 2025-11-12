package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.base.db.Partner;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Objects;
import org.asteriskjava.manager.event.CdrEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CdrEventUpdater extends AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(CdrEventUpdater.class);

  private final CdrEvent event;
  private final TelephonyCallManagementRepository callRepo;

  public CdrEventUpdater(CdrEvent event, TelephonyCallManagementRepository callRepo) {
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
            .bind("phone", event.getSrc())
            .fetchOne();
    Partner responsibleUser =
        Query.of(Partner.class)
            .filter("self.fixedPhone = :phone OR self.mobilePhone = :phone")
            .bind("phone", event.getDestination())
            .fetchOne();

    User user = null;
    if (telephoneUser != null && responsibleUser != null) {
      UserRepository userRepo = Beans.get(UserRepository.class);
      user = userRepo.findByName(responsibleUser.getName());
    }

    if (call == null) {
      call = new TelephonyCall();
      call.setSourceIdentifier(uniqueId);
    }

    call.setTelephoneUser(telephoneUser);
    call.setClientName(telephoneUser != null ? telephoneUser.getName() : "Unknown");
    call.setClientPhone(event.getSrc());
    call.setResponsibleUser(responsibleUser);
    call.setUser(user);
    call.setCaller(event.getSrc());
    call.setDialedNumber(event.getDestination());
    call.setCallStartTime(parseDateTime(event.getStartTime()));
    call.setCallEndTime(parseDateTime(event.getEndTime()));
    call.setVerified(telephoneUser != null);
    call.setCallDuration(event.getDuration() != null ? event.getDuration() : 0);
    call.setCallLength(event.getBillableSeconds() != null ? event.getBillableSeconds() : 0);
    call.setInternalStatus("CdrEvent");

    // Устанавливаем статус
    CallStatus dispositionValue = getDispositionValue(event.getDisposition());
    if (dispositionValue != null) {
      call.setStatus(Integer.valueOf(dispositionValue.getValue()));
      updateAttrs(call, "disposition", event.getDisposition());

      if (Objects.equals(dispositionValue, CallStatus.ANSWERED)) {
        logger.info("Статус звонка {} установлен как 'Answered'.", call.getSourceIdentifier());
      }
    }

    // Обновляем attrs, если есть AMA Flags или User Field
    if (event.getAmaFlags() != null) {
      updateAttrs(call, "amaFlags", event.getAmaFlags());
    }
    if (event.getUserField() != null) {
      updateAttrs(call, "userField", event.getUserField());
    }

    // Обработка записи звонка
    //        String recordingFile = event.getRecordingFile2(); // Используйте правильный метод
    //        if (recordingFile != null && !recordingFile.isEmpty()) {
    //            RecordingAction recordingAction = new RecordingAction(call, recordingFile);
    //            recordingAction.execute();
    //        }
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

    logger.debug("CdrEventUpdater saved call with sourceId={}", call.getSourceIdentifier());
  }

  private LocalDateTime parseDateTime(String dateStr) {
    if (dateStr == null || dateStr.isEmpty()) return null;
    try {
      DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
      return LocalDateTime.parse(dateStr, formatter);
    } catch (DateTimeParseException e) {
      logger.error("Ошибка парсинга даты и времени: {}", dateStr, e);
      return null;
    }
  }

  private static final Map<String, CallStatus> DISPOSITION_MAP =
      Map.of(
          CdrEvent.DISPOSITION_ANSWERED.toUpperCase(), CallStatus.ANSWERED,
          CdrEvent.DISPOSITION_BUSY.toUpperCase(), CallStatus.BUSY,
          CdrEvent.DISPOSITION_NO_ANSWER.toUpperCase(), CallStatus.NO_ANSWER,
          CdrEvent.DISPOSITION_FAILED.toUpperCase(), CallStatus.FAILED);

  private CallStatus getDispositionValue(String disposition) {
    // Если disposition равен null, Objects.toString вернет пустую строку, и метод get вернет null.
    return DISPOSITION_MAP.get(Objects.toString(disposition, "").toUpperCase());
  }
}
