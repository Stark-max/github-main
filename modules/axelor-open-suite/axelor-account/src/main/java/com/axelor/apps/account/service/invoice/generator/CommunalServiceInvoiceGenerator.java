package com.axelor.apps.account.service.invoice.generator;

import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.db.repo.TaxLineRepository;
import com.axelor.apps.account.service.invoice.InvoiceLineService;
import com.axelor.apps.account.service.invoice.InvoiceService;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.db.repo.CompanyRepository;
import com.axelor.apps.base.service.ProductService;
import com.axelor.apps.base.service.TradingNameService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.apps.estate.service.ReadingService;
import com.axelor.db.JPA;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CommunalServiceInvoiceGenerator {

  private final Logger logger = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  protected InvoiceService invoiceService;

  protected InvoiceLineService invoiceLineService;

  protected ProductService productService;

  protected EstateService estateService;

  @Inject
  public CommunalServiceInvoiceGenerator(
      InvoiceService invoiceService,
      InvoiceLineService invoiceLineService,
      ProductService productService,
      EstateService estateService) {
    this.invoiceService = invoiceService;
    this.invoiceLineService = invoiceLineService;
    this.productService = productService;
    this.estateService = estateService;
  }

  @Transactional(rollbackOn = Exception.class)
  public void generateInvoiceForEstate(Estate estate) throws AxelorException, IOException {
    assert estate != null;
    assert estate.getTariff() != null;

    if (estate.getEstateSubscriber() == null) {
      logger.warn(
          "Estate {} has no subscriber, skipping invoice generation", estate.getViewTitleEstate());
      return;
    }

    logger.info("Starting invoice generation for estate: {}", estate.getViewTitleEstate());

    Invoice invoice = new Invoice();
    invoice.setEstateId(estate);
    invoice.setPartner(estate.getEstateSubscriber());
    invoice.setCompany(Beans.get(CompanyRepository.class).all().fetchOne());
    invoice.setPrintingSettings(
        Beans.get(TradingNameService.class)
            .getDefaultPrintingSettings(invoice.getTradingName(), invoice.getCompany()));

    // ИСПРАВЛЕНИЯ:
    invoice.setOperationTypeSelect(InvoiceRepository.OPERATION_TYPE_CLIENT_SALE);
    invoice.setStatusSelect(InvoiceRepository.STATUS_DRAFT);

    invoice.setPaymentDate(LocalDate.now());
    invoice.setInvoiceDate(LocalDate.now()); // Добавьте дату счета
    invoice.setInvoiceTopic(invoiceService.generateTopic(LocalDate.now()));

    // Безопасное получение налогового номера
    String taxNbr = estate.getEstateSubscriber().getTaxNbr();
    invoice.setPartnerTaxNbr(taxNbr != null ? taxNbr : "");

    // Create the invoice lines first
    List<InvoiceLine> invoiceLines = new ArrayList<>();
    for (Product product : estate.getTariff()) {
      InvoiceLine line = createInvoiceLine(product, estate);
      if (line != null) {
        invoiceLines.add(line);
      }
    }

    if (invoiceLines.isEmpty()) {
      logger.warn("No valid invoice lines for estate: {}", estate.getViewTitleEstate());
      return;
    }

    // Process each invoice line
    for (InvoiceLine invoiceLine : invoiceLines) {
      try {
        getProductInformationForLine(invoice, invoiceLine);
        computeQtyForLine(invoice, invoiceLine);
        computeWithMultipleTaxesForLine(invoice, invoiceLine);
      } catch (AxelorException e) {
        logger.error(
            "Error processing invoice line for product: {}", invoiceLine.getProduct().getName(), e);
        throw e; // Откат транзакции при ошибке
      }
    }

    // Add lines to invoice
    invoiceLines.forEach(invoice::addInvoiceLineListItem);

    // Set totals
    invoice.setCompanyExTaxTotal(getTotalCompanyExTaxTotal(invoiceLines));
    invoice.setCompanyInTaxTotalRemaining(BigDecimal.ZERO);
    invoice.setCompanyTaxTotal(BigDecimal.ZERO);
    invoice.setExTaxTotal(BigDecimal.ZERO);
    invoice.setNextDueDate(LocalDate.now().plusMonths(1));
    invoice.setTaxTotal(BigDecimal.ZERO);

    BigDecimal inTaxTotal = getTotalCompanyInTaxTotal(invoiceLines);
    invoice.setInTaxTotal(inTaxTotal);
    invoice.setAmountRemaining(inTaxTotal);

    // Compute invoice
    invoice = invoiceService.updateBalanceAfterInvoice(invoice);
    invoice = invoiceService.compute(invoice);
    invoice = invoiceService.computeWithDebtsPenaltiesOverpayment(invoice);
    invoice = invoiceService.updateBalanceAfterInvoice(invoice);

    // КРИТИЧЕСКОЕ СОxХРАНЕНИЕ
    try {
      invoice = JPA.save(invoice);
      logger.info(
          "Invoice SAVED with ID: {} for estate: {}", invoice.getId(), estate.getViewTitleEstate());

      //      invoiceService.applyAmountRemainingToBalance(invoice.getId());
      logger.info("Balance applied for invoice: {}", invoice.getId());

    } catch (Exception e) {
      logger.error("Failed to save invoice for estate: {}", estate.getViewTitleEstate(), e);
      throw new AxelorException(e, Integer.parseInt("5"));
    }
  }

  private void setReadingValueForLine(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    if (invoice == null || invoiceLine == null) {
      return;
    }
    BigDecimal previousReading =
        Beans.get(ReadingService.class).getPreviousReadingValueGenerate(invoice.getEstateId());
    BigDecimal currentReading =
        Beans.get(ReadingService.class).getCurrentReadingValueGenerate(invoice.getEstateId());

    invoiceLine.setPreviousReading(previousReading);
    invoiceLine.setCurrentReading(currentReading);
  }

  private void getProductInformationForLine(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    Map<String, Object> productInformation =
        Beans.get(InvoiceLineService.class).fillProductInformation(invoice, invoiceLine);

    String errorMsg = (String) productInformation.get("error");
    if (errorMsg != null && !errorMsg.isEmpty()) {
      logger.warn("Error retrieving product information: {}", errorMsg);
    } else {
      // Apply product information to invoice line (e.g., product name, description)
      invoiceLine.setProductName((String) productInformation.get("productName"));
      invoiceLine.setDescription((String) productInformation.get("description"));
    }
  }

  private void computeQtyForLine(Invoice invoice, InvoiceLine invoiceLine) throws AxelorException {
    if (invoice != null && invoiceLine != null) {
      Beans.get(InvoiceLineService.class).computeQty(invoice, invoiceLine);
    }
  }

  private void computeWithMultipleTaxesForLine(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    if (invoice != null && invoiceLine != null) {
      Beans.get(InvoiceLineService.class).computeWithMultipleTaxes(invoice, invoiceLine);
    }
  }

  private BigDecimal getTotalCompanyExTaxTotal(List<InvoiceLine> invoiceLines) {
    return invoiceLines.stream()
        .map(InvoiceLine::getCompanyExTaxTotal)
        .filter(companyExTaxTotal -> companyExTaxTotal.compareTo(BigDecimal.ZERO) != 0)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  private BigDecimal getTotalCompanyInTaxTotal(List<InvoiceLine> invoiceLines) {
    return invoiceLines.stream()
        .filter(line -> line.getInTaxTotal() != null)
        .peek(
            line -> {
              try {
                BigDecimal computedInTaxTotal =
                    invoiceLineService.getCompanyInTaxTotal(line.getInvoice(), line);
                line.setInTaxTotal(computedInTaxTotal);
              } catch (AxelorException e) {
                throw new RuntimeException(e);
              }
            })
        .map(InvoiceLine::getInTaxTotal)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  private InvoiceLine createInvoiceLine(Product product, Estate estate) {
    try {
      if (product == null) {
        logger.warn("Product is null, skipping");
        return null;
      }

      InvoiceLine line = new InvoiceLine();
      line.setProduct(product);
      line.setProductName(product.getName());
      line.setPrice(product.getSalePrice() != null ? product.getSalePrice() : BigDecimal.ZERO);

      // Безопасная работа с налогами
      if (product.getTaxLine() != null && !product.getTaxLine().isEmpty()) {
        line.setTaxLines(
            product.getTaxLine().stream()
                .map(t -> Beans.get(TaxLineRepository.class).merge(t))
                .collect(Collectors.toSet()));
      }

      // Показания для услуг "By volume"
      if ("By volume".equals(product.getProductTypeSelect())) {
        line.setPreviousReading(
            Beans.get(ReadingService.class).getPreviousReadingValueGenerate(estate));
        line.setCurrentReading(
            Beans.get(ReadingService.class).getCurrentReadingValueGenerate(estate));
      } else {
        line.setPreviousReading(BigDecimal.ZERO);
        line.setCurrentReading(BigDecimal.ZERO);
      }

      line.setQty(BigDecimal.ONE);
      return line;

    } catch (Exception e) {
      logger.error(
          "Error creating invoice line for product: {}",
          product != null ? product.getName() : "unknown",
          e);
      return null;
    }
  }
}
