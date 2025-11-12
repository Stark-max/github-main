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
package com.axelor.apps.account.db.repo;

import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.db.InvoicePayment;
import com.axelor.apps.account.db.SubrogationRelease;
import com.axelor.apps.account.service.invoice.InvoiceService;
import com.axelor.apps.account.service.invoice.InvoiceToolService;
import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.lang.invoke.MethodHandles;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.persistence.PersistenceException;
import org.apache.commons.collections.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InvoiceManagementRepository extends InvoiceRepository {

  private static final Logger logger =
      LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Override
  public Invoice copy(Invoice entity, boolean deep) {
    try {
      Invoice copy = super.copy(entity, deep);
      InvoiceToolService.resetInvoiceStatusOnCopy(copy);
      return copy;
    } catch (Exception e) {
      throw new PersistenceException(e);
    }
  }

  @Override
  public Invoice save(Invoice invoice) {
    try {
      List<InvoicePayment> invoicePayments = invoice.getInvoicePaymentList();
      if (CollectionUtils.isNotEmpty(invoicePayments)) {
        LocalDate latestPaymentDate =
            invoicePayments.stream()
                .filter(
                    invoicePayment ->
                        invoicePayment.getStatusSelect()
                            == InvoicePaymentRepository.STATUS_VALIDATED)
                .map(InvoicePayment::getPaymentDate)
                .max(LocalDate::compareTo)
                .orElse(null);
        invoice.setPaymentDate(latestPaymentDate);
      }
      invoice.setNextDueDate(Beans.get(InvoiceToolService.class).getNextDueDate(invoice));
      invoice = super.save(invoice);

      InvoiceService invoiceService = Beans.get(InvoiceService.class);
      invoiceService.setDraftSequence(invoice);

      return invoice;
    } catch (Exception e) {
      TraceBackService.traceExceptionFromSaveMethod(e);
      throw new PersistenceException(e.getMessage(), e);
    }
  }

  @Override
  public Map<String, Object> populate(Map<String, Object> json, Map<String, Object> context) {
    try {
      final String subrogationStatusSelect = "$subrogationStatusSelect";
      if (context.get("_model") != null
          && context.get("_model").toString().equals(SubrogationRelease.class.getName())) {
        if (context.get("id") != null) {
          long id = (long) context.get("id");
          SubrogationRelease subrogationRelease =
              Beans.get(SubrogationReleaseRepository.class).find(id);
          if (subrogationRelease != null && subrogationRelease.getStatusSelect() != null) {
            json.put(subrogationStatusSelect, subrogationRelease.getStatusSelect());
          } else {
            json.put(subrogationStatusSelect, SubrogationReleaseRepository.STATUS_NEW);
          }
        }
      } else {
        json.put(subrogationStatusSelect, SubrogationReleaseRepository.STATUS_NEW);
      }
    } catch (Exception e) {
      TraceBackService.trace(e);
    }

    return super.populate(json, context);
  }

  @Override
  public void remove(Invoice entity) {
    super.remove(entity);
  }

  public List<Invoice> getInvoicesByIds(List<InvoiceLine> invoiceLine) {
    List<Invoice> invoices = new ArrayList<>();
    for (InvoiceLine invoiceList : invoiceLine) {
      invoices.addAll(
          Query.of(Invoice.class)
              .filter("self.id = :invoiceId")
              .bind("invoiceId", invoiceList.getInvoice().getId())
              .fetch());
    }
    return invoices;
  }

  public List<Invoice> getInvoicesByProduct(List<Product> productList) {
    List<Invoice> invoices = new ArrayList<>();
    for (Product product : productList) {
      invoices.addAll(
          Query.of(Invoice.class)
              .filter("self.invoiceLineList.product =:productId")
              .bind("productId", product.getId())
              .fetch());
    }
    return invoices;
  }

  public Invoice findByEstate(Estate estate) {
    return Query.of(Invoice.class)
        .filter("self.invoiceStatus = '3' AND self.estateId.id =: estateId")
        .bind("estateId", estate.getId())
        .fetchOne();
  }

  public BigDecimal getSumOfEstateTariff(Estate estate) {
    LocalDate now = LocalDate.now();

    LocalDate firstDayOfCurrentMonth = now.with(TemporalAdjusters.firstDayOfMonth());
    LocalDate lastDayOfCurrentMonth = now.with(TemporalAdjusters.lastDayOfMonth());

    YearMonth lastMonth = YearMonth.now().minusMonths(1);
    LocalDate firstDayOfLastMonth = lastMonth.atDay(1);
    LocalDate lastDayOfLastMonth = lastMonth.atEndOfMonth();

    List<Invoice> invoices =
        Query.of(Invoice.class)
            .filter(
                "self.estateId.id = :estateId AND self.invoiceStatus = '3' "
                    + "AND (self.invoiceDate BETWEEN :firstDayOfLastMonth AND :lastDayOfLastMonth "
                    + "OR self.invoiceDate BETWEEN :firstDayOfCurrentMonth AND :lastDayOfCurrentMonth)")
            .bind("estateId", estate.getId())
            .bind("firstDayOfLastMonth", firstDayOfLastMonth)
            .bind("lastDayOfLastMonth", lastDayOfLastMonth)
            .bind("firstDayOfCurrentMonth", firstDayOfCurrentMonth)
            .bind("lastDayOfCurrentMonth", lastDayOfCurrentMonth)
            .fetch();

    BigDecimal totalAmountRemaining =
        invoices.stream().map(Invoice::getAmountRemaining).reduce(BigDecimal.ZERO, BigDecimal::add);
    return totalAmountRemaining;
  }

  public Invoice getPreviouseInvoice(Invoice currentInvoice) {
    return Query.of(Invoice.class)
        .filter("self.estateId = :estate AND self.invoiceDate < :invoiceDate")
        .bind("estate", currentInvoice.getEstateId())
        .bind("invoiceDate", currentInvoice.getInvoiceDate())
        .order("invoiceDate")
        .fetchOne();
  }
}
