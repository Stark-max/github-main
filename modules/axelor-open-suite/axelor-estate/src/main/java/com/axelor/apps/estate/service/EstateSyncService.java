package com.axelor.apps.estate.service;

import com.axelor.app.AppSettings;
import com.axelor.apps.estate.db.Estate;
import com.axelor.db.JPA;
import com.axelor.db.Query;
import com.google.common.collect.Lists;
import com.google.inject.Inject;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class EstateSyncService {

  private static final Logger log = LoggerFactory.getLogger(EstateSyncService.class);

  @Inject private BillingService billingService;

  private final int BATCH = AppSettings.get().getInt("sync.batch-size", 400);
  private final int POOL = AppSettings.get().getInt("sync.pool-size", 8);

  public void pullMEData() throws InterruptedException {

    List<Long> ids =
        Query.of(Estate.class).select("id").fetch(0, 0).stream()
            .map(m -> (Long) m.get("id"))
            .toList();
    if (ids.isEmpty()) return;

    ExecutorService pool = Executors.newFixedThreadPool(POOL);

    for (List<Long> slice : Lists.partition(ids, BATCH)) {
      for (Long id : slice) {
        pool.submit(
            () -> {
              try {
                processOne(id);
              } catch (Exception e) {
                throw new RuntimeException(e);
              }
            });
      }
    }
    pool.shutdown();
    pool.awaitTermination(30, TimeUnit.MINUTES);
    log.info("Billing sync finished: {} estates", ids.size());
  }

  @com.google.inject.persist.Transactional
  void processOne(Long id) throws Exception {
    Estate e = JPA.find(Estate.class, id);
    if (e != null) {
      billingService.syncEstateWithBilling(e);
    }
  }
}
