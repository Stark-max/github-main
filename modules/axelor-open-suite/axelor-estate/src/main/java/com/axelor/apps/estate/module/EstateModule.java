package com.axelor.apps.estate.module;

import com.axelor.app.AxelorModule;
import com.axelor.apps.estate.db.repo.*;
import com.axelor.apps.estate.job.EstateMunicipalEnterpriseJob;
import com.axelor.apps.estate.job.MeterAutoReadingJob;
import com.axelor.apps.estate.service.*;
import com.axelor.apps.estate.service.generator.MeterServiceReadingGenerator;
import com.axelor.apps.estate.util.PdfResourceCache;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.inject.Provides;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import javax.inject.Named;
import javax.inject.Singleton;

public class EstateModule extends AxelorModule {

  @Override
  protected void configure() {
    bind(MeterServiceReadingGenerator.class);
    bind(MeterAutoReadingJob.class);
    bind(EstateMunicipalEnterpriseJob.class);
    bind(EstateRepository.class).to(EstateManagementRepository.class);
    bind(MeterRepository.class).to(MeterManagementRepository.class);
    bind(ReadingRepository.class).to(ReadingManagementRepository.class);
    bind(EstateService.class).to(EstateServiceImpl.class);
    bind(MeterService.class).to(MeterServiceImpl.class);
    bind(ReadingService.class).to(ReadingServiceImpl.class);
    bind(ApiService.class).to(ApiServiceImpl.class);
    bind(DarekService.class).to(DarekServiceImpl.class);
    bind(BillingService.class).to(BillingServiceImpl.class);
    bind(ImportEstateHelper.class).to(ImportEstateHelperImpl.class);
    bind(UnifiedReceiptService.class).to(UnifiedReceiptServiceImpl.class);
    bind(UnifiedReceiptPdfService.class).to(UnifiedReceiptPdfServiceImpl.class);
    bind(DarekLocalityService.class).to(DarekLocalityServiceImpl.class);
    bind(DarekStreetService.class).to(DarekStreetServiceImpl.class);
    bind(PdfResourceCache.class);
    bind(MegaComQrService.class).to(MegaComQrServiceImpl.class);
  }

  @Provides
  @Singleton
  @Named("pdfGeneratorExecutor") // Имя, чтобы избежать конфликтов с другими ExecutorService
  public ExecutorService providePdfGeneratorExecutor() {
    // Оптимальное количество потоков = количество доступных ядер процессора
    int coreCount = Runtime.getRuntime().availableProcessors();

    // Используем ThreadFactoryBuilder для именования потоков (удобно для отладки)
    ThreadFactory threadFactory =
        new ThreadFactoryBuilder()
            .setNameFormat("pdf-generator-pool-%d")
            .setDaemon(true) // Потоки не будут мешать приложению завершиться
            .build();

    return Executors.newFixedThreadPool(coreCount, threadFactory);
  }
}
