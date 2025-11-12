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
package com.axelor.apps.account.service.invoice;

import static com.axelor.apps.base.db.repo.ProductRepository.*;

import com.axelor.apps.account.db.Account;
import com.axelor.apps.account.db.AnalyticMoveLine;
import com.axelor.apps.account.db.FiscalPosition;
import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.db.TaxEquiv;
import com.axelor.apps.account.db.TaxLine;
import com.axelor.apps.account.db.repo.AccountConfigRepository;
import com.axelor.apps.account.db.repo.InvoiceLineRepository;
import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.service.AccountManagementAccountService;
import com.axelor.apps.account.service.app.AppAccountService;
import com.axelor.apps.account.service.config.AccountConfigService;
import com.axelor.apps.account.service.invoice.attributes.InvoiceLineAttrsService;
import com.axelor.apps.account.service.invoice.generator.line.InvoiceLineManagement;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Currency;
import com.axelor.apps.base.db.PriceList;
import com.axelor.apps.base.db.PriceListLine;
import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.db.Unit;
import com.axelor.apps.base.db.repo.PriceListLineRepository;
import com.axelor.apps.base.service.CurrencyScaleService;
import com.axelor.apps.base.service.CurrencyService;
import com.axelor.apps.base.service.InternationalService;
import com.axelor.apps.base.service.PriceListService;
import com.axelor.apps.base.service.ProductCompanyService;
import com.axelor.apps.base.service.app.AppBaseService;
import com.axelor.apps.base.service.tax.TaxService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.common.ObjectUtils;
import com.axelor.studio.db.AppInvoice;
import com.google.inject.Inject;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.collections.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InvoiceLineServiceImpl implements InvoiceLineService {

  protected AccountManagementAccountService accountManagementAccountService;
  protected CurrencyService currencyService;
  protected PriceListService priceListService;
  protected AppAccountService appAccountService;
  protected ProductCompanyService productCompanyService;
  protected InvoiceLineRepository invoiceLineRepo;
  protected AppBaseService appBaseService;
  protected AccountConfigService accountConfigService;
  protected InvoiceLineAnalyticService invoiceLineAnalyticService;
  protected TaxService taxService;
  protected InternationalService internationalService;
  protected InvoiceLineAttrsService invoiceLineAttrsService;
  protected CurrencyScaleService currencyScaleService;
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Inject
  public InvoiceLineServiceImpl(
      CurrencyService currencyService,
      PriceListService priceListService,
      AppAccountService appAccountService,
      AccountManagementAccountService accountManagementAccountService,
      ProductCompanyService productCompanyService,
      InvoiceLineRepository invoiceLineRepo,
      AppBaseService appBaseService,
      AccountConfigService accountConfigService,
      InvoiceLineAnalyticService invoiceLineAnalyticService,
      TaxService taxService,
      InternationalService internationalService,
      InvoiceLineAttrsService invoiceLineAttrsService,
      CurrencyScaleService currencyScaleService) {
    this.accountManagementAccountService = accountManagementAccountService;
    this.currencyService = currencyService;
    this.priceListService = priceListService;
    this.appAccountService = appAccountService;
    this.productCompanyService = productCompanyService;
    this.invoiceLineRepo = invoiceLineRepo;
    this.appBaseService = appBaseService;
    this.accountConfigService = accountConfigService;
    this.invoiceLineAnalyticService = invoiceLineAnalyticService;
    this.taxService = taxService;
    this.internationalService = internationalService;
    this.invoiceLineAttrsService = invoiceLineAttrsService;
    this.currencyScaleService = currencyScaleService;
  }

  @Override
  public TaxLine getTaxLine(Invoice invoice, InvoiceLine invoiceLine, boolean isPurchase)
      throws AxelorException {
    return accountManagementAccountService.getTaxLine(
        appAccountService.getTodayDate(invoice.getCompany()),
        invoiceLine.getProduct(),
        invoice.getCompany(),
        invoice.getFiscalPosition(),
        isPurchase);
  }

  @Override
  public BigDecimal getExTaxUnitPrice(
      Invoice invoice, InvoiceLine invoiceLine, TaxLine taxLine, boolean isPurchase)
      throws AxelorException {

    return this.getUnitPrice(invoice, invoiceLine, taxLine, isPurchase, false);
  }

  @Override
  public BigDecimal getInTaxUnitPrice(
      Invoice invoice, InvoiceLine invoiceLine, TaxLine taxLine, boolean isPurchase)
      throws AxelorException {

    return currencyScaleService.getScaledValue(
        invoice, this.getUnitPrice(invoice, invoiceLine, taxLine, isPurchase, true));
  }

  /**
   * A function used to get the unit price of an invoice line, either in ati or wt
   *
   * @param invoice the invoice containing the invoice line
   * @param invoiceLine
   * @param taxLine the tax line applied to the unit price
   * @param isPurchase
   * @param resultInAti whether or not you want the result unit price in ati
   * @return the unit price of the invoice line
   * @throws AxelorException
   */
  protected BigDecimal getUnitPrice(
      Invoice invoice,
      InvoiceLine invoiceLine,
      TaxLine taxLine,
      boolean isPurchase,
      boolean resultInAti)
      throws AxelorException {
    Product product = invoiceLine.getProduct();
    BigDecimal price =
        (BigDecimal)
            productCompanyService.get(
                product, isPurchase ? "purchasePrice" : "salePrice", invoice.getCompany());
    Currency productCurrency =
        (Currency)
            productCompanyService.get(
                product, isPurchase ? "purchaseCurrency" : "saleCurrency", invoice.getCompany());

    if (!productCompanyService.get(product, "inAti", invoice.getCompany()).equals(resultInAti)) {
      price =
          taxService.convertUnitPrice(
              (Boolean) productCompanyService.get(product, "inAti", invoice.getCompany()),
              taxLine,
              price,
              AppBaseService.COMPUTATION_SCALING);
    }

    return currencyService
        .getAmountCurrencyConvertedAtDate(
            productCurrency, invoice.getCurrency(), price, invoice.getInvoiceDate())
        .setScale(appAccountService.getNbDecimalDigitForUnitPrice(), RoundingMode.HALF_UP);
  }

  @Override
  public BigDecimal getAccountingExTaxTotal(BigDecimal exTaxTotal, Invoice invoice)
      throws AxelorException {

    return currencyService
        .getAmountCurrencyConvertedAtDate(
            invoice.getCurrency(),
            invoice.getPartner().getCurrency(),
            exTaxTotal,
            invoice.getInvoiceDate())
        .setScale(AppBaseService.DEFAULT_NB_DECIMAL_DIGITS, RoundingMode.HALF_UP);
  }

  @Override
  public BigDecimal getCompanyExTaxTotal(BigDecimal exTaxTotal, Invoice invoice)
      throws AxelorException {

    return currencyService
        .getAmountCurrencyConvertedAtDate(
            invoice.getCurrency(),
            invoice.getCompany().getCurrency(),
            exTaxTotal,
            invoice.getInvoiceDate())
        .setScale(currencyScaleService.getCompanyScale(invoice), RoundingMode.HALF_UP);
  }

  @Override
  public PriceListLine getPriceListLine(
      InvoiceLine invoiceLine, PriceList priceList, BigDecimal price) {

    return priceListService.getPriceListLine(
        invoiceLine.getProduct(), invoiceLine.getQty(), priceList, price);
  }

  @Override
  public BigDecimal computeDiscount(InvoiceLine invoiceLine, Boolean inAti) {

    BigDecimal unitPrice = inAti ? invoiceLine.getInTaxPrice() : invoiceLine.getPrice();

    return priceListService.computeDiscount(
        unitPrice, invoiceLine.getDiscountTypeSelect(), invoiceLine.getDiscountAmount());
  }

  @Override
  public Map<String, Object> getDiscount(Invoice invoice, InvoiceLine invoiceLine, BigDecimal price)
      throws AxelorException {

    Map<String, Object> rawDiscounts = getDiscountsFromPriceLists(invoice, invoiceLine, price);

    Map<String, Object> processedDiscounts = new HashMap<>();

    if (rawDiscounts != null) {
      if (rawDiscounts.get("price") != null) {
        price = (BigDecimal) rawDiscounts.get("price");
      }
      if (invoiceLine.getProduct().getInAti() != invoice.getInAti()
          && (Integer) rawDiscounts.get("discountTypeSelect")
              != PriceListLineRepository.AMOUNT_TYPE_PERCENT) {
        processedDiscounts.put(
            "discountAmount",
            taxService.convertUnitPrice(
                invoiceLine.getProduct().getInAti(),
                invoiceLine.getTaxLine(),
                (BigDecimal) rawDiscounts.get("discountAmount"),
                appBaseService.getNbDecimalDigitForUnitPrice()));
      } else {
        processedDiscounts.put("discountAmount", rawDiscounts.get("discountAmount"));
      }
      processedDiscounts.put("discountTypeSelect", rawDiscounts.get("discountTypeSelect"));
    }

    if (price.compareTo(
            invoiceLine.getProduct().getInAti()
                ? invoiceLine.getInTaxPrice()
                : invoiceLine.getPrice())
        != 0) {
      if (invoiceLine.getProduct().getInAti()) {
        processedDiscounts.put(
            "inTaxPrice", currencyScaleService.getScaledValue(invoiceLine, price));
        processedDiscounts.put(
            "price",
            taxService.convertUnitPrice(
                true,
                invoiceLine.getTaxLine(),
                price,
                appBaseService.getNbDecimalDigitForUnitPrice()));
      } else {
        processedDiscounts.put("price", price);
        processedDiscounts.put(
            "inTaxPrice",
            currencyScaleService.getScaledValue(
                invoiceLine,
                taxService.convertUnitPrice(
                    false,
                    invoiceLine.getTaxLine(),
                    price,
                    appAccountService.getNbDecimalDigitForUnitPrice())));
      }
    }

    return processedDiscounts;
  }

  @Override
  public Map<String, Object> getDiscountsFromPriceLists(
      Invoice invoice, InvoiceLine invoiceLine, BigDecimal price) {

    Map<String, Object> discounts = null;

    PriceList priceList = invoice.getPriceList();

    if (priceList != null) {
      PriceListLine priceListLine = this.getPriceListLine(invoiceLine, priceList, price);
      discounts = priceListService.getReplacedPriceAndDiscounts(priceList, priceListLine, price);
    }

    return discounts;
  }

  @Override
  public int getDiscountTypeSelect(Invoice invoice, InvoiceLine invoiceLine, BigDecimal price) {
    PriceList priceList = invoice.getPriceList();
    if (priceList != null) {
      PriceListLine priceListLine = this.getPriceListLine(invoiceLine, priceList, price);

      return priceListLine.getTypeSelect();
    }
    return 0;
  }

  @Override
  public Unit getUnit(Product product, boolean isPurchase) {
    return product.getUnit();
  }

  @Override
  public Map<String, Object> resetProductInformation(Invoice invoice) throws AxelorException {
    Map<String, Object> productInformation = new HashMap<>();
    productInformation.put("taxLine", null);
    productInformation.put("taxEquiv", null);
    productInformation.put("taxCode", null);
    productInformation.put("taxRate", null);
    productInformation.put("productName", null);
    productInformation.put("unit", null);
    productInformation.put("discountAmount", null);
    productInformation.put("discountTypeSelect", PriceListLineRepository.AMOUNT_TYPE_NONE);
    productInformation.put("price", null);
    productInformation.put("inTaxPrice", null);
    productInformation.put("exTaxTotal", null);
    productInformation.put("inTaxTotal", null);
    productInformation.put("companyInTaxTotal", null);
    productInformation.put("companyExTaxTotal", null);
    productInformation.put("typeSelect", InvoiceLineRepository.TYPE_NORMAL);

    boolean isPurchase = InvoiceToolService.isPurchase(invoice);
    AppInvoice appInvoice = appAccountService.getAppInvoice();

    Boolean isEnabledProductDescriptionCopy =
        isPurchase
            ? appInvoice.getIsEnabledProductDescriptionCopyForSuppliers()
            : appInvoice.getIsEnabledProductDescriptionCopyForCustomers();

    if (isEnabledProductDescriptionCopy) {
      productInformation.put("description", null);
    }

    if (accountConfigService
            .getAccountConfig(invoice.getCompany())
            .getAnalyticDistributionTypeSelect()
        == AccountConfigRepository.DISTRIBUTION_TYPE_PRODUCT) {
      productInformation.put("analyticMoveLineList", new ArrayList<AnalyticMoveLine>());
    }
    return productInformation;
  }

  @Override
  public void compute(Invoice invoice, InvoiceLine invoiceLine) throws AxelorException {
    LOG.info("compute invoiceLineServiceImpl");
    LOG.info(
        "Starting computation for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    // Compute discounted price
    BigDecimal priceDiscounted = computeDiscount(invoiceLine, invoice.getInAti());
    invoiceLine.setPriceDiscounted(priceDiscounted);
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Retrieve and set tax rate
    BigDecimal taxRate = BigDecimal.ZERO;
    if (invoiceLine.getTaxLine() != null) {
      taxRate = invoiceLine.getTaxRate();
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(invoiceLine.getTaxLine().getTax().getCode());
      LOG.info(
          "379 Set tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax line found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals
    BigDecimal exTaxTotal;
    BigDecimal inTaxTotal;
    if (!invoice.getInAti()) {
      // Excluding tax
      exTaxTotal =
          InvoiceLineManagement.computeAmount(
              invoiceLine.getQty(), priceDiscounted, currencyScaleService.getScale(invoice));
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax, exTaxTotal: {}, inTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      // Including tax
      inTaxTotal =
          InvoiceLineManagement.computeAmount(
              invoiceLine.getQty(), priceDiscounted, currencyScaleService.getScale(invoice));
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE),
              currencyScaleService.getScale(invoice),
              RoundingMode.HALF_UP);
      LOG.info("Including tax, inTaxTotal: {}, exTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Set calculated totals
    invoiceLine.setExTaxTotal(exTaxTotal);
    invoiceLine.setCompanyExTaxTotal(getCompanyExTaxTotal(exTaxTotal, invoice));
    invoiceLine.setInTaxTotal(inTaxTotal);
    invoiceLine.setCompanyInTaxTotal(getCompanyExTaxTotal(inTaxTotal, invoice));

    // Log final computed totals
    LOG.info(
        "Final computed totals for InvoiceLine ID: {}: ExTaxTotal: {}, InTaxTotal: {}",
        invoiceLine.getId(),
        exTaxTotal,
        inTaxTotal);
  }

  @Override
  public void computeWithMultipleTaxes(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    LOG.info(
        "Starting computation with multiple taxes for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    BigDecimal exTaxTotal;
    BigDecimal companyExTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal companyInTaxTotal;

    // Compute discounted price
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    invoiceLine.setPriceDiscounted(priceDiscounted);
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Compute tax rate if there are tax lines
    BigDecimal taxRate = BigDecimal.ZERO;
    if (!CollectionUtils.isEmpty(invoiceLine.getTaxLines())) {
      taxRate =
          invoiceLine.getTaxLines().stream()
              .map(TaxLine::getValue)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(
          invoiceLine.getTaxLines().stream().findFirst().get().getTax().getCode());
      LOG.info(
          "Computed tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax lines found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals based on whether the invoice is in ATI (including tax)
    if (!invoice.getInAti()) {
      exTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE), 2, BigDecimal.ROUND_HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Compute company totals
    companyExTaxTotal = this.getCompanyExTaxTotal(exTaxTotal, invoice);
    companyInTaxTotal = this.getCompanyExTaxTotal(inTaxTotal, invoice);

    // Set calculated totals on invoiceLine
    invoiceLine.setExTaxTotal(exTaxTotal);
    invoiceLine.setInTaxTotal(inTaxTotal);
    invoiceLine.setCompanyInTaxTotal(companyInTaxTotal);
    invoiceLine.setCompanyExTaxTotal(companyExTaxTotal);

    // Log final computed values
    LOG.info(
        "Final totals for InvoiceLine ID: {}: ExTaxTotal: {}, InTaxTotal: {}, CompanyExTaxTotal: {}, CompanyInTaxTotal: {}",
        invoiceLine.getId(),
        exTaxTotal,
        inTaxTotal,
        companyExTaxTotal,
        companyInTaxTotal);
  }

  @Override
  public BigDecimal getCompanyInTaxTotal(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    LOG.info(
        "Starting getCompanyInTaxTotal for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    BigDecimal exTaxTotal;
    BigDecimal companyExTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal companyInTaxTotal;

    // Compute discounted price
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    invoiceLine.setPriceDiscounted(priceDiscounted);
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Compute tax rate if there are tax lines
    BigDecimal taxRate = BigDecimal.ZERO;
    if (!CollectionUtils.isEmpty(invoiceLine.getTaxLines())) {
      taxRate =
          invoiceLine.getTaxLines().stream()
              .map(TaxLine::getValue)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(
          invoiceLine.getTaxLines().stream().findFirst().get().getTax().getCode());
      LOG.info(
          "Computed tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax lines found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals based on whether the invoice is in ATI (including tax)
    if (!invoice.getInAti()) {
      exTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE), 2, BigDecimal.ROUND_HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Compute company totals
    companyExTaxTotal = this.getCompanyExTaxTotal(exTaxTotal, invoice);
    companyInTaxTotal = this.getCompanyExTaxTotal(inTaxTotal, invoice);

    LOG.info(
        "Final computed CompanyInTaxTotal for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        companyInTaxTotal);

    return companyInTaxTotal;
  }

  @Override
  public BigDecimal getCompanyExTaxTotal(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    LOG.info(
        "Starting getCompanyExTaxTotal for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    BigDecimal exTaxTotal;
    BigDecimal companyExTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal companyInTaxTotal;

    // Compute discounted price
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    invoiceLine.setPriceDiscounted(priceDiscounted);
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Compute tax rate if there are tax lines
    BigDecimal taxRate = BigDecimal.ZERO;
    if (!CollectionUtils.isEmpty(invoiceLine.getTaxLines())) {
      taxRate =
          invoiceLine.getTaxLines().stream()
              .map(TaxLine::getValue)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(
          invoiceLine.getTaxLines().stream().findFirst().get().getTax().getCode());
      LOG.info(
          "Computed tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax lines found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals based on whether the invoice is in ATI (including tax)
    if (!invoice.getInAti()) {
      exTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE), 2, BigDecimal.ROUND_HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Compute company totals
    companyExTaxTotal = this.getCompanyExTaxTotal(exTaxTotal, invoice);
    companyInTaxTotal = this.getCompanyExTaxTotal(inTaxTotal, invoice);

    // Log final computed values
    LOG.info(
        "Final computed CompanyExTaxTotal for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        companyExTaxTotal);

    return companyExTaxTotal;
  }

  @Override
  public BigDecimal getInTaxTotal(Invoice invoice, InvoiceLine invoiceLine) throws AxelorException {
    LOG.info(
        "Starting getInTaxTotal for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    BigDecimal exTaxTotal;
    BigDecimal companyExTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal companyInTaxTotal;

    // Compute discounted price
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Compute tax rate if there are tax lines
    BigDecimal taxRate = BigDecimal.ZERO;
    if (!CollectionUtils.isEmpty(invoiceLine.getTaxLines())) {
      taxRate =
          invoiceLine.getTaxLines().stream()
              .map(TaxLine::getValue)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      LOG.info("Computed tax rate for InvoiceLine ID: {}: {}%", invoiceLine.getId(), taxRate);
    } else {
      LOG.warn("No tax lines found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals based on whether the invoice is in ATI (including tax)
    if (!invoice.getInAti()) {
      exTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE), 2, BigDecimal.ROUND_HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Compute company totals for reference
    companyExTaxTotal = this.getCompanyExTaxTotal(exTaxTotal, invoice);
    companyInTaxTotal = this.getCompanyExTaxTotal(inTaxTotal, invoice);
    LOG.info(
        "Final computed company totals - CompanyExTaxTotal: {}, CompanyInTaxTotal: {}",
        companyExTaxTotal,
        companyInTaxTotal);

    LOG.info(
        "Returning final InTaxTotal for InvoiceLine ID: {}: {}", invoiceLine.getId(), inTaxTotal);

    return inTaxTotal;
  }

  @Override
  public BigDecimal getExTaxTotal(Invoice invoice, InvoiceLine invoiceLine) throws AxelorException {
    LOG.info(
        "Starting getExTaxTotal for InvoiceLine ID: {}, Product: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A");

    BigDecimal exTaxTotal;
    BigDecimal companyExTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal companyInTaxTotal;

    // Compute discounted price
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    invoiceLine.setPriceDiscounted(priceDiscounted);
    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Compute tax rate if there are tax lines
    BigDecimal taxRate = BigDecimal.ZERO;
    if (!CollectionUtils.isEmpty(invoiceLine.getTaxLines())) {
      taxRate =
          invoiceLine.getTaxLines().stream()
              .map(TaxLine::getValue)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(
          invoiceLine.getTaxLines().stream().findFirst().get().getTax().getCode());
      LOG.info(
          "Computed tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax lines found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate ExTaxTotal and InTaxTotal based on whether the invoice is in ATI (including tax)
    if (!invoice.getInAti()) {
      exTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      inTaxTotal = exTaxTotal.add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))));
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(invoiceLine.getQty(), priceDiscounted);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE), 2, BigDecimal.ROUND_HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Compute company-specific totals for reference
    companyExTaxTotal = this.getCompanyExTaxTotal(exTaxTotal, invoice);
    companyInTaxTotal = this.getCompanyExTaxTotal(inTaxTotal, invoice);
    LOG.info(
        "Final computed company totals - CompanyExTaxTotal: {}, CompanyInTaxTotal: {}",
        companyExTaxTotal,
        companyInTaxTotal);

    LOG.info("Returning ExTaxTotal for InvoiceLine ID: {}: {}", invoiceLine.getId(), exTaxTotal);

    return exTaxTotal;
  }

  @Override
  public void computeQty(Invoice invoice, InvoiceLine line) throws AxelorException {

    // 1. определяем базу начисления только из продукта
    final String base =
        Optional.ofNullable(line.getProduct()).map(Product::getProductTypeSelect).orElse(null);

    if (base == null) {
      LOG.warn("ProductTypeSelect is null, invoiceLine {}", line.getId());
      line.setQty(BigDecimal.ZERO.setScale(appBaseService.getNbDecimalDigitForQty()));
      return;
    }

    BigDecimal qty;

    switch (base) {
      case PRODUCT_TYPE_2:
        if (line.getPreviousReading() == null || line.getCurrentReading() == null) {
          LOG.warn("Missing meter readings, invoiceLine {}", line.getId());
          qty = BigDecimal.ZERO;
        } else {
          qty = line.getCurrentReading().subtract(line.getPreviousReading());
        }
        break;

      case PRODUCT_TYPE_3:
        Estate estate = invoice.getEstateId();
        qty =
            (estate == null || estate.getEstateArea() == null)
                ? BigDecimal.ZERO
                : estate.getEstateArea();
        break;

      case PRODUCT_TYPE_1:
        Estate est = invoice.getEstateId();
        Integer residents = est != null ? est.getActualResidents() : null;
        qty = residents == null ? BigDecimal.ZERO : BigDecimal.valueOf(residents);
        break;

      default:
        LOG.warn("Unknown ProductTypeSelect '{}', invoiceLine {}", base, line.getId());
        qty = BigDecimal.ONE;
    }

    qty = qty.setScale(appBaseService.getNbDecimalDigitForQty(), RoundingMode.HALF_UP);
    line.setQty(qty);
    LOG.info("Qty recalculated (base='{}') → {}", base, qty);
  }

  @Override
  public Map<String, Object> fillProductInformation(Invoice invoice, InvoiceLine invoiceLine)
      throws AxelorException {
    Map<String, Object> productInformation =
        fillPriceAndAccount(invoice, invoiceLine, InvoiceToolService.isPurchase(invoice));

    if (productInformation.get("productName") == null
        && productInformation.get("productCode") == null) {
      productInformation.put("productName", invoiceLine.getProduct().getName());
      productInformation.put("productCode", invoiceLine.getProduct().getCode());
    }
    productInformation.put(
        "unit", getUnit(invoiceLine.getProduct(), InvoiceToolService.isPurchase(invoice)));

    AppInvoice appInvoice = appAccountService.getAppInvoice();
    Boolean isEnabledProductDescriptionCopy =
        InvoiceToolService.isPurchase(invoice)
            ? appInvoice.getIsEnabledProductDescriptionCopyForSuppliers()
            : appInvoice.getIsEnabledProductDescriptionCopyForCustomers();

    if (isEnabledProductDescriptionCopy) {
      productInformation.put("description", invoiceLine.getProduct().getDescription());
    }

    return productInformation;
  }

  @Override
  public Map<String, Object> fillPriceAndAccount(
      Invoice invoice, InvoiceLine invoiceLine, boolean isPurchase) throws AxelorException {
    Map<String, Object> productInformation = resetProductInformation(invoice);

    Product product = invoiceLine.getProduct();
    TaxLine taxLine = getTaxLine(invoice, invoiceLine, isPurchase);
    invoiceLine.setTaxLine(taxLine);
    productInformation.put("taxLine", taxLine);
    productInformation.put("taxRate", invoiceLine.getTaxRate());
    productInformation.put("taxCode", taxLine.getTax().getCode());

    TaxEquiv taxEquiv =
        accountManagementAccountService.getProductTaxEquiv(
            product, invoice.getCompany(), invoice.getFiscalPosition(), isPurchase);
    productInformation.put("taxEquiv", taxEquiv);

    Account account =
        accountManagementAccountService.getProductAccount(
            product,
            invoice.getCompany(),
            invoice.getFiscalPosition(),
            isPurchase,
            invoiceLine.getFixedAssets());
    productInformation.put("account", account);

    BigDecimal price = getExTaxUnitPrice(invoice, invoiceLine, taxLine, isPurchase);
    BigDecimal inTaxPrice = getInTaxUnitPrice(invoice, invoiceLine, taxLine, isPurchase);

    productInformation.put("price", price);
    productInformation.put("inTaxPrice", inTaxPrice);
    productInformation.putAll(
        getDiscount(invoice, invoiceLine, product.getInAti() ? inTaxPrice : price));

    return productInformation;
  }

  @Override
  public boolean hasEndOfPackTypeLine(List<InvoiceLine> invoiceLineList) {
    return ObjectUtils.isEmpty(invoiceLineList)
        ? Boolean.FALSE
        : invoiceLineList.stream()
            .anyMatch(
                invoiceLine ->
                    invoiceLine.getTypeSelect() == InvoiceLineRepository.TYPE_END_OF_PACK);
  }

  @Override
  public boolean isStartOfPackTypeLineQtyChanged(List<InvoiceLine> invoiceLineList) {

    if (ObjectUtils.isEmpty(invoiceLineList)) {
      return false;
    }
    for (InvoiceLine invoiceLine : invoiceLineList) {
      if (invoiceLine.getTypeSelect() == InvoiceLineRepository.TYPE_START_OF_PACK
          && invoiceLine.getId() != null) {
        InvoiceLine oldInvoiceLine = invoiceLineRepo.find(invoiceLine.getId());
        if (oldInvoiceLine.getTypeSelect() == InvoiceLineRepository.TYPE_START_OF_PACK
            && invoiceLine.getQty().compareTo(oldInvoiceLine.getQty()) != 0) {
          return true;
        }
      }
    }
    return false;
  }

  @Override
  public InvoiceLine updateProductQty(
      InvoiceLine invoiceLine, Invoice invoice, BigDecimal oldQty, BigDecimal newQty)
      throws AxelorException {

    LOG.info(
        "Starting updateProductQty for InvoiceLine ID: {}, Product: {}, OldQty: {}, NewQty: {}",
        invoiceLine.getId(),
        invoiceLine.getProduct() != null ? invoiceLine.getProduct().getName() : "N/A",
        oldQty,
        newQty);

    // Compute the new quantity
    BigDecimal qty =
        invoiceLine
            .getQty()
            .divide(oldQty, appBaseService.getNbDecimalDigitForQty(), RoundingMode.HALF_EVEN)
            .multiply(newQty)
            .setScale(appBaseService.getNbDecimalDigitForQty(), RoundingMode.HALF_EVEN);
    invoiceLine.setQty(qty);
    LOG.info("Updated quantity for InvoiceLine ID: {}: {}", invoiceLine.getId(), qty);

    if (invoiceLine.getTypeSelect() != InvoiceLineRepository.TYPE_NORMAL
        || invoiceLine.getProduct() == null) {
      LOG.info(
          "InvoiceLine ID: {} is not of type normal or has no product. Skipping further updates.",
          invoiceLine.getId());
      return invoiceLine;
    }

    BigDecimal exTaxTotal;
    BigDecimal inTaxTotal;
    BigDecimal taxRate = BigDecimal.ZERO;
    TaxLine taxLine = invoiceLine.getTaxLine();
    BigDecimal priceDiscounted = this.computeDiscount(invoiceLine, invoice.getInAti());
    int currencyScale = currencyScaleService.getScale(invoice);

    LOG.info(
        "Computed discounted price for InvoiceLine ID: {}: {}",
        invoiceLine.getId(),
        priceDiscounted);

    // Set tax rate and tax code if a tax line exists
    if (taxLine != null) {
      taxRate = taxLine.getValue();
      invoiceLine.setTaxRate(taxRate);
      invoiceLine.setTaxCode(taxLine.getTax().getCode());
      LOG.info(
          "840 Set tax rate for InvoiceLine ID: {}: {}%, Tax Code: {}",
          invoiceLine.getId(), taxRate, invoiceLine.getTaxCode());
    } else {
      LOG.warn("No tax line found for InvoiceLine ID: {}", invoiceLine.getId());
    }

    // Calculate totals based on whether the invoice is in ATI (including tax)
    if (Boolean.FALSE.equals(invoice.getInAti())) {
      exTaxTotal = InvoiceLineManagement.computeAmount(qty, priceDiscounted, currencyScale);
      inTaxTotal =
          exTaxTotal
              .add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))))
              .setScale(currencyScale, RoundingMode.HALF_UP);
      LOG.info("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
    } else {
      inTaxTotal = InvoiceLineManagement.computeAmount(qty, priceDiscounted, currencyScale);
      exTaxTotal =
          inTaxTotal.divide(
              taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE),
              currencyScale,
              RoundingMode.HALF_UP);
      LOG.info("Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}", inTaxTotal, exTaxTotal);
    }

    // Set computed totals in invoiceLine
    invoiceLine.setExTaxTotal(exTaxTotal);
    invoiceLine.setCompanyExTaxTotal(this.getCompanyExTaxTotal(exTaxTotal, invoice));
    invoiceLine.setInTaxTotal(inTaxTotal);
    invoiceLine.setCompanyInTaxTotal(this.getCompanyExTaxTotal(inTaxTotal, invoice));
    invoiceLine.setPriceDiscounted(priceDiscounted);

    LOG.info(
        "Updated totals for InvoiceLine ID: {}: ExTaxTotal: {}, InTaxTotal: {}, CompanyExTaxTotal: {}, CompanyInTaxTotal: {}",
        invoiceLine.getId(),
        exTaxTotal,
        inTaxTotal,
        invoiceLine.getCompanyExTaxTotal(),
        invoiceLine.getCompanyInTaxTotal());

    // Return the updated invoice line after computing the analytic distribution with the new
    // quantity
    return this.computeAnalyticDistributionWithUpdatedQty(invoiceLine);
  }

  protected InvoiceLine computeAnalyticDistributionWithUpdatedQty(InvoiceLine invoiceLine) {

    if (appAccountService.getAppAccount().getManageAnalyticAccounting()) {
      List<AnalyticMoveLine> analyticMoveLineList =
          invoiceLineAnalyticService.computeAnalyticDistribution(invoiceLine);
      if (ObjectUtils.notEmpty(analyticMoveLineList)) {
        invoiceLine.setAnalyticMoveLineList(analyticMoveLineList);
      }
    }
    return invoiceLine;
  }

  @Override
  public boolean checkAnalyticDistribution(InvoiceLine invoiceLine) {
    return invoiceLine == null
        || (CollectionUtils.isNotEmpty(invoiceLine.getAnalyticMoveLineList())
            && invoiceLineAnalyticService.validateAnalyticMoveLines(
                invoiceLine.getAnalyticMoveLineList()))
        || invoiceLine.getAccount() == null
        || !invoiceLine.getAccount().getAnalyticDistributionAuthorized()
        || !invoiceLine.getAccount().getAnalyticDistributionRequiredOnInvoiceLines();
  }

  @Override
  public boolean checkCutOffDates(InvoiceLine invoiceLine) {
    return invoiceLine == null
        || invoiceLine.getAccount() == null
        || !invoiceLine.getAccount().getManageCutOffPeriod()
        || (invoiceLine.getCutOffStartDate() != null && invoiceLine.getCutOffEndDate() != null);
  }

  @Override
  public boolean checkManageCutOffDates(InvoiceLine invoiceLine) {
    return invoiceLine.getAccount() != null && invoiceLine.getAccount().getManageCutOffPeriod();
  }

  @Override
  public void applyCutOffDates(
      InvoiceLine invoiceLine,
      Invoice invoice,
      LocalDate cutOffStartDate,
      LocalDate cutOffEndDate) {
    if (cutOffStartDate != null && cutOffEndDate != null) {
      invoiceLine.setCutOffStartDate(cutOffStartDate);
      invoiceLine.setCutOffEndDate(cutOffEndDate);
    }
  }

  public List<InvoiceLine> updateLinesAfterFiscalPositionChange(Invoice invoice)
      throws AxelorException {
    List<InvoiceLine> invoiceLineList = invoice.getInvoiceLineList();

    if (CollectionUtils.isEmpty(invoiceLineList)) {
      return null;
    }

    for (InvoiceLine invoiceLine : invoiceLineList) {

      // Skip line update if product is not filled
      if (invoiceLine.getProduct() == null) {
        continue;
      }

      FiscalPosition fiscalPosition = invoice.getFiscalPosition();
      boolean isPurchase = InvoiceToolService.isPurchase(invoice);

      TaxLine taxLine = this.getTaxLine(invoice, invoiceLine, isPurchase);
      invoiceLine.setTaxLine(taxLine);
      invoiceLine.setTaxRate(invoiceLine.getTaxRate());
      invoiceLine.setTaxCode(taxLine.getTax().getCode());

      TaxEquiv taxEquiv =
          accountManagementAccountService.getProductTaxEquiv(
              invoiceLine.getProduct(), invoice.getCompany(), fiscalPosition, isPurchase);
      invoiceLine.setTaxEquiv(taxEquiv);

      Account account =
          accountManagementAccountService.getProductAccount(
              invoiceLine.getProduct(),
              invoice.getCompany(),
              fiscalPosition,
              isPurchase,
              invoiceLine.getFixedAssets());
      invoiceLine.setAccount(account);

      BigDecimal exTaxTotal = invoiceLine.getExTaxTotal();

      BigDecimal companyExTaxTotal = invoiceLine.getCompanyExTaxTotal();

      BigDecimal price = getPrice(invoice, invoiceLine);

      invoiceLine.setInTaxTotal(
          currencyScaleService.getScaledValue(
              invoice,
              taxService.convertUnitPrice(
                  false, taxLine, exTaxTotal, appBaseService.getNbDecimalDigitForUnitPrice())));
      invoiceLine.setCompanyInTaxTotal(
          currencyScaleService.getCompanyScaledValue(
              invoice,
              taxService.convertUnitPrice(
                  false,
                  taxLine,
                  companyExTaxTotal,
                  appBaseService.getNbDecimalDigitForUnitPrice())));
      invoiceLine.setInTaxPrice(
          currencyScaleService.getScaledValue(
              invoice,
              taxService.convertUnitPrice(
                  false, taxLine, price, appBaseService.getNbDecimalDigitForUnitPrice())));
    }
    return invoiceLineList;
  }

  protected BigDecimal getPrice(Invoice invoice, InvoiceLine invoiceLine) throws AxelorException {
    BigDecimal price = null;
    if (invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_SUPPLIER_PURCHASE
        || invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_SUPPLIER_REFUND) {
      price =
          (BigDecimal)
              productCompanyService.get(
                  invoiceLine.getProduct(), "purchasePrice", invoice.getCompany());
    }
    if (invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_CLIENT_SALE
        || invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_CLIENT_REFUND) {
      price =
          (BigDecimal)
              productCompanyService.get(
                  invoiceLine.getProduct(), "salePrice", invoice.getCompany());
    }
    return price;
  }

  @Override
  public Map<String, String> getProductDescriptionAndNameTranslation(
      Invoice invoice, InvoiceLine invoiceLine, String userLanguage) throws AxelorException {

    Product product = invoiceLine.getProduct();

    if (product == null) {
      return Collections.emptyMap();
    }

    return internationalService.getProductDescriptionAndNameTranslation(
        product, invoice.getPartner(), userLanguage);
  }

  @Override
  public BigDecimal getInTaxPrice(InvoiceLine invoiceLine) {
    if (invoiceLine.getPrice() == null) {
      return BigDecimal.ZERO;
    }

    BigDecimal taxValue =
        Optional.ofNullable(invoiceLine.getTaxLine())
            .map(TaxLine::getValue)
            .map(
                it ->
                    it.multiply(invoiceLine.getPrice())
                        .divide(new BigDecimal(100), RoundingMode.HALF_UP))
            .orElse(BigDecimal.ZERO);

    return currencyScaleService.getScaledValue(invoiceLine, invoiceLine.getPrice().add(taxValue));
  }

  @Override
  public Map<String, Map<String, Object>> setScale(InvoiceLine invoiceLine, Invoice invoice) {
    Map<String, Map<String, Object>> attrsMap = new HashMap<>();

    invoiceLineAttrsService.addInTaxPriceScale(invoice, attrsMap, "");
    invoiceLineAttrsService.addExTaxTotalScale(invoice, attrsMap, "");
    invoiceLineAttrsService.addInTaxTotalScale(invoice, attrsMap, "");
    invoiceLineAttrsService.addCompanyExTaxTotalScale(invoice, attrsMap, "");
    invoiceLineAttrsService.addCompanyInTaxTotalScale(invoice, attrsMap, "");

    return attrsMap;
  }
}
