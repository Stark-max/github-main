package com.axelor.apps.account.job;

import com.axelor.apps.account.service.invoice.generator.CommunalServiceInvoiceGenerator;
import com.axelor.apps.base.job.ThreadedJob;
import com.axelor.apps.estate.db.repo.EstateManagementRepository;
import com.axelor.db.JPA;
import com.google.inject.Inject;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CommunalServiceInvoiceGenerationBatchJob extends ThreadedJob {

  private static final Logger logger =
      LoggerFactory.getLogger(CommunalServiceInvoiceGenerationBatchJob.class);

  @Inject private EstateManagementRepository estateRepo;

  @Inject private CommunalServiceInvoiceGenerator generator;

  @Override
  public void executeInThread(JobExecutionContext context) {
    JPA.runInTransaction(
        () -> {
          estateRepo
              .getEstatesByTariff()
              .forEach(
                  estate -> {
                    try {
                      var estateInvoice = estateRepo.find(estate.getId());
                      generator.generateInvoiceForEstate(estate);
                      logger.info("Generated invoice for estate: {}", estateInvoice);
                    } catch (Exception e) {
                      logger.error("Error generating invoice for estate {}", estate.getId(), e);
                    }
                  });
        });
  }
}
