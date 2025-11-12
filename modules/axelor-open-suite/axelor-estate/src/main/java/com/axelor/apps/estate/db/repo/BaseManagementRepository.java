package com.axelor.apps.estate.db.repo;

import com.axelor.db.JpaRepository;
import com.axelor.db.Model;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class BaseManagementRepository<T extends Model> extends JpaRepository<T> {

  private static final Logger logger = LoggerFactory.getLogger(BaseManagementRepository.class);
  private static final int BATCH_SIZE = 50;
  private static final ExecutorService executorService = Executors.newFixedThreadPool(4);

  protected BaseManagementRepository(Class<T> modelClass) {
    super(modelClass);
  }

  public void saveAllInBatches(List<T> entities) {

    logger.info("Saving entities size {}", entities.size());
    for (int i = 0; i < entities.size(); i += BATCH_SIZE) {
      int end = Math.min(i + BATCH_SIZE, entities.size());
      List<T> batch = entities.subList(i, end);
      batch.forEach(this::save);
      flush();
      logger.info("Saved batch of size {}", batch.size());
    }
  }

  public void shutdown() {
    executorService.shutdown();
    try {
      if (!executorService.awaitTermination(60, TimeUnit.SECONDS)) {
        executorService.shutdownNow();
      }
    } catch (InterruptedException ex) {
      executorService.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }
}
