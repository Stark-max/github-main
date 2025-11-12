package com.axelor.apps.telephony.db.repo;

import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.db.Query;

public class TelephonyCallManagementRepository extends TelephonyCallRepository {

  public TelephonyCallManagementRepository() {
    super();
  }

  public TelephonyCall findBySourceIdentifier(String sourceId) {
    return Query.of(TelephonyCall.class)
        .filter("self.sourceIdentifier = :sid")
        .bind("sid", sourceId)
        .fetchOne();
  }
}
