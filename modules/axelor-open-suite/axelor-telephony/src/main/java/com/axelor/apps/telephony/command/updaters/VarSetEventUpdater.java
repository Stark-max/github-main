package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.apps.telephony.utils.CommonUtils;
import com.axelor.auth.AuditableRunner;
import com.axelor.db.JPA;
import com.axelor.inject.Beans;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.asteriskjava.manager.event.VarSetEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VarSetEventUpdater extends AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(VarSetEventUpdater.class);
  private static final ObjectMapper objectMapper = new ObjectMapper();

  private final VarSetEvent event;
  private final TelephonyCallManagementRepository callRepo;

  public VarSetEventUpdater(VarSetEvent event, TelephonyCallManagementRepository callRepo) {
    this.event = event;
    this.callRepo = callRepo;
  }

  @Override
  public void update() throws Exception {
    String uniqueId = CommonUtils.normalizeSourceIdentifier(event.getUniqueId());
    TelephonyCall call = callRepo.findBySourceIdentifier(uniqueId);

    if (call == null) {
      call = new TelephonyCall();
      call.setSourceIdentifier(uniqueId);
      call.setInternalStatus("VarSetEvent");
    } else {
      call.setInternalStatus("VarSetEvent");
    }

    // Если var=source, сохраним в callSource
    if ("source".equalsIgnoreCase(event.getVariable())) {
      call.setCallSource(event.getValue());
    }

    // Вместо того, чтобы перезаписывать call.setAttrs(...),
    // используем метод updateAttrs(...) из AbstractEventUpdater
    // чтобы сохранить *все* значения в JSON-объекте 'attrs'.
    updateAttrs(call, event.getVariable(), event.getValue());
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

    logger.debug("VarSetEventUpdater saved call with sourceId={}", call.getSourceIdentifier());
  }
}
