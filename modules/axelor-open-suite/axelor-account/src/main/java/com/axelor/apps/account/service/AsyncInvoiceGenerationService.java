// package com.axelor.apps.account.service;
//
// import com.axelor.apps.estate.db.UnifiedReceipt;
// import com.axelor.apps.estate.service.InvoiceGenerationService;
// import com.google.inject.Inject;
// import org.slf4j.Logger;
// import org.slf4j.LoggerFactory;
//
// import java.time.LocalDate;
// import java.util.concurrent.ExecutorService;
// import java.util.concurrent.Executors;
//
// public class AsyncInvoiceGenerationService implements InvoiceGenerationService {
//    private Logger log = LoggerFactory.getLogger(getClass());
//
//    @Inject
//    private InvoiceGenerationServiceImpl syncImplementation;
//
//    // Создаем пул из одного потока для выполнения фоновых задач.
//    // Это гарантирует, что задачи будут выполняться последовательно, одна за другой,
//    // что хорошо для избежания перегрузки БД.
//    private final ExecutorService executor = Executors.newSingleThreadExecutor();
//
//    @Override
//    public void createInvoiceForReceipt(UnifiedReceipt receipt) {
//        log.info("Asynchronously submitting single invoice creation for receipt ID: {}",
// receipt.getId());
//
//        executor.submit(() -> {
//            try {
//                syncImplementation.createInvoiceForReceipt(receipt);
//            } catch (Exception e) {
//                log.error("Error during async execution of createInvoiceForReceipt for ID {}",
// receipt.getId(), e);
//            }
//        });
//    }
//
//    @Override
//    public void createInvoicesForPeriod(LocalDate periodDate) {
//        log.info("Asynchronously submitting batch invoice creation for period: {}", periodDate);
//
//        executor.submit(() -> {
//            try {
//                syncImplementation.createInvoicesForPeriod(periodDate);
//            } catch (Exception e) {
//                log.error("Error during async execution of createInvoicesForPeriod for date {}",
// periodDate, e);
//            }
//        });
//    }
// }
