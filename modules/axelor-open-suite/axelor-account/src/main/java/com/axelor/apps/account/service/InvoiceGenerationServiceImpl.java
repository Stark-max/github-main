package com.axelor.apps.account.service;

import com.axelor.apps.account.db.*;
import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.service.invoice.InvoiceService;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Company;
import com.axelor.apps.base.db.Partner;
import com.axelor.apps.base.db.repo.CompanyRepository;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.db.UnifiedReceiptBlock;
import com.axelor.apps.estate.service.InvoiceGenerationService;
import com.axelor.db.JPA;
import com.google.inject.Inject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InvoiceGenerationServiceImpl implements InvoiceGenerationService {

  private final Logger log = LoggerFactory.getLogger(getClass());

  @Inject private InvoiceRepository invoiceRepo;
  @Inject private CompanyRepository companyRepository;
  @Inject private InvoiceService invoiceService;

  public void createInvoiceForReceipt(UnifiedReceipt receipt) {
    if (receipt == null
        || receipt.getTotalAmount() == null
        || receipt.getTotalAmount().signum() <= 0) {
      log.warn(
          "[INVOICE GEN] Skipping invoice creation. Receipt is null, has no amount, or amount is not positive.");
      return;
    }

    log.info("[INVOICE GEN] Processing receipt ID: {}", receipt.getId());

    if (invoiceRepo
            .all()
            .filter("self.externalReference = :externalReference")
            .bind("externalReference", receipt.getNumberReceipt())
            .fetchOne()
        != null) {
      log.warn(
          "[INVOICE GEN] Invoice for receipt number '{}' already exists. Skipping.",
          receipt.getNumberReceipt());
      return;
    }

    Partner customer = receipt.getEstate().getEstateSubscriber();
    Estate estate = receipt.getEstate();
    Company company = companyRepository.all().fetchOne();

    if (customer == null) {
      log.error(
          "[INVOICE GEN] Subscriber (Partner) is not set for estate ID: {}. Skipping.",
          estate.getId());
      return;
    }

    try {
      Invoice invoice = new Invoice();
      invoice.setPartner(customer);
      invoice.setCompany(company);
      invoice.setEstateId(receipt.getEstate());
      invoice.setOperationTypeSelect(
          InvoiceRepository.OPERATION_TYPE_CLIENT_SALE); // Используем константу
      invoice.setStatusSelect(InvoiceRepository.STATUS_DRAFT);
      invoice.setInvoiceDate(LocalDate.now());
      invoice.setCurrency(company.getCurrency());

      // 2. Создаем строку счета (InvoiceLine)
      InvoiceLine line = new InvoiceLine();
      line.setDescription("Счет за коммунальные услуги за " + receipt.getPeriod());
      line.setQty(BigDecimal.ONE);
      line.setPrice(receipt.getTotalAmount()); // Устанавливаем цену без налога

      // Добавляем строку в список (но пока не в сам invoice)
      invoice.addInvoiceLineListItem(line);

      // 3. Используем стандартный сервис для вычисления всех полей
      // Этот метод, скорее всего, внутри себя вызовет computeQtyForLine,
      // computeWithMultipleTaxesForLine и т.д.
      // Он заполнит все суммы (exTaxTotal, inTaxTotal) и в заголовке, и в строках.
      invoice = invoiceService.compute(invoice);

      // 4. Устанавливаем наши кастомные поля и ссылки ПОСЛЕ стандартных вычислений
      invoice.setExternalReference(receipt.getNumberReceipt());
      invoice.setInternalReference("From Receipt ID: " + receipt.getId());
      invoice.setDebts(receipt.getTotalDebt());
      invoice.setPenalties(receipt.getTotalPenalty());

      // 5. Вызываем дополнительные сервисы для обновления балансов, как в эталоне
      invoice = invoiceService.computeWithDebtsPenaltiesOverpayment(invoice);
      invoice = invoiceService.updateBalanceAfterInvoice(invoice);

      // 6. Сохраняем готовый и полностью рассчитанный счет
      try {
        // Используем JPA.save, как в эталоне, а не invoiceRepo.save
        invoice = JPA.save(invoice);
        log.info(
            "[INVOICE GEN] Successfully created and saved Invoice ID: {} for receipt ID: {}.",
            invoice.getId(),
            receipt.getId());
      } catch (Exception e) {
        log.error(
            "CRITICAL ERROR during JPA.save() for receipt ID {}. Exception: {}",
            receipt.getId(),
            e.getMessage(),
            e);
        log.error("Invoice object state before crash: {}", invoice.toString());
        throw e;
      }
      log.info(
          "[INVOICE GEN] Successfully created Invoice ID: {} for receipt ID: {}.",
          invoice.getId(),
          receipt.getId());

    } catch (AxelorException e) {
      log.error(
          "[INVOICE GEN] AxelorException while creating invoice for receipt ID {}: {}",
          receipt.getId(),
          e.getMessage(),
          e);
      return; // Прерываем выполнение, если возникла ошибка
    } catch (Exception e) {
      log.error(
          "[INVOICE GEN] Unexpected error while creating invoice for receipt ID {}: {}",
          receipt.getId(),
          e.getMessage(),
          e);
      return; // Прерываем выполнение, если возникла ошибка
    }
  }

  @Override
  public void createInvoicesForPeriod(LocalDate periodDate) {
    log.info("[INVOICE GEN] Starting invoice generation for period {}", periodDate);

    // Шаг 1: Получаем только ID блоков для обработки
    String jpql =
        """
        SELECT b.id FROM UnifiedReceiptBlock b
        JOIN b.receipt r
        WHERE r.periodDate = :periodDate AND b.totalAmount > 0
        """;

    List<Long> blockIdsToProcess =
        JPA.em()
            .createQuery(jpql, Long.class)
            .setParameter("periodDate", periodDate)
            .getResultList();

    log.info(
        "[INVOICE GEN] Found {} receipt blocks to process into invoices.",
        blockIdsToProcess.size());

    for (Long blockId : blockIdsToProcess) {
      try {
        JPA.runInTransaction(
            () -> {
              try {
                String fetchQuery =
                    """
                        SELECT b FROM UnifiedReceiptBlock b
                        JOIN FETCH b.receipt r
                        JOIN FETCH r.estate e
                        JOIN FETCH b.supplier s
                        WHERE b.id = :blockId
                        """;

                UnifiedReceiptBlock block =
                    JPA.em()
                        .createQuery(fetchQuery, UnifiedReceiptBlock.class)
                        .setParameter("blockId", blockId)
                        .getSingleResult();

                createInvoiceForBlock(block);

              } catch (AxelorException e) {
                log.error(
                    "[INVOICE GEN] AxelorException while creating invoice for block ID {}: {}",
                    blockId,
                    e.getMessage(),
                    e);
              } catch (Exception e) {
                log.error(
                    "[INVOICE GEN] Unexpected error while creating invoice for block ID {}: {}",
                    blockId,
                    e.getMessage(),
                    e);
              }
            });
      } catch (Exception e) {
        log.error(
            "[INVOICE GEN] Failed to create invoice for receipt block ID: {}. Error: {}",
            blockId,
            e.getMessage(),
            e);
      }
    }

    log.info("[INVOICE GEN] Finished invoice generation for period {}", periodDate);
  }

  private void createInvoiceForBlock(UnifiedReceiptBlock block) throws AxelorException {
    String externalRef = block.getId().toString();

    Invoice existingInvoice =
        invoiceRepo
            .all()
            .filter("self.externalReference = :externalReference")
            .bind("externalReference", externalRef)
            .fetchOne();

    if (existingInvoice != null) {
      log.warn(
          "[INVOICE GEN] Invoice for receipt block '{}' already exists. Skipping.", externalRef);
      return;
    }

    Partner customer = block.getReceipt().getEstate().getEstateSubscriber();
    Company company = companyRepository.all().fetchOne();
    Partner supplier = block.getSupplier();

    Invoice invoice = new Invoice();
    invoice.setPartner(customer);
    invoice.setCompany(company);
    invoice.setEstateId(block.getReceipt().getEstate());
    invoice.setOperationTypeSelect(InvoiceRepository.OPERATION_TYPE_CLIENT_SALE);
    invoice.setStatusSelect(InvoiceRepository.STATUS_DRAFT);
    invoice.setInvoiceDate(block.getBlockDate() == null ? LocalDate.now() : block.getBlockDate());
    invoice.setCurrency(company.getCurrency());

    InvoiceLine line = new InvoiceLine();
    line.setDescription(
        "Коммунальная услуга: " + supplier.getName() + " за " + block.getReceipt().getPeriod());
    line.setQty(BigDecimal.ONE);
    line.setPrice(block.getTotalAmount());
    line.setExTaxTotal(block.getTotalAmount());

    invoice.addInvoiceLineListItem(line);

    invoice = invoiceService.compute(invoice);

    invoice.setExternalReference(externalRef);
    invoice.setInternalReference(
        String.format(
            "From Receipt ID: %d, Block ID: %d", block.getReceipt().getId(), block.getId()));

    invoice.setDebts(block.getTotalDebt());
    invoice.setPenalties(block.getPenalty());
    invoice.setOverpayment(block.getOverpayment());

    //         invoice = invoiceService.computeWithDebtsPenaltiesOverpayment(invoice);
    //         invoice = invoiceService.updateBalanceAfterInvoice(invoice);

    try {
      invoice = JPA.save(invoice);
      log.info(
          "[INVOICE GEN] Successfully created Invoice ID: {} for Block ID: {}.",
          invoice.getId(),
          block.getId());
    } catch (Exception e) {
      log.error("CRITICAL ERROR during JPA.save() for block ID {}.", block.getId(), e);
      log.error("Invoice object state before crash: {}", invoice.toString());
      throw e;
    }
  }

  private static final ExecutorService asyncExecutor =
      Executors.newFixedThreadPool(
          2,
          r -> {
            Thread t = new Thread(r, "InvoiceGeneration-" + System.currentTimeMillis());
            t.setDaemon(true);
            return t;
          });

  private ExecutorService getAsyncExecutor() {
    return asyncExecutor;
  }

  public CompletableFuture<Void> createInvoicesForPeriodAsync(LocalDate periodDate) {
    return CompletableFuture.runAsync(
        () -> {
          try {
            log.info(
                "[ASYNC INVOICE GEN] Starting background invoice generation for period {}",
                periodDate);
            createInvoicesForPeriod(periodDate);
            log.info(
                "[ASYNC INVOICE GEN] Background invoice generation completed successfully for period {}",
                periodDate);
          } catch (Exception e) {
            log.error(
                "[ASYNC INVOICE GEN] Background invoice generation failed for period {}: {}",
                periodDate,
                e.getMessage(),
                e);
            // Можно добавить уведомление администратора или запись в таблицу ошибок
          }
        },
        getAsyncExecutor());
  }
}
