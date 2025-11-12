package com.axelor.csv.script;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.SequenceRepository;
import com.axelor.apps.base.service.PartnerService;
import com.axelor.apps.base.service.administration.SequenceService;
import com.axelor.inject.Beans;
import java.util.Map;

public class ImportCustomer {

  public Object afterBind(Object bean, Map<String, Object> values) throws AxelorException {

    assert bean instanceof Partner;
    Partner partner = (Partner) bean;

    PartnerService ps = Beans.get(PartnerService.class);
    SequenceService sq = Beans.get(SequenceService.class);

    Partner duplicate =
        ps.findDuplicateByName(
            partner.getName(), // фамилия
            partner.getFirstName(), // имя
            partner.getSimpleFullName() // simpleFullName, заполняется Axelor-ом
            );

    if (duplicate == null) {

      duplicate =
          ps.findArchiveDuplicateByName(
              partner.getName(), partner.getFirstName(), partner.getSimpleFullName());
    }

    if (duplicate != null) {

      return null;
    }

    partner.setPartnerSeq(
        sq.getSequenceNumber(SequenceRepository.PARTNER, Partner.class, "partnerSeq", partner));
    ps.setPartnerFullName(partner);

    return partner;
  }
}
