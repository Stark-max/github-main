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
package com.axelor.apps.supplychain.web;

import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.service.invoice.InvoiceLineService;
import com.axelor.apps.account.service.invoice.generator.line.InvoiceLineManagement;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.service.CurrencyScaleService;
import com.axelor.apps.base.service.app.AppBaseService;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.supplychain.service.InvoiceLineSupplychainService;
import com.axelor.inject.Beans;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InvoiceLineController {

  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  public List<InvoiceLine> updateQty(
      List<InvoiceLine> invoiceLines, BigDecimal oldKitQty, BigDecimal newKitQty, Invoice invoice)
      throws AxelorException {

    LOG.info("Starting update of quantity for Invoice with ID: {}", invoice.getId());

    BigDecimal qty = BigDecimal.ZERO;
    BigDecimal exTaxTotal = BigDecimal.ZERO;
    BigDecimal companyExTaxTotal = BigDecimal.ZERO;
    BigDecimal inTaxTotal = BigDecimal.ZERO;
    BigDecimal companyInTaxTotal = BigDecimal.ZERO;
    BigDecimal priceDiscounted = BigDecimal.ZERO;
    BigDecimal taxRate = BigDecimal.ZERO;
    int currencyScale = Beans.get(CurrencyScaleService.class).getScale(invoice);

    AppBaseService appBaseService = Beans.get(AppBaseService.class);
    InvoiceLineService invoiceLineService = Beans.get(InvoiceLineService.class);
    int scale = appBaseService.getNbDecimalDigitForQty();

    if (invoiceLines != null) {
      LOG.debug("Processing {} invoice lines for quantity update.", invoiceLines.size());

      if (newKitQty.compareTo(BigDecimal.ZERO) != 0) {
        for (InvoiceLine line : invoiceLines) {
          LOG.debug(
              "Updating InvoiceLine ID: {} with oldKitQty: {}, newKitQty: {}",
              line.getId(),
              oldKitQty,
              newKitQty);

          qty =
              line.getQty()
                  .divide(oldKitQty, scale, RoundingMode.HALF_UP)
                  .multiply(newKitQty)
                  .setScale(scale, RoundingMode.HALF_UP);
          LOG.debug("Computed new quantity for InvoiceLine ID: {}: {}", line.getId(), qty);

          priceDiscounted = invoiceLineService.computeDiscount(line, invoice.getInAti());
          LOG.debug(
              "Computed discounted price for InvoiceLine ID: {}: {}",
              line.getId(),
              priceDiscounted);

          if (line.getTaxLine() != null) {
            taxRate = line.getTaxLine().getValue();
            LOG.debug("Computed tax rate for InvoiceLine ID: {}: {}%", line.getId(), taxRate);
          }

          if (!invoice.getInAti()) {
            exTaxTotal = InvoiceLineManagement.computeAmount(qty, priceDiscounted, currencyScale);
            inTaxTotal =
                exTaxTotal
                    .add(exTaxTotal.multiply(taxRate.divide(new BigDecimal(100))))
                    .setScale(currencyScale, RoundingMode.HALF_UP);
            LOG.debug("Excluding tax - ExTaxTotal: {}, InTaxTotal: {}", exTaxTotal, inTaxTotal);
          } else {
            inTaxTotal = InvoiceLineManagement.computeAmount(qty, priceDiscounted, currencyScale);
            exTaxTotal =
                inTaxTotal.divide(
                    taxRate.divide(new BigDecimal(100)).add(BigDecimal.ONE),
                    currencyScale,
                    RoundingMode.HALF_UP);
            LOG.debug(
                "Including tax - InTaxTotal: {}, ExTaxTotal (computed): {}",
                inTaxTotal,
                exTaxTotal);
          }

          companyExTaxTotal = invoiceLineService.getCompanyExTaxTotal(exTaxTotal, invoice);
          companyInTaxTotal = invoiceLineService.getCompanyExTaxTotal(inTaxTotal, invoice);
          LOG.debug(
              "Computed company ExTaxTotal: {}, Company InTaxTotal: {}",
              companyExTaxTotal,
              companyInTaxTotal);

          line.setQty(qty);
          line.setExTaxTotal(exTaxTotal);
          line.setCompanyExTaxTotal(companyExTaxTotal);
          line.setInTaxTotal(inTaxTotal);
          line.setCompanyInTaxTotal(companyInTaxTotal);
          line.setPriceDiscounted(priceDiscounted);
          line.setTaxRate(taxRate);

          LOG.info("Updated InvoiceLine ID: {} with new quantity: {}", line.getId(), qty);
        }
      } else {
        LOG.debug("New kit quantity is zero, setting quantity to zero for all invoice lines.");
        for (InvoiceLine line : invoiceLines) {
          line.setQty(qty);
          LOG.info("Set quantity to zero for InvoiceLine ID: {}", line.getId());
        }
      }
    } else {
      LOG.warn("No invoice lines to process for quantity update.");
    }

    LOG.info("Completed quantity update for Invoice ID: {}", invoice.getId());
    return invoiceLines;
  }

  public Invoice getInvoice(Context context) {

    Context parentContext = context.getParent();

    Invoice invoice = parentContext.asType(Invoice.class);

    if (!parentContext.getContextClass().toString().equals(Invoice.class.toString())) {

      InvoiceLine invoiceLine = context.asType(InvoiceLine.class);

      invoice = invoiceLine.getInvoice();
    }

    return invoice;
  }

  public void checkQty(ActionRequest request, ActionResponse response) {
    try {
      Context context = request.getContext();
      InvoiceLine invoiceLine = context.asType(InvoiceLine.class);
      Invoice invoice = request.getContext().getParent().asType(Invoice.class);
      Beans.get(InvoiceLineSupplychainService.class)
          .checkMinQty(invoice, invoiceLine, request, response);
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }
}
