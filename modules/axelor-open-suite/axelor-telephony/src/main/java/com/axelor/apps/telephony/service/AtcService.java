package com.axelor.apps.telephony.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.crm.db.Event;
import com.axelor.apps.crm.db.Lead;
import com.axelor.team.db.Team;
import com.google.inject.persist.Transactional;

import javax.ws.rs.core.Response;
import java.util.Map;

public interface AtcService {
    @Transactional(rollbackOn = Exception.class)
    Map<String, Object> intakeLead(Map<String, Object> data);

    @Transactional(rollbackOn = Exception.class)
    Response sendProvision(Long leadId, String phoneRaw, String emailRaw, String templateId);

    Lead findLead(String emailCanon, String phoneE164);

    Partner findPartner(String emailCanon, String phoneE164);

    Lead findLeadByIdEmailPhone(Long id, String emailCanon, String phoneE164);

    void ensureDomain(Lead lead, String companyName, boolean overwrite);

    Event createLeadTask(Lead lead, String enterpriseName);

    Team getDefaultTeam();

    String writeJson(Object o);
}
