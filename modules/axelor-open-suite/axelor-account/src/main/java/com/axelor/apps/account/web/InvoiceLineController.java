/*
 * Axelor Business Solutions
 *
 * Copyright (C) 2005-2024 Axelor (<http://axelor.com>).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.axelor.apps.account.web;

import com.axelor.apps.account.db.Account;
import com.axelor.apps.account.db.AccountManagement;
import com.axelor.apps.account.db.FiscalPosition;
import com.axelor.apps.account.db.FixedAssetCategory;
import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.db.TaxLine;
import com.axelor.apps.account.db.repo.AccountRepository;
import com.axelor.apps.account.db.repo.AccountTypeRepository;
import com.axelor.apps.account.db.repo.InvoiceLineRepository;
import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.exception.AccountExceptionMessage;
import com.axelor.apps.account.service.AccountManagementServiceAccountImpl;
import com.axelor.apps.account.service.AccountService;
import com.axelor.apps.account.service.analytic.AnalyticAttrsService;
import com.axelor.apps.account.service.analytic.AnalyticDistributionTemplateService;
import com.axelor.apps.account.service.analytic.AnalyticGroupService;
import com.axelor.apps.account.service.analytic.AnalyticLineService;
import com.axelor.apps.account.service.analytic.AnalyticMoveLineService;
import com.axelor.apps.account.service.app.AppAccountService;
import com.axelor.apps.account.service.invoice.InvoiceLineAnalyticService;
import com.axelor.apps.account.service.invoice.InvoiceLineService;
import com.axelor.apps.account.service.invoice.InvoiceToolService;
import com.axelor.apps.account.translation.ITranslation;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.ResponseMessageType;
import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.service.CurrencyScaleService;
import com.axelor.apps.base.service.app.AppBaseService;
import com.axelor.apps.base.service.exception.ErrorException;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.base.service.tax.TaxService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.service.MeterService;
import com.axelor.apps.estate.service.ReadingService;
import com.axelor.auth.AuthUtils;
import com.axelor.db.mapper.Mapper;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import com.google.common.base.Strings;
import com.google.inject.Singleton;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.util.*;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import org.apache.commons.collections.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class InvoiceLineController {

  private final Logger logger = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  private final int startAxisPosition = 1;
  private final int endAxisPosition = 5;

  public void getAndComputeAnalyticDistribution(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Context context = request.getContext();
    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
    Invoice invoice = this.getInvoice(context);

    logger.info("Computing analytic distribution for invoice line ID: {}", invoiceLine.getId());

    response.setValue(
        "analyticMoveLineList",
        Beans.get(InvoiceLineAnalyticService.class)
            .getAndComputeAnalyticDistribution(invoiceLine, invoice));
    response.setValue(
        "analyticDistributionTemplate", invoiceLine.getAnalyticDistributionTemplate());
  }

  public void createAnalyticDistributionWithTemplate(ActionRequest request, ActionResponse response)
      throws AxelorException {
    InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
    logger.info(
        "Creating analytic distribution with template for invoice line ID: {}",
        invoiceLine.getId());
    response.setValue(
        "analyticMoveLineList",
        Beans.get(InvoiceLineAnalyticService.class)
            .createAnalyticDistributionWithTemplate(invoiceLine));
  }

  public void computeAnalyticDistribution(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Context context = request.getContext();
    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    if (Beans.get(AppAccountService.class).getAppAccount().getManageAnalyticAccounting()) {
      logger.info("Computing analytic distribution for invoice line ID: {}", invoiceLine.getId());
      response.setValue(
          "analyticMoveLineList",
          Beans.get(InvoiceLineAnalyticService.class).computeAnalyticDistribution(invoiceLine));
    }
  }

  public void compute(ActionRequest request, ActionResponse response) throws AxelorException {

    Context context = request.getContext();

    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    Invoice invoice = this.getInvoice(context);

    if (invoice == null
        || invoiceLine.getPrice() == null
        || invoiceLine.getInTaxPrice() == null
        || invoiceLine.getQty() == null) {
      logger.warn(
          "Incomplete invoice line data for computing. Invoice ID: {}", invoiceLine.getId());
      return;
    }

    try {
      logger.info("Computing invoice line ID: {}", invoiceLine.getId());
      Beans.get(InvoiceLineService.class).compute(invoice, invoiceLine);

      response.setValues(invoiceLine);
      response.setAttr(
          "priceDiscounted",
          "hidden",
          invoiceLine
                  .getPriceDiscounted()
                  .compareTo(
                      invoice.getInAti() ? invoiceLine.getInTaxPrice() : invoiceLine.getPrice())
              == 0);
      logger.info("Invoice line computed successfully. ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      logger.error("Error computing invoice line ID: {}", invoiceLine.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void computeWithMultipleTaxes(ActionRequest request, ActionResponse response)
      throws AxelorException {

    Context context = request.getContext();

    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    Invoice invoice = this.getInvoice(context);

    if (invoice == null
        || invoiceLine.getPrice() == null
        || invoiceLine.getInTaxPrice() == null
        || invoiceLine.getQty() == null) {
      logger.warn(
          "Incomplete invoice line data for computing with multiple taxes. Invoice ID: {}",
          invoiceLine.getId());
      return;
    }

    try {
      logger.info(
          "Computing invoice line with multiple taxes. Invoice ID: {}", invoiceLine.getId());
      Beans.get(InvoiceLineService.class).computeWithMultipleTaxes(invoice, invoiceLine);

      response.setValues(invoiceLine);
      response.setAttr(
          "priceDiscounted",
          "hidden",
          invoiceLine
                  .getPriceDiscounted()
                  .compareTo(
                      invoice.getInAti() ? invoiceLine.getInTaxPrice() : invoiceLine.getPrice())
              == 0);
      logger.info(
          "Invoice line with multiple taxes computed successfully. ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      logger.error(
          "Error computing invoice line with multiple taxes. Invoice ID: {}",
          invoiceLine.getId(),
          e);
      TraceBackService.trace(response, e);
    }
  }

  public void computeQty(ActionRequest req, ActionResponse res) throws AxelorException {
    InvoiceLine line = req.getContext().asType(InvoiceLine.class);
    Invoice inv = this.getInvoice(req.getContext());
    Beans.get(InvoiceLineService.class).computeQty(inv, line);

    res.setValues(line);
  }

  public void setReadingValue(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Context context = request.getContext();

    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
    Invoice invoice = this.getInvoice(context);
    Estate estate = this.getEstate(context);

    logger.info("Estate {}", estate);

    if (invoice == null
        || invoiceLine.getPrice() == null
        || invoiceLine.getInTaxPrice() == null
        || invoiceLine.getQty() == null) {
      logger.warn(
          "Incomplete invoice line data for setting previous reading value. Invoice ID: {}",
          invoiceLine.getId());
      return;
    }

    try {
      logger.info("Setting previous reading value for invoice line ID: {}", invoiceLine.getId());

      Product product = invoiceLine.getProduct();
      // Assuming getMeterForProduct is a function that returns the correct Meter for the Product
      List<Meter> meterList =
          Beans.get(MeterService.class).getMeterForProductAndEstate(product, estate);

      if (meterList == null) {
        logger.warn(
            "No suitable meter found for product: {} in invoice line ID: {}",
            product.getName(),
            invoiceLine.getId());
        return;
      }

      // Get the previous and current reading values for the matched meter and estate
      BigDecimal totalPreviousReading = BigDecimal.ZERO;
      BigDecimal totalCurrentReading = BigDecimal.ZERO;

      for (Meter meter : meterList) {
        logger.info("Processing meter ID: {} for estate: {}", meter, estate);

        // Get the previous and current reading values for the meter
        BigDecimal previousReading = Beans.get(ReadingService.class).getPreviousReadingValue(meter);
        BigDecimal currentReading = Beans.get(ReadingService.class).getCurrentReadingValue(meter);

        // Log the fetched readings
        logger.info("Previous Reading: {}, Current Reading: {}", previousReading, currentReading);

        // Add the readings to the total values
        if (previousReading != null) {
          totalPreviousReading = totalPreviousReading.add(previousReading);
        }

        if (currentReading != null) {
          totalCurrentReading = totalCurrentReading.add(currentReading);
        }
      }

      invoiceLine.setPreviousReading(totalPreviousReading);
      invoiceLine.setCurrentReading(totalCurrentReading);

      response.setValues(invoiceLine);
      logger.info("Previous reading value set successfully for invoice line ID: {}", invoiceLine);

    } catch (Exception e) {
      logger.error("Error setting previous reading value for invoice line ID: {}", invoiceLine, e);
      TraceBackService.trace(response, e);
    }
  }

  public void getProductInformation(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Context context = request.getContext();
    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
    Invoice invoice = this.getInvoice(context);
    Product product = invoiceLine.getProduct();
    Map<String, Object> productInformation = new HashMap<>();
    if (invoice != null && product != null) {
      try {
        logger.info("Retrieving product information for invoice line ID: {}", invoiceLine.getId());
        productInformation =
            Beans.get(InvoiceLineService.class).fillProductInformation(invoice, invoiceLine);

        String errorMsg = (String) productInformation.get("error");

        if (!Strings.isNullOrEmpty(errorMsg)) {
          logger.warn(
              "Error in product information for invoice line ID: {}: {}",
              invoiceLine.getId(),
              errorMsg);
          response.setInfo(errorMsg);
        }
      } catch (Exception e) {
        logger.error(
            "Error retrieving product information for invoice line ID: {}", invoiceLine.getId(), e);
        TraceBackService.trace(response, e);
      }
    } else {
      productInformation = Beans.get(InvoiceLineService.class).resetProductInformation(invoice);
      logger.warn("Product or invoice is null for invoice line ID: {}", invoiceLine.getId());
    }
    response.setValues(productInformation);
  }

  public void getDiscount(ActionRequest request, ActionResponse response) {

    Context context = request.getContext();

    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    Invoice invoice = this.getInvoice(context);

    if (invoice == null || invoiceLine.getProduct() == null) {
      logger.warn(
          "Invoice or product is null for getting discount on invoice line ID: {}",
          invoiceLine.getId());
      return;
    }

    try {
      logger.info("Calculating discount for invoice line ID: {}", invoiceLine.getId());
      Map<String, Object> discounts =
          Beans.get(InvoiceLineService.class)
              .getDiscount(
                  invoice,
                  invoiceLine,
                  invoiceLine.getProduct().getInAti()
                      ? Beans.get(InvoiceLineService.class)
                          .getInTaxUnitPrice(
                              invoice,
                              invoiceLine,
                              invoiceLine.getTaxLine(),
                              InvoiceToolService.isPurchase(invoice))
                      : Beans.get(InvoiceLineService.class)
                          .getExTaxUnitPrice(
                              invoice,
                              invoiceLine,
                              invoiceLine.getTaxLine(),
                              InvoiceToolService.isPurchase(invoice)));
      discounts.remove("price");
      for (Entry<String, Object> entry : discounts.entrySet()) {
        response.setValue(entry.getKey(), entry.getValue());
      }
      logger.info("Discount calculated successfully for invoice line ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      logger.error("Error calculating discount for invoice line ID: {}", invoiceLine.getId(), e);
      response.setInfo(e.getMessage());
    }
  }

  /**
   * Update the ex. tax unit price of an invoice line from its in. tax unit price.
   *
   * @param request
   * @param response
   */
  public void updatePrice(ActionRequest request, ActionResponse response) {

    Context context = request.getContext();
    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    try {
      BigDecimal inTaxPrice = invoiceLine.getInTaxPrice();
      TaxLine taxLine = invoiceLine.getTaxLine();

      logger.info("Updating price for invoice line ID: {}", invoiceLine.getId());
      response.setValue(
          "price",
          Beans.get(TaxService.class)
              .convertUnitPrice(
                  true,
                  taxLine,
                  inTaxPrice,
                  Beans.get(AppBaseService.class).getNbDecimalDigitForUnitPrice()));
      logger.info("Price updated successfully for invoice line ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      logger.error("Error updating price for invoice line ID: {}", invoiceLine.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Update the in. tax unit price of an invoice line from its ex. tax unit price.
   *
   * @param request
   * @param response
   */
  public void updateInTaxPrice(ActionRequest request, ActionResponse response) {
    Context context = request.getContext();

    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
    Invoice invoice = this.getInvoice(request.getContext());
    invoiceLine.setInvoice(invoice);

    try {
      BigDecimal exTaxPrice = invoiceLine.getPrice();
      TaxLine taxLine = invoiceLine.getTaxLine();

      logger.info("Updating in-tax price for invoice line ID: {}", invoiceLine.getId());
      response.setValue(
          "inTaxPrice",
          Beans.get(TaxService.class)
              .convertUnitPrice(
                  false,
                  taxLine,
                  exTaxPrice,
                  Beans.get(CurrencyScaleService.class).getScale(invoiceLine)));
      logger.info("In-tax price updated successfully for invoice line ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      logger.error("Error updating in-tax price for invoice line ID: {}", invoiceLine.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  @ErrorException
  public void convertUnitPrice(ActionRequest request, ActionResponse response) {
    InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);

    Invoice invoice = this.getInvoice(request.getContext());
    invoiceLine.setInvoice(invoice);

    logger.info("Converting unit price for invoice line ID: {}", invoiceLine.getId());
    response.setValue("inTaxPrice", Beans.get(InvoiceLineService.class).getInTaxPrice(invoiceLine));
  }

  public void emptyLine(ActionRequest request, ActionResponse response) {
    InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);

    if (invoiceLine.getTypeSelect() != InvoiceLineRepository.TYPE_NORMAL) {
      logger.info("Emptying invoice line ID: {}", invoiceLine.getId());
      Map<String, Object> newInvoiceLine = Mapper.toMap(new InvoiceLine());
      newInvoiceLine.put("qty", BigDecimal.ZERO);
      newInvoiceLine.put("id", invoiceLine.getId());
      newInvoiceLine.put("version", invoiceLine.getVersion());
      newInvoiceLine.put("typeSelect", invoiceLine.getTypeSelect());
      if (invoiceLine.getTypeSelect() == InvoiceLineRepository.TYPE_END_OF_PACK) {
        newInvoiceLine.put("productName", I18n.get(ITranslation.INVOICE_LINE_END_OF_PACK));
      }
      response.setValues(newInvoiceLine);
      logger.info("Invoice line emptied successfully. ID: {}", invoiceLine.getId());
    }
  }

  public Invoice getInvoice(Context context) {

    Context parentContext = context.getParent();

    Invoice invoice;

    if (parentContext == null
        || !parentContext.getContextClass().toString().equals(Invoice.class.toString())) {

      InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
      invoice = invoiceLine.getInvoice();
      logger.info("Retrieved invoice from invoice line ID: {}", invoiceLine.getId());
    } else {
      invoice = parentContext.asType(Invoice.class);
      logger.info("Retrieved parent invoice ID: {}", invoice.getId());
    }

    return invoice;
  }

  public void getAccount(ActionRequest request, ActionResponse response) {

    try {

      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);

      if (invoiceLine != null) {
        Product product = invoiceLine.getProduct();
        Invoice invoice = this.getInvoice(request.getContext());

        if (product != null) {
          FiscalPosition fiscalPosition = invoice.getFiscalPosition();

          logger.info("Retrieving account for invoice line ID: {}", invoiceLine.getId());
          Account account =
              Beans.get(AccountManagementServiceAccountImpl.class)
                  .getProductAccount(
                      product,
                      invoice.getCompany(),
                      fiscalPosition,
                      InvoiceToolService.isPurchase(invoice),
                      invoiceLine.getFixedAssets());
          response.setValue("account", account);
          logger.info(
              "Account retrieved successfully for invoice line ID: {}", invoiceLine.getId());
        }
      }

    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public Estate getEstate(Context context) {

    Context parentContext = context.getParent();

    Estate estate;

    if (parentContext == null
        || !parentContext.getContextClass().toString().equals(Estate.class.toString())) {

      Invoice invoice = this.getInvoice(context);
      estate = invoice.getEstateId();
      logger.info("Retrieved invoice from invoice line ID: {}", invoice.getId());
    } else {
      estate = parentContext.asType(Estate.class);
      logger.info("Retrieved parent invoice ID: {}", estate.getId());
    }

    return estate;
  }

  public void filterAccount(ActionRequest request, ActionResponse response) throws AxelorException {
    Context context = request.getContext();
    Invoice invoice = this.getInvoice(context);
    InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
    if (invoice != null && invoice.getCompany() != null) {
      List<String> technicalTypeSelectList = new ArrayList<>();
      if (InvoiceToolService.isPurchase(invoice)) {
        if (invoiceLine.getFixedAssets()) {
          technicalTypeSelectList.add(AccountTypeRepository.TYPE_IMMOBILISATION);
        } else {
          technicalTypeSelectList.add(AccountTypeRepository.TYPE_DEBT);
          technicalTypeSelectList.add(AccountTypeRepository.TYPE_CHARGE);
        }
      } else {
        technicalTypeSelectList.add(AccountTypeRepository.TYPE_INCOME);
      }
      String domain =
          "self.company.id = "
              + invoice.getCompany().getId()
              + " AND self.accountType.technicalTypeSelect IN "
              + technicalTypeSelectList.stream().collect(Collectors.joining("','", "('", "')"))
              + " AND self.statusSelect = "
              + AccountRepository.STATUS_ACTIVE;

      logger.info("Filtering account for invoice line ID: {}", invoiceLine.getId());
      response.setAttr("account", "domain", domain);
    }
  }

  public void getFixedAssetCategory(ActionRequest request, ActionResponse response) {
    Context context = request.getContext();
    InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

    Invoice invoice = this.getInvoice(context);
    Product product = invoiceLine.getProduct();

    if (invoice == null || product == null) {
      logger.warn(
          "Invoice or product is null for retrieving fixed asset category for invoice line ID: {}",
          invoiceLine.getId());
      return;
    }
    FixedAssetCategory fixedAssetCategory = null;
    if (!product.getAccountManagementList().isEmpty()
        && (invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_SUPPLIER_PURCHASE
            || invoice.getOperationTypeSelect()
                == InvoiceRepository.OPERATION_TYPE_SUPPLIER_REFUND)) {

      Optional<AccountManagement> optionalFixedAssetCategory =
          product.getAccountManagementList().stream()
              .filter(am -> invoice.getCompany().equals(am.getCompany()))
              .findFirst();

      fixedAssetCategory =
          optionalFixedAssetCategory.isPresent()
              ? optionalFixedAssetCategory.get().getFixedAssetCategory()
              : null;
    }

    logger.info("Setting fixed asset category for invoice line ID: {}", invoiceLine.getId());
    logger.info("Setting fixed asset category - product: {}", product);
    response.setValue("fixedAssetCategory", fixedAssetCategory);
  }

  public void selectDefaultDistributionTemplate(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      InvoiceLineAnalyticService invoiceLineAnalyticService =
          Beans.get(InvoiceLineAnalyticService.class);

      logger.info(
          "Selecting default distribution template for invoice line ID: {}", invoiceLine.getId());
      invoiceLine = invoiceLineAnalyticService.selectDefaultDistributionTemplate(invoiceLine);
      response.setValue(
          "analyticDistributionTemplate", invoiceLine.getAnalyticDistributionTemplate());
      response.setValue(
          "analyticMoveLineList",
          invoiceLineAnalyticService.createAnalyticDistributionWithTemplate(invoiceLine));
      logger.info(
          "Default distribution template selected successfully for invoice line ID: {}",
          invoiceLine.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void createAnalyticAccountLines(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (request.getContext().getParent() != null) {
        Invoice invoice = request.getContext().getParent().asType(Invoice.class);

        logger.info("Creating analytic account lines for invoice line ID: {}", invoiceLine.getId());
        invoiceLine =
            Beans.get(InvoiceLineAnalyticService.class).analyzeInvoiceLine(invoiceLine, invoice);
        response.setValue("analyticMoveLineList", invoiceLine.getAnalyticMoveLineList());
        logger.info(
            "Analytic account lines created successfully for invoice line ID: {}",
            invoiceLine.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void setAxisDomains(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (request.getContext().getParent() == null) {
        logger.warn(
            "Parent context is null while setting axis domains for invoice line ID: {}",
            invoiceLine.getId());
        return;
      }

      Invoice invoice = request.getContext().getParent().asType(Invoice.class);
      logger.info("Setting axis domains for invoice line ID: {}", invoiceLine.getId());
      response.setAttrs(
          Beans.get(AnalyticGroupService.class)
              .getAnalyticAxisDomainAttrsMap(invoiceLine, invoice.getCompany()));
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void setRequiredAnalyticAccount(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (request.getContext().getParent() != null) {
        Invoice invoice = request.getContext().getParent().asType(Invoice.class);
        AnalyticLineService analyticLineService = Beans.get(AnalyticLineService.class);
        for (int i = startAxisPosition; i <= endAxisPosition; i++) {
          logger.info(
              "Setting required analytic account for axis {} on invoice line ID: {}",
              i,
              invoiceLine.getId());
          response.setAttr(
              "axis".concat(Integer.toString(i)).concat("AnalyticAccount"),
              "required",
              analyticLineService.isAxisRequired(invoiceLine, invoice.getCompany(), i));
        }
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void clearAnalytic(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (invoiceLine != null) {
        logger.info("Clearing analytic data for invoice line ID: {}", invoiceLine.getId());
        Beans.get(InvoiceLineAnalyticService.class).clearAnalyticAccounting(invoiceLine);
        response.setValues(invoiceLine);
        logger.info(
            "Analytic data cleared successfully for invoice line ID: {}", invoiceLine.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkAnalyticByTemplate(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (invoiceLine != null && invoiceLine.getAnalyticDistributionTemplate() != null) {
        logger.info("Checking analytic by template for invoice line ID: {}", invoiceLine.getId());
        AnalyticMoveLineService analyticMoveLineService = Beans.get(AnalyticMoveLineService.class);
        analyticMoveLineService.validateLines(
            invoiceLine.getAnalyticDistributionTemplate().getAnalyticDistributionLineList());
        if (!analyticMoveLineService.validateAnalyticMoveLines(
            invoiceLine.getAnalyticMoveLineList())) {
          logger.warn("Invalid analytic move line for invoice line ID: {}", invoiceLine.getId());
          response.setError(I18n.get(AccountExceptionMessage.INVALID_ANALYTIC_MOVE_LINE));
        }
        Beans.get(AnalyticDistributionTemplateService.class)
            .validateTemplatePercentages(invoiceLine.getAnalyticDistributionTemplate());
        logger.info(
            "Analytic by template checked successfully for invoice line ID: {}",
            invoiceLine.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void printAnalyticAccounts(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (request.getContext().getParent() != null) {
        Invoice invoice = request.getContext().getParent().asType(Invoice.class);
        if (invoiceLine != null && invoice != null) {
          logger.info("Printing analytic accounts for invoice line ID: {}", invoiceLine.getId());
          Beans.get(AnalyticLineService.class)
              .setAnalyticAccount(invoiceLine, invoice.getCompany());
          response.setValues(invoiceLine);
          logger.info(
              "Analytic accounts printed successfully for invoice line ID: {}",
              invoiceLine.getId());
        }
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void translateProductDescriptionAndName(ActionRequest request, ActionResponse response) {
    try {
      Context context = request.getContext();
      InvoiceLineService invoiceLineService = Beans.get(InvoiceLineService.class);
      InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
      Invoice parent = this.getInvoice(context);
      String userLanguage = AuthUtils.getUser().getLanguage();

      logger.info(
          "Translating product description and name for invoice line ID: {}", invoiceLine.getId());
      Map<String, String> translation =
          invoiceLineService.getProductDescriptionAndNameTranslation(
              parent, invoiceLine, userLanguage);

      String description = translation.get("description");
      String productName = translation.get("productName");

      if (description != null
          && !description.isEmpty()
          && productName != null
          && !productName.isEmpty()) {
        response.setValue("description", description);
        response.setValue("productName", productName);
        logger.info(
            "Translation successful for product description and name on invoice line ID: {}",
            invoiceLine);
        logger.info("Product Name: {}", productName);
        logger.info("Product description: {}", description);
      } else {
        // Fallback to original product name if translation fails
        logger.warn(
            "No valid translation found, falling back to original product name and description.");
        response.setValue("productName", invoiceLine.getProduct().getName());
        response.setValue("description", invoiceLine.getProduct().getDescription());
      }

    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkAnalyticMoveLineForAxis(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      if (invoiceLine != null) {
        logger.info(
            "Checking analytic move line for axis on invoice line ID: {}", invoiceLine.getId());
        Beans.get(AnalyticLineService.class).checkAnalyticLineForAxis(invoiceLine);
        response.setValues(invoiceLine);
        logger.info(
            "Analytic move line check for axis completed successfully on invoice line ID: {}",
            invoiceLine.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void manageInvoiceLineAxis(ActionRequest request, ActionResponse response) {
    try {
      Context parentContext = request.getContext().getParent();
      if (parentContext != null && parentContext.getContextClass().equals(Invoice.class)) {
        Invoice invoice = request.getContext().getParent().asType(Invoice.class);

        logger.info("Managing invoice line axis for invoice ID: {}", invoice.getId());
        Map<String, Map<String, Object>> attrsMap = new HashMap<>();
        Beans.get(AnalyticAttrsService.class)
            .addAnalyticAxisAttrs(invoice.getCompany(), null, attrsMap);

        response.setAttrs(attrsMap);
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkAnalyticAccount(ActionRequest request, ActionResponse response) {
    try {
      AccountService accountService = Beans.get(AccountService.class);

      if (Invoice.class.equals(request.getContext().getContextClass())) {
        Invoice invoice = request.getContext().asType(Invoice.class);
        if (invoice != null && CollectionUtils.isNotEmpty(invoice.getInvoiceLineList())) {
          for (InvoiceLine invoiceLine : invoice.getInvoiceLineList()) {
            if (invoiceLine != null && invoiceLine.getAccount() != null) {
              logger.info("Checking analytic account for invoice line ID: {}", invoiceLine.getId());
              accountService.checkAnalyticAxis(
                  invoiceLine.getAccount(),
                  invoiceLine.getAnalyticDistributionTemplate(),
                  false,
                  invoiceLine.getAccount().getAnalyticDistributionRequiredOnInvoiceLines());
            }
          }
        }
      } else {
        InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
        if (invoiceLine != null && invoiceLine.getAccount() != null) {
          logger.info("Checking analytic account for invoice line ID: {}", invoiceLine.getId());
          accountService.checkAnalyticAxis(
              invoiceLine.getAccount(),
              invoiceLine.getAnalyticDistributionTemplate(),
              false,
              invoiceLine.getAccount().getAnalyticDistributionRequiredOnInvoiceLines());
        }
      }
      logger.info("Analytic account check completed successfully.");
    } catch (Exception e) {
      logger.error("Error checking analytic account for invoice line", e);
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void setScale(ActionRequest request, ActionResponse response) {
    try {
      InvoiceLine invoiceLine = request.getContext().asType(InvoiceLine.class);
      Invoice invoice = this.getInvoice(request.getContext());

      logger.info("Setting scale for invoice line ID: {}", invoiceLine.getId());
      response.setAttrs(Beans.get(InvoiceLineService.class).setScale(invoiceLine, invoice));
      logger.info("Scale set successfully for invoice line ID: {}", invoiceLine.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }
}
