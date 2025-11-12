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

import com.axelor.apps.account.db.AccountingSituation;
import com.axelor.apps.account.db.Invoice;
import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.account.db.InvoicePayment;
import com.axelor.apps.account.db.PaymentCondition;
import com.axelor.apps.account.db.PaymentMode;
import com.axelor.apps.account.db.repo.InvoiceManagementRepository;
import com.axelor.apps.account.db.repo.InvoiceRepository;
import com.axelor.apps.account.exception.AccountExceptionMessage;
import com.axelor.apps.account.service.AccountingSituationService;
import com.axelor.apps.account.service.InvoiceVisibilityService;
import com.axelor.apps.account.service.IrrecoverableService;
import com.axelor.apps.account.service.app.AppAccountService;
import com.axelor.apps.account.service.invoice.InvoiceControlService;
import com.axelor.apps.account.service.invoice.InvoiceDomainService;
import com.axelor.apps.account.service.invoice.InvoiceFinancialDiscountService;
import com.axelor.apps.account.service.invoice.InvoiceLineGroupService;
import com.axelor.apps.account.service.invoice.InvoiceLineService;
import com.axelor.apps.account.service.invoice.InvoiceLineTaxGroupService;
import com.axelor.apps.account.service.invoice.InvoiceService;
import com.axelor.apps.account.service.invoice.InvoiceTermPfpService;
import com.axelor.apps.account.service.invoice.InvoiceTermService;
import com.axelor.apps.account.service.invoice.InvoiceToolService;
import com.axelor.apps.account.service.invoice.generator.CommunalServiceInvoiceGenerator;
import com.axelor.apps.account.service.invoice.print.InvoicePrintService;
import com.axelor.apps.account.service.payment.invoice.payment.InvoicePaymentCreateService;
import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.ResponseMessageType;
import com.axelor.apps.base.db.*;
import com.axelor.apps.base.db.repo.LocalizationRepository;
import com.axelor.apps.base.db.repo.PartnerRepository;
import com.axelor.apps.base.db.repo.ProductRepository;
import com.axelor.apps.base.db.repo.TraceBackRepository;
import com.axelor.apps.base.exceptions.BaseExceptionMessage;
import com.axelor.apps.base.service.*;
import com.axelor.apps.base.service.app.AppBaseService;
import com.axelor.apps.base.service.birt.template.BirtTemplateService;
import com.axelor.apps.base.service.exception.ErrorException;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.auth.db.User;
import com.axelor.common.ObjectUtils;
import com.axelor.db.JpaSecurity;
import com.axelor.db.Model;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import com.axelor.rpc.Criteria;
import com.axelor.utils.db.Wizard;
import com.axelor.utils.helpers.StringHelper;
import com.google.common.base.Function;
import com.google.common.base.Joiner;
import com.google.common.base.Strings;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.lang.invoke.MethodHandles;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class InvoiceController {

  @SuppressWarnings("unused")
  private final Logger logger = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Inject private EstateService estateService;

  @Inject private InvoiceService invoiceService;

  @Inject private CommunalServiceInvoiceGenerator invoiceGenerator;

  /*show estate invoice line*/
  public void showEstateInvoiceLines(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Invoice invoice = request.getContext().asType(Invoice.class);
    logger.info("Showing estate invoice lines for invoice ID: {}", invoice.getId());
    List<InvoiceLine> invoiceLineList = new ArrayList<>();
    List<Product> productList =
        Beans.get(ProductRepository.class)
            .findByIds(
                invoice.getEstateId().getTariff().stream()
                    .map(Product::getId)
                    .collect(Collectors.toList()));
    for (Product product : productList) {
      logger.info("Product: {}", product);
      InvoiceLine invoiceLine = new InvoiceLine();
      invoiceLine.setInvoice(invoice);
      invoiceLine.setProduct(product);
      Map<String, Object> productInformation = new HashMap<>();
      productInformation =
          Beans.get(InvoiceLineService.class).fillProductInformation(invoice, invoiceLine);
      String errorMsg = (String) productInformation.get("error");
      invoiceLineList.add(invoiceLine);
      if (!Strings.isNullOrEmpty(errorMsg)) {
        logger.warn(
            "Error in product information for invoice line ID: {}: {}",
            invoiceLine.getId(),
            errorMsg);
        response.setInfo(errorMsg);
      }
      logger.info("Invoice line: {}", invoiceLine);
    }
    invoice.setInvoiceLineList(invoiceLineList);
    response.setValues(invoice);
    logger.info("Estate invoice lines shown successfully for invoice ID: {}", invoice.getId());
  }

  /**
   * Fonction appeler par le bouton calculer
   *
   * @param request
   * @param response
   * @return
   */
  public void compute(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);

    try {
      invoice = Beans.get(InvoiceService.class).compute(invoice);
      response.setValues(invoice);
      logger.info("Invoice computed successfully for ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error computing invoice for ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void computeWithDebtsPenaltiesOverpayment(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);

    try {
      invoice = Beans.get(InvoiceService.class).computeWithDebtsPenaltiesOverpayment(invoice);
      response.setValues(invoice);
      logger.info(
          "Invoice with debts, penalties, and overpayment computed successfully for ID: {}",
          invoice.getId());
    } catch (Exception e) {
      logger.error(
          "Error computing invoice with debts, penalties, and overpayment for ID: {}",
          invoice.getId(),
          e);
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void getInTaxTotalFromInvoiceLine(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);

    List<InvoiceLine> invoiceLineList = invoice.getInvoiceLineList();

    try {
      invoice = Beans.get(InvoiceService.class).getInTaxTotalFromInvoiceLine(invoice);
      response.setValues(invoice);
      logger.info("In-tax total calculated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error calculating in-tax total for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  /**
   * Fonction appeler par le bouton valider
   *
   * @param request
   * @param response
   * @return
   */
  public void validate(ActionRequest request, ActionResponse response) throws AxelorException {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      // we have to inject TraceBackService to use non static methods
      logger.info("Validating invoice with ID: {}", invoice.getId());
      TraceBackService traceBackService = Beans.get(TraceBackService.class);
      long tracebackCount = traceBackService.countMessageTraceBack(invoice);
      Beans.get(InvoiceService.class).validate(invoice);
      response.setReload(true);
      logger.info("Invoice validated successfully for ID: {}", invoice.getId());

      if (traceBackService.countMessageTraceBack(invoice) > tracebackCount) {
        traceBackService
            .findLastMessageTraceBack(invoice)
            .ifPresent(
                traceback -> {
                  logger.warn("Traceback found after validation for invoice ID: {}", traceback);
                  response.setNotify(
                      String.format(
                          I18n.get(
                              com.axelor.message.exception.MessageExceptionMessage
                                  .SEND_EMAIL_EXCEPTION),
                          traceback.getMessage()));
                });
      }
    } catch (Exception e) {
      logger.error("Error validating invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Called from invoice form view, on clicking ventilate button. Call {@link
   * InvoiceService#ventilate(Invoice)}.
   *
   * @param request
   * @param response
   */
  public void ventilate(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      // we have to inject TraceBackService to use non static methods
      logger.info("Ventilating invoice ID: {}", invoice.getId());
      TraceBackService traceBackService = Beans.get(TraceBackService.class);
      long tracebackCount = traceBackService.countMessageTraceBack(invoice);
      Beans.get(InvoiceService.class).ventilate(invoice);
      response.setReload(true);
      logger.info("Invoice ventilated successfully for ID: {}", invoice.getId());

      if (traceBackService.countMessageTraceBack(invoice) > tracebackCount) {
        traceBackService
            .findLastMessageTraceBack(invoice)
            .ifPresent(
                traceback ->
                    response.setNotify(
                        String.format(
                            I18n.get(
                                com.axelor.message.exception.MessageExceptionMessage
                                    .SEND_EMAIL_EXCEPTION),
                            traceback.getMessage())));
      }
    } catch (Exception e) {
      logger.error("Error ventilating invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Called by the validate button, if the ventilation is skipped in invoice config
   *
   * @param request
   * @param response
   */
  public void validateAndVentilate(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      // we have to inject TraceBackService to use non static methods
      logger.info("Validating and ventilating invoice ID: {}", invoice.getId());
      TraceBackService traceBackService = Beans.get(TraceBackService.class);
      long tracebackCount = traceBackService.countMessageTraceBack(invoice);
      Beans.get(InvoiceService.class).validateAndVentilate(invoice);
      response.setReload(true);
      logger.info("Invoice validated and ventilated successfully for ID: {}", invoice.getId());

      if (traceBackService.countMessageTraceBack(invoice) > tracebackCount) {
        traceBackService
            .findLastMessageTraceBack(invoice)
            .ifPresent(
                traceback ->
                    response.setNotify(
                        String.format(
                            I18n.get(
                                com.axelor.message.exception.MessageExceptionMessage
                                    .SEND_EMAIL_EXCEPTION),
                            traceback.getMessage())));
      }
    } catch (Exception e) {
      logger.error("Error validating and ventilating invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Passe l'état de la facture à "annulée"
   *
   * @param request
   * @param response
   * @throws AxelorException
   */
  public void cancel(ActionRequest request, ActionResponse response) throws AxelorException {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());
    try {
      logger.info("Cancelling invoice ID: {}", invoice.getId());
      Beans.get(InvoiceService.class).cancel(invoice);
      response.setInfo(I18n.get(AccountExceptionMessage.INVOICE_1));
      response.setReload(true);
      logger.info("Invoice cancelled successfully for ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error cancelling invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void validateInvoiceTermsBeforeSave(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      InvoiceTermService invoiceTermService = Beans.get(InvoiceTermService.class);

      logger.info("Validating invoice terms before saving for invoice ID: {}", invoice.getId());

      if (invoiceTermService.checkInvoiceTermCreationConditions(invoice)) {
        response.setError(
            I18n.get(AccountExceptionMessage.INVOICE_INVOICE_TERM_CREATION_PROHIBITED));
        logger.warn("Invoice term creation prohibited for invoice ID: {}", invoice.getId());
        return;
      }
      if (invoiceTermService.checkIfThereIsDeletedHoldbackInvoiceTerms(invoice)) {
        response.setError(
            I18n.get(AccountExceptionMessage.INVOICE_INVOICE_TERM_HOLD_BACK_DELETION_PROHIBITED));
        logger.warn(
            "Invoice term holdback deletion prohibited for invoice ID: {}", invoice.getId());
        return;
      }
      if (invoiceTermService.checkInvoiceTermDeletionConditions(invoice)) {
        response.setError(
            I18n.get(AccountExceptionMessage.INVOICE_INVOICE_TERM_DELETION_PROHIBITED));
        logger.warn("Invoice term deletion prohibited for invoice ID: {}", invoice.getId());
        return;
      }
      if (invoiceTermService.checkIfCustomizedInvoiceTerms(invoice)) {
        if (!invoiceTermService.checkInvoiceTermsSum(invoice)) {
          response.setError(I18n.get(AccountExceptionMessage.INVOICE_INVOICE_TERM_AMOUNT_MISMATCH));
          logger.warn("Invoice term amount mismatch for invoice ID: {}", invoice.getId());
          return;
        }
        if (!invoiceTermService.checkInvoiceTermsPercentageSum(invoice)) {
          response.setError(
              I18n.get(AccountExceptionMessage.INVOICE_INVOICE_TERM_PERCENTAGE_MISMATCH));
          logger.warn("Invoice term percentage mismatch for invoice ID: {}", invoice.getId());
          return;
        }
      }
      logger.info(
          "Invoice terms validated successfully before saving for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error(
          "Error validating invoice terms before saving for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void computeInvoiceTerms(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Computing invoice terms for invoice ID: {}", invoice.getId());

      if (invoice.getPaymentCondition() == null
          || CollectionUtils.isEmpty(invoice.getInvoiceLineList())) {
        if (invoice.getInvoiceTermList() != null) {
          invoice.getInvoiceTermList().clear();
        } else {
          invoice.setInvoiceTermList(new ArrayList<>());
        }

        response.setValues(invoice);
        return;
      }

      InvoiceTermService invoiceTermService = Beans.get(InvoiceTermService.class);
      if (invoice.getStatusSelect() == InvoiceRepository.STATUS_VENTILATED
          || invoiceTermService.checkIfCustomizedInvoiceTerms(invoice)) {
        return;
      }

      invoice = invoiceTermService.computeInvoiceTerms(invoice);
      if (invoice != null) {
        response.setValues(invoice);
      } else {
        response.setValue("invoiceTermList", null);
      }
      logger.info("Invoice terms computed successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error computing invoice terms for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void computeInvoiceTermsDueDates(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Computing invoice terms due dates for invoice ID: {}", invoice.getId());
      InvoiceTermService invoiceTermService = Beans.get(InvoiceTermService.class);
      if (CollectionUtils.isEmpty(invoice.getInvoiceTermList())
          || invoiceTermService.checkIfCustomizedInvoiceTerms(invoice)) {
        return;
      }
      if (InvoiceToolService.isPurchase(invoice)) {
        if (invoice.getOriginDate() != null) {
          invoice = invoiceTermService.setDueDates(invoice, invoice.getOriginDate());
        } else {
          invoice =
              invoiceTermService.setDueDates(
                  invoice, Beans.get(AppBaseService.class).getTodayDate(invoice.getCompany()));
        }
      } else {
        if (invoice.getInvoiceDate() != null) {
          invoice = invoiceTermService.setDueDates(invoice, invoice.getInvoiceDate());
        } else {
          invoice =
              invoiceTermService.setDueDates(
                  invoice, Beans.get(AppBaseService.class).getTodayDate(invoice.getCompany()));
        }
      }
      response.setValue("invoiceTermList", invoice.getInvoiceTermList());
      logger.info(
          "Invoice terms due dates computed successfully for invoice ID: {}", invoice.getId());

    } catch (Exception e) {
      logger.error(
          "Error computing invoice terms due dates for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Function returning both the paymentMode and the paymentCondition
   *
   * @param request
   * @param response
   */
  public void fillPaymentModeAndCondition(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Filling payment mode and condition for invoice ID: {}", invoice.getId());
      if (invoice.getOperationTypeSelect() == null || invoice.getOperationTypeSelect() == 0) {
        logger.warn("Operation type select is null or zero for invoice ID: {}", invoice.getId());

        return;
      }
      PaymentMode paymentMode = InvoiceToolService.getPaymentMode(invoice);
      PaymentCondition paymentCondition = InvoiceToolService.getPaymentCondition(invoice);
      response.setValue("paymentMode", paymentMode);
      response.setValue("paymentCondition", paymentCondition);

      logger.info(
          "Payment mode and condition filled successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error(
          "Error filling payment mode and condition for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void checkNotImputedRefunds(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      logger.info("Checking not imputed refunds for invoice ID: {}", invoice.getId());
      String msg = Beans.get(InvoiceService.class).checkNotImputedRefunds(invoice);
      if (msg != null) {
        response.setInfo(msg);
        logger.warn("Not imputed refunds found for invoice ID: {}", invoice.getId());
      } else {
        logger.info("No not imputed refunds found for invoice ID: {}", invoice.getId());
      }
    } catch (AxelorException e) {
      logger.error("Error checking not imputed refunds for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void checkNotLetteredAdvancePaymentMoveLines(
      ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      logger.info(
          "Checking not lettered advance payment move lines for invoice ID: {}", invoice.getId());
      String msg = Beans.get(InvoiceService.class).checkNotLetteredAdvancePaymentMoveLines(invoice);
      if (msg != null) {
        response.setInfo(msg);
        logger.warn(
            "Not lettered advance payment move lines found for invoice ID: {}", invoice.getId());
      } else {
        logger.info(
            "No not lettered advance payment move lines found for invoice ID: {}", invoice.getId());
      }
    } catch (AxelorException e) {
      logger.error(
          "Error checking not lettered advance payment move lines for invoice ID: {}",
          invoice.getId(),
          e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Fonction appeler par le bouton générer un avoir.
   *
   * @param request
   * @param response
   */
  public void createRefund(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);

    try {
      logger.info("Creating refund for invoice ID: {}", invoice.getId());

      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());
      Invoice refund = Beans.get(InvoiceService.class).createRefund(invoice);
      response.setReload(true);
      response.setNotify(I18n.get(AccountExceptionMessage.INVOICE_2));

      int refundType =
          invoice.getOperationTypeSelect() == InvoiceRepository.OPERATION_TYPE_SUPPLIER_PURCHASE
              ? InvoiceRepository.OPERATION_TYPE_SUPPLIER_REFUND
              : InvoiceRepository.OPERATION_TYPE_CLIENT_REFUND;

      response.setView(
          ActionView.define(
                  String.format(
                      I18n.get(AccountExceptionMessage.INVOICE_4), invoice.getInvoiceId()))
              .model(Invoice.class.getName())
              .add("form", "invoice-form")
              .add("grid", "invoice-grid")
              .param("search-filters", "customer-invoices-filters")
              .param("forceTitle", "true")
              .context("_showRecord", refund.getId().toString())
              .context("_operationTypeSelect", refundType)
              .domain("self.originalInvoice.id = " + invoice.getId())
              .map());
      logger.info("Refund created successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error creating refund for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void usherProcess(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      logger.info("Processing usher for invoice ID: {}", invoice.getId());
      Beans.get(InvoiceService.class).usherProcess(invoice);
      logger.info("Usher process completed successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error processing usher for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void passInIrrecoverable(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      logger.info("Passing invoice to irrecoverable for ID: {}", invoice.getId());
      Beans.get(IrrecoverableService.class).passInIrrecoverable(invoice, true);
      response.setReload(true);
      logger.info("Invoice passed to irrecoverable successfully for ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error passing invoice to irrecoverable for ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void notPassInIrrecoverable(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

    try {
      logger.info("Not passing invoice to irrecoverable for ID: {}", invoice.getId());
      Beans.get(IrrecoverableService.class).notPassInIrrecoverable(invoice);
      response.setReload(true);
      logger.info("Invoice not passed to irrecoverable successfully for ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error not passing invoice to irrecoverable for ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /** Method to generate invoice as a Pdf */
  @SuppressWarnings("unchecked")
  public void showInvoice(ActionRequest request, ActionResponse response) {
    Context context = request.getContext();
    String fileLink;
    String title;

    try {
      if (!ObjectUtils.isEmpty(request.getContext().get("_ids"))) {
        List<Long> ids =
            (List)
                (((List) context.get("_ids"))
                    .stream()
                        .filter(ObjectUtils::notEmpty)
                        .map(input -> Long.parseLong(input.toString()))
                        .collect(Collectors.toList()));
        logger.info("Printing invoices for IDs: {}", ids);
        fileLink = Beans.get(InvoicePrintService.class).printInvoices(ids);
        title = I18n.get("Invoices");
      } else if ((context.get("_invoiceId") != null || context.get("id") != null)
          && (Wizard.class.equals(context.getContextClass())
              || Invoice.class.equals(context.getContextClass()))) {
        String format = context.get("format") != null ? context.get("format").toString() : "pdf";
        Integer reportType =
            context.get("reportType") != null
                ? Integer.parseInt(context.get("reportType").toString())
                : null;

        Map localizationMap =
            reportType != null
                    && (reportType == 1 || reportType == 3)
                    && context.get("localization") != null
                ? (Map<String, Object>) request.getContext().get("localization")
                : null;
        String localizationCode =
            localizationMap != null && localizationMap.get("id") != null
                ? Beans.get(LocalizationRepository.class)
                    .find(Long.parseLong(localizationMap.get("id").toString()))
                    .getCode()
                : null;

        Object exactInvoiceId = context.get("_invoiceId");
        if (exactInvoiceId == null) {
          exactInvoiceId = context.get("id");
        }

        fileLink =
            Beans.get(InvoicePrintService.class)
                .printInvoice(
                    Beans.get(InvoiceRepository.class)
                        .find(Long.parseLong(exactInvoiceId.toString())),
                    false,
                    format,
                    reportType,
                    localizationCode);
        title = I18n.get("Invoice");
      } else {
        throw new AxelorException(
            TraceBackRepository.CATEGORY_MISSING_FIELD,
            I18n.get(AccountExceptionMessage.INVOICE_3));
      }
      response.setView(ActionView.define(title).add("html", fileLink).map());
      logger.info("Invoice generated and shown successfully for ID: {}", context.get("_invoiceId"));
    } catch (Exception e) {
      logger.error("Error generating and showing invoice for ID: {}", context.get("_invoiceId"), e);
      TraceBackService.trace(response, e);
    }
  }

  public void regenerateAndShowInvoice(ActionRequest request, ActionResponse response) {
    Context context = request.getContext();
    Invoice invoice =
        Beans.get(InvoiceRepository.class)
            .find(Long.parseLong(context.get("_invoiceId").toString()));
    Integer reportType =
        context.get("reportType") != null
            ? Integer.parseInt(context.get("reportType").toString())
            : null;

    try {
      response.setCanClose(true);
      response.setView(
          ActionView.define(I18n.get("Invoice"))
              .add(
                  "html",
                  Beans.get(InvoicePrintService.class)
                      .printInvoice(invoice, true, "pdf", reportType, null))
              .map());
      logger.info("Invoice regenerated and shown successfully for ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error regenerating and showing invoice for ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  protected String buildMassMessage(int doneCount, int errorCount) {
    StringBuilder sb = new StringBuilder();
    sb.append(
        String.format(
            I18n.get(
                BaseExceptionMessage.ABSTRACT_BATCH_DONE_SINGULAR,
                BaseExceptionMessage.ABSTRACT_BATCH_DONE_PLURAL,
                doneCount),
            doneCount));
    sb.append(" ");
    sb.append(
        String.format(
            I18n.get(
                BaseExceptionMessage.ABSTRACT_BATCH_ANOMALY_SINGULAR,
                BaseExceptionMessage.ABSTRACT_BATCH_ANOMALY_PLURAL,
                errorCount),
            errorCount));
    return sb.toString();
  }

  protected void massProcess(
      ActionRequest request,
      ActionResponse response,
      Function<Collection<? extends Number>, Pair<Integer, Integer>> function) {

    try {
      @SuppressWarnings("unchecked")
      List<Number> ids = (List<Number>) request.getContext().get("_ids");

      if (ObjectUtils.isEmpty(ids)) {
        response.setError(BaseExceptionMessage.RECORD_NONE_SELECTED);
        logger.warn("No records selected for mass processing");
        return;
      }

      Pair<Integer, Integer> massCount = function.apply(ids);

      String message = buildMassMessage(massCount.getLeft(), massCount.getRight());
      response.setInfo(message);
      logger.info("Mass process completed with message: {}", message);
    } catch (Exception e) {
      logger.error("Error in mass processing", e);
      TraceBackService.trace(response, e);
    } finally {
      response.setReload(true);
    }
  }

  public void massValidation(ActionRequest request, ActionResponse response) {
    try {
      logger.info("Starting mass validation");
      Function<Collection<? extends Number>, Pair<Integer, Integer>> function;

      if (Beans.get(AppAccountService.class).getAppInvoice().getIsVentilationSkipped()) {
        function = Beans.get(InvoiceService.class)::massValidateAndVentilate;
      } else {
        function = Beans.get(InvoiceService.class)::massValidate;
      }

      massProcess(request, response, function);
      logger.info("Mass validation completed successfully");
    } catch (Exception e) {
      logger.error("Error during mass validation", e);
      TraceBackService.trace(response, e);
    }
  }

  public void massVentilation(ActionRequest request, ActionResponse response) {
    try {
      logger.info("Starting mass ventilation");
      massProcess(request, response, Beans.get(InvoiceService.class)::massVentilate);
      logger.info("Mass ventilation completed successfully");
    } catch (Exception e) {
      logger.error("Error during mass ventilation", e);
      TraceBackService.trace(response, e);
    }
  }

  public void computeAddressStr(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    logger.info("Computing address string for invoice ID: {}", invoice.getId());
    response.setValue(
        "addressStr", Beans.get(AddressService.class).computeAddressStr(invoice.getAddress()));
  }

  public void computeDeliveryAddressStr(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    logger.info("Computing delivery address string for invoice ID: {}", invoice.getId());
    response.setValue(
        "deliveryAddressStr",
        Beans.get(AddressService.class).computeAddressStr(invoice.getDeliveryAddress()));
  }

  /**
   * Called on load and in partner, company or payment mode change. Fill the bank details with a
   * default value.
   *
   * @param request
   * @param response
   * @throws AxelorException
   */
  public void fillCompanyBankDetails(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Invoice invoice = request.getContext().asType(Invoice.class);
    PaymentMode paymentMode = invoice.getPaymentMode();
    Company company = invoice.getCompany();
    Partner partner = invoice.getPartner();

    if (company == null) {
      logger.warn("Company is null for invoice ID: {}", invoice.getId());
      return;
    }
    if (partner != null) {
      partner = Beans.get(PartnerRepository.class).find(partner.getId());
    }
    BankDetails defaultBankDetails =
        Beans.get(BankDetailsService.class)
            .getDefaultCompanyBankDetails(
                company, paymentMode, partner, invoice.getOperationTypeSelect());
    logger.info("Default bank details set for invoice ID: {}", invoice.getId());
    response.setValue("companyBankDetails", defaultBankDetails);
  }

  /**
   * Called on load and on new, create the domain for the field {@link
   * Invoice#advancePaymentInvoiceSet}
   *
   * @param request
   * @param response
   */
  public void fillAdvancePaymentInvoiceSetDomain(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Filling advance payment invoice set domain for invoice ID: {}", invoice.getId());
      String domain = Beans.get(InvoiceService.class).createAdvancePaymentInvoiceSetDomain(invoice);
      response.setAttr("advancePaymentInvoiceSet", "domain", domain);
      logger.info(
          "Advance payment invoice set domain filled successfully for invoice ID: {}",
          invoice.getId());
    } catch (Exception e) {
      logger.error(
          "Error filling advance payment invoice set domain for invoice ID: {}",
          invoice.getId(),
          e);
      TraceBackService.trace(e);
      response.setError(e.getMessage());
    }
  }

  /**
   * Called on partner and currency change, fill the domain of the field {@link
   * Invoice#advancePaymentInvoiceSet} with default values. The default values are every invoices
   * found in the domain.
   *
   * @param request
   * @param response
   */
  public void fillAdvancePaymentInvoiceSet(ActionRequest request, ActionResponse response) {

    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Filling advance payment invoice set for invoice ID: {}", invoice.getId());
      Set<Invoice> invoices =
          Beans.get(InvoiceService.class).getDefaultAdvancePaymentInvoice(invoice);
      response.setValue("advancePaymentInvoiceSet", invoices);
      logger.info(
          "Advance payment invoice set filled successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error(
          "Error filling advance payment invoice set for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  /**
   * set default value for automatic invoice printing
   *
   * @param request
   * @param response
   * @throws AxelorException
   */
  public void setDefaultMail(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    Company company = invoice.getCompany();
    Partner partner = invoice.getPartner();
    if (company != null && partner != null) {
      logger.info("Setting default mail for invoice ID: {}", invoice.getId());
      AccountingSituation accountingSituation =
          Beans.get(AccountingSituationService.class).getAccountingSituation(partner, company);
      if (accountingSituation != null) {
        response.setValue("invoiceAutomaticMail", accountingSituation.getInvoiceAutomaticMail());
        response.setValue(
            "invoiceMessageTemplate", accountingSituation.getInvoiceMessageTemplate());
        response.setValue(
            "invoiceAutomaticMailOnValidate",
            accountingSituation.getInvoiceAutomaticMailOnValidate());
        response.setValue(
            "invoiceMessageTemplateOnValidate",
            accountingSituation.getInvoiceMessageTemplateOnValidate());
        logger.info("Default mail set successfully for invoice ID: {}", invoice.getId());
      }
    }
  }

  /**
   * Called on trading name change. Set the default value for {@link Invoice#printingSettings}
   *
   * @param request
   * @param response
   */
  public void fillDefaultPrintingSettings(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Filling default printing settings for invoice ID: {}", invoice.getId());
      response.setValue(
          "printingSettings",
          Beans.get(TradingNameService.class)
              .getDefaultPrintingSettings(invoice.getTradingName(), invoice.getCompany()));
      logger.info(
          "Default printing settings filled successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Called from invoice form view on partner change. Get the default price list for the invoice.
   * Call {@link PartnerPriceListService#getDefaultPriceList(Partner, int)}.
   *
   * @param request
   * @param response
   */
  public void fillPriceList(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      Partner partner = invoice.getPartner();
      logger.info("Filling price list for invoice ID: {}", invoice.getId());
      if (partner == null) {
        response.setValue("priceList", null);
        logger.warn("No partner found for invoice ID: {}", invoice.getId());
        return;
      }
      int priceListTypeSelect = Beans.get(InvoiceService.class).getPurchaseTypeOrSaleType(invoice);
      response.setValue(
          "priceList",
          Beans.get(PartnerPriceListService.class)
              .getDefaultPriceList(partner, priceListTypeSelect));
      logger.info("Price list filled successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  /**
   * Called from invoice view on price list select. Call {@link
   * PartnerPriceListService#getPriceListDomain(Partner, int)}.
   *
   * @param request
   * @param response
   */
  public void changePriceListDomain(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      int priceListTypeSelect = Beans.get(InvoiceService.class).getPurchaseTypeOrSaleType(invoice);
      logger.info("Changing price list domain for invoice ID: {}", invoice.getId());
      String domain =
          Beans.get(PartnerPriceListService.class)
              .getPriceListDomain(invoice.getPartner(), priceListTypeSelect);
      response.setAttr("priceList", "domain", domain);
      logger.info("Price list domain changed successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void massPaymentOnSupplierInvoices(ActionRequest request, ActionResponse response) {
    try {
      Context context = request.getContext();

      if (!ObjectUtils.isEmpty(context.get("_ids"))) {
        List<Long> invoiceIdList =
            (List)
                (((List) context.get("_ids"))
                    .stream()
                        .filter(ObjectUtils::notEmpty)
                        .map(input -> Long.parseLong(input.toString()))
                        .collect(Collectors.toList()));
        logger.info("Processing mass payment on supplier invoices for IDs: {}", invoiceIdList);

        List<Long> invoiceToPay =
            Beans.get(InvoicePaymentCreateService.class).getInvoiceIdsToPay(invoiceIdList);

        if (invoiceToPay.isEmpty()) {
          response.setError(I18n.get(AccountExceptionMessage.INVOICE_NO_INVOICE_TO_PAY));
          logger.warn("No invoices to pay found for the selected IDs");
        }

        response.setView(
            ActionView.define(I18n.get("Register a mass payment"))
                .model(InvoicePayment.class.getName())
                .add("form", "invoice-payment-mass-form")
                .param("popup", "reload")
                .param("show-toolbar", "false")
                .param("show-confirm", "false")
                .param("popup-save", "false")
                .param("forceEdit", "true")
                .context("_invoices", invoiceToPay)
                .map());
        logger.info("Mass payment on supplier invoices processed successfully");
      }
    } catch (Exception e) {
      logger.error("Error processing mass payment on supplier invoices", e);
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void checkPartnerBankDetailsList(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    logger.info("Checking partner bank details list for invoice ID: {}", invoice.getId());
    response.setAttr(
        "$partnerBankDetailsListWarning",
        "hidden",
        Beans.get(InvoiceService.class).checkPartnerBankDetailsList(invoice));
  }

  public void refusalToPay(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Processing refusal to pay for invoice ID: {}", invoice.getId());
      Beans.get(InvoiceService.class)
          .refusalToPay(
              Beans.get(InvoiceRepository.class).find(invoice.getId()),
              invoice.getReasonOfRefusalToPay(),
              invoice.getReasonOfRefusalToPayStr());
      response.setCanClose(true);
      logger.info("Refusal to pay processed successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void setPfpValidatorUser(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Setting PFP validator user for invoice ID: {}", invoice.getId());
      response.setValue(
          "pfpValidatorUser",
          Beans.get(InvoiceTermService.class)
              .getPfpValidatorUser(invoice.getPartner(), invoice.getCompany()));
      logger.info("PFP validator user set successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void setPfpValidatorUserDomain(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Setting PFP validator user domain for invoice ID: {}", invoice.getId());
      response.setAttr(
          "pfpValidatorUser",
          "domain",
          Beans.get(InvoiceTermService.class)
              .getPfpValidatorUserDomain(invoice.getPartner(), invoice.getCompany()));
      logger.info("PFP validator user domain set successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void hideSendEmailPfpBtn(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    logger.info("Hiding send email PFP button for invoice ID: {}", invoice.getId());
    if (invoice.getPfpValidatorUser() == null) {
      return;
    }
    response.setAttr(
        "$isSelectedPfpValidatorEqualsPartnerPfpValidator",
        "value",
        Beans.get(InvoiceService.class).isSelectedPfpValidatorEqualsPartnerPfpValidator(invoice));
  }

  public void getInvoicePartnerDomain(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      Company company = invoice.getCompany();
      List<InvoiceLine> invoiceLineList = invoice.getInvoiceLineList();
      int invoiceTypeSelect = Beans.get(InvoiceService.class).getPurchaseTypeOrSaleType(invoice);

      logger.info("Getting invoice partner domain for invoice ID: {}", invoice.getId());

      String domain =
          Beans.get(InvoiceDomainService.class)
              .getPartnerBaseDomain(company, invoice, invoiceTypeSelect);

      if (!(invoiceLineList == null || invoiceLineList.isEmpty())) {
        domain =
            Beans.get(PricedOrderDomainService.class)
                .getPartnerDomain(invoice, domain, invoiceTypeSelect);
      }

      response.setAttr("partner", "domain", domain);
      logger.info("Invoice partner domain set successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkDuplicateInvoice(ActionRequest request, ActionResponse response) {
    try {

      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Checking for duplicate invoice for ID: {}", invoice.getId());
      if (invoice != null) {
        Boolean isDuplicate = Beans.get(InvoiceControlService.class).isDuplicate(invoice);
        response.setAttr("$duplicateInvoiceNbrSameYear", "hidden", !isDuplicate);
        response.setAttr("$duplicateInvoiceNbrSameYear", "value", isDuplicate);

        if (isDuplicate) {
          response.setAttr("$supplierInvoiceNbStatic", "value", invoice.getSupplierInvoiceNb());
          logger.warn("Duplicate invoice found for ID: {}", invoice.getId());
        }
      } else {
        logger.info("No duplicate invoice found for ID: {}", invoice.getId());
      }

    } catch (Exception e) {
      TraceBackService.trace(e);
    }
  }

  /**
   * Called from invoice form view upon changing the fiscalPosition Updates taxLine, taxEquiv and
   * prices by calling {@link InvoiceLineService#fillProductInformation(Invoice, InvoiceLine)} and
   * {@link InvoiceLineService#compute(Invoice, InvoiceLine)}
   *
   * @param request
   * @param response
   */
  public void updateLinesAfterFiscalPositionChange(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info(
          "Updating lines after fiscal position change for invoice ID: {}", invoice.getId());
      if (invoice.getInvoiceLineList() != null) {
        Beans.get(InvoiceLineService.class).updateLinesAfterFiscalPositionChange(invoice);
      }
      response.setValue("invoiceLineList", invoice.getInvoiceLineList());
      logger.info(
          "Lines updated successfully after fiscal position change for invoice ID: {}",
          invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void applyCutOffDates(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      InvoiceService invoiceService = Beans.get(InvoiceService.class);

      logger.info("Applying cut-off dates for invoice ID: {}", invoice.getId());

      LocalDate cutOffStartDate =
          LocalDate.parse((String) request.getContext().get("cutOffStartDate"));
      LocalDate cutOffEndDate = LocalDate.parse((String) request.getContext().get("cutOffEndDate"));

      if (invoiceService.checkManageCutOffDates(invoice)) {
        invoiceService.applyCutOffDates(invoice, cutOffStartDate, cutOffEndDate);

        response.setValue("invoiceLineList", invoice.getInvoiceLineList());
        logger.info("Cut-off dates applied successfully for invoice ID: {}", invoice.getId());
      } else {
        response.setInfo(I18n.get(AccountExceptionMessage.NO_CUT_OFF_TO_APPLY));
        logger.warn("No cut-off dates to apply for invoice ID: {}", invoice.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void setPaymentVisibility(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      User user = request.getUser();
      InvoiceVisibilityService invoiceVisibilityService = Beans.get(InvoiceVisibilityService.class);
      boolean paymentBtnVisible = invoiceVisibilityService.isPaymentButtonVisible(invoice);
      boolean paymentVouchersStatus = invoiceVisibilityService.getPaymentVouchersStatus(invoice);

      logger.info("Setting payment visibility for invoice ID: {}", invoice.getId());

      response.setAttr(
          "passedForPaymentValidationBtn",
          "hidden",
          !invoiceVisibilityService.isPfpButtonVisible(invoice, user, true));

      response.setAttr(
          "refusalToPayBtn",
          "hidden",
          !invoiceVisibilityService.isPfpButtonVisible(invoice, user, false));

      response.setAttr(
          "addPaymentBtn",
          "hidden",
          (paymentBtnVisible) ? paymentVouchersStatus : !paymentBtnVisible);

      response.setAttr(
          "registerPaymentBtn",
          "hidden",
          (paymentBtnVisible) ? !paymentVouchersStatus : !paymentBtnVisible);

      response.setAttr(
          "pfpValidatorUser", "hidden", !invoiceVisibilityService.isValidatorUserVisible(invoice));

      response.setAttr(
          "decisionPfpTakenDateTime",
          "hidden",
          !invoiceVisibilityService.isDecisionPfpVisible(invoice));

      response.setAttr(
          "sendPfpNotifyEmailBtn",
          "hidden",
          !invoiceVisibilityService.isSendNotifyVisible(invoice));

      response.setValue("$paymentVouchersOnInvoice", paymentBtnVisible);

      logger.info("Payment visibility set successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void validatePfp(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Validating PFP for invoice ID: {}", invoice.getId());
      Beans.get(InvoiceService.class).validatePfp(invoice.getId());
      response.setReload(true);
      logger.info("PFP validated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void updateUnpaidInvoiceTerms(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);

      logger.info("Updating unpaid invoice terms for invoice ID: {}", invoice.getId());

      Beans.get(InvoiceService.class).updateUnpaidInvoiceTerms(invoice);

      response.setValue("invoiceTermList", invoice.getInvoiceTermList());
      logger.info("Unpaid invoice terms updated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void showCustomerInvoiceLines(ActionRequest request, ActionResponse response) {
    try {
      String idList =
          StringHelper.getIdListString(request.getCriteria().createQuery(Invoice.class).fetch());
      logger.info("Showing customer invoice lines for ID list: {}", idList);
      response.setView(
          ActionView.define(I18n.get("Customer Invoice Line"))
              .model(InvoiceLine.class.getName())
              .add("grid", "invoice-line-menu-grid")
              .add("form", "invoice-line-menu-form")
              .param("search-filters", "invoice-line-filters")
              .domain(
                  "self.invoice.operationTypeSelect in (3,4) AND self.invoice.id in ("
                      + idList
                      + ")")
              .map());
      logger.info("Customer invoice lines shown successfully for ID list: {}", idList);
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkInvoiceLinesAnalyticDistribution(
      ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

      logger.info(
          "Checking invoice lines analytic distribution for invoice ID: {}", invoice.getId());

      if (!Beans.get(InvoiceService.class).checkInvoiceLinesAnalyticDistribution(invoice)) {
        response.setError(I18n.get(AccountExceptionMessage.INVOICE_WRONG_ANALYTIC_DISTRIBUTION));
        logger.warn("Wrong analytic distribution found for invoice ID: {}", invoice.getId());
      } else {
        logger.info(
            "Invoice lines analytic distribution is correct for invoice ID: {}", invoice.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkInvoiceLinesCutOffDates(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

      logger.info("Checking invoice lines cut-off dates for invoice ID: {}", invoice.getId());

      if (Beans.get(AppAccountService.class).getAppAccount().getManageCutOffPeriod()
          && !Beans.get(InvoiceService.class).checkInvoiceLinesCutOffDates(invoice)) {
        response.setError(I18n.get(AccountExceptionMessage.INVOICE_MISSING_CUT_OFF_DATE));
        logger.warn("Missing cut-off dates for invoice lines in invoice ID: {}", invoice.getId());
      } else {
        logger.info("Invoice lines cut-off dates are correct for invoice ID: {}", invoice.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void checkInvoiceTerms(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

      logger.info("Checking invoice terms for invoice ID: {}", invoice.getId());

      if (!Beans.get(InvoiceService.class).checkInvoiceTerms(invoice)) {
        throw new AxelorException(
            TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
            I18n.get(AccountExceptionMessage.RECONCILE_NO_AVAILABLE_INVOICE_TERM));
      } else {
        logger.info("Invoice terms are correct for invoice ID: {}", invoice.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(e);
      response.setError(e.getLocalizedMessage());
    }
  }

  public void showSupplierInvoiceLines(ActionRequest request, ActionResponse response) {
    try {
      String idList =
          StringHelper.getIdListString(request.getCriteria().createQuery(Invoice.class).fetch());
      logger.info("Showing supplier invoice lines for ID list: {}", idList);
      response.setView(
          ActionView.define(I18n.get("Supplier Invoice Line"))
              .model(InvoiceLine.class.getName())
              .add("grid", "invoice-line-menu-grid")
              .add("form", "invoice-line-menu-form")
              .param("search-filters", "invoice-line-filters")
              .domain(
                  "self.invoice.operationTypeSelect in (1,2) AND self.invoice.id in ("
                      + idList
                      + ")")
              .map());
      logger.info("Supplier invoice lines shown successfully for ID list: {}", idList);
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void roundInvoiceTermPercentages(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());
      logger.info("Rounding invoice term percentages for invoice ID: {}", invoice.getId());
      Beans.get(InvoiceTermService.class)
          .roundPercentages(invoice.getInvoiceTermList(), invoice.getInTaxTotal());
      logger.info(
          "Invoice term percentages rounded successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void updateInvoiceTerms(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      logger.info("Updating invoice terms parent fields for invoice ID: {}", invoice.getId());
      Beans.get(InvoiceService.class).updateInvoiceTermsParentFields(invoice);
      response.setValues(invoice);
      logger.info(
          "Invoice terms parent fields updated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void updateInvoiceTermPaymentMode(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      InvoiceTermService invoiceTermService = Beans.get(InvoiceTermService.class);

      logger.info("Updating invoice term payment mode for invoice ID: {}", invoice.getId());

      invoice.getInvoiceTermList().stream()
          .filter(invoiceTermService::isNotReadonly)
          .forEach(it -> it.setPaymentMode(invoice.getPaymentMode()));

      response.setValue("invoiceTermList", invoice.getInvoiceTermList());
      logger.info(
          "Invoice term payment mode updated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void updateInvoiceTermBankDetails(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);

      logger.info("Updating invoice term bank details for invoice ID: {}", invoice.getId());

      if (Beans.get(AppAccountService.class).getAppAccount().getAllowMultiInvoiceTerms()
          || CollectionUtils.isEmpty(invoice.getInvoiceTermList())
          || !Beans.get(InvoiceTermService.class)
              .isNotReadonly(invoice.getInvoiceTermList().get(0))) {
        return;
      }

      invoice.getInvoiceTermList().get(0).setBankDetails(invoice.getBankDetails());
      response.setValue("invoiceTermList", invoice.getInvoiceTermList());
      logger.info(
          "Invoice term bank details updated successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void checkMultiCurrency(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);

      logger.info("Checking multi-currency for invoice ID: {}", invoice.getId());

      if (invoice.getPartner() != null
          && invoice.getPartner().getFinancialDiscount() != null
          && InvoiceToolService.isMultiCurrency(invoice)) {
        String partnerType =
            InvoiceToolService.isPurchase(invoice) ? I18n.get("Supplier") : I18n.get("Customer");

        response.setInfo(
            String.format(
                I18n.get(AccountExceptionMessage.INVOICE_MULTI_CURRENCY_FINANCIAL_DISCOUNT_PARTNER),
                partnerType.toLowerCase()));
        logger.warn(
            "Multi-currency financial discount detected for invoice ID: {}", invoice.getId());
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void updateFinancialDiscount(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      InvoiceFinancialDiscountService invoiceFinancialDiscountService =
          Beans.get(InvoiceFinancialDiscountService.class);

      logger.info("Updating financial discount for invoice ID: {}", invoice.getId());

      invoiceFinancialDiscountService.setFinancialDiscountInformations(invoice);
      invoiceFinancialDiscountService.updateFinancialDiscount(invoice);

      response.setValue("invoiceTermList", invoice.getInvoiceTermList());
      response.setValue("financialDiscount", invoice.getFinancialDiscount());
      response.setValue("legalNotice", invoice.getLegalNotice());
      response.setValue("financialDiscountRate", invoice.getFinancialDiscountRate());
      response.setValue("financialDiscountTotalAmount", invoice.getFinancialDiscountTotalAmount());
      response.setValue(
          "remainingAmountAfterFinDiscount", invoice.getRemainingAmountAfterFinDiscount());
      response.setValue(
          "financialDiscountDeadlineDate", invoice.getFinancialDiscountDeadlineDate());

      logger.info("Financial discount updated successfully for invoice ID: {}", invoice.getId());

    } catch (Exception e) {
      TraceBackService.trace(response, e, ResponseMessageType.ERROR);
    }
  }

  public void generatePfpPartialTerms(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      invoice = Beans.get(InvoiceRepository.class).find(invoice.getId());

      logger.info("Generating PFP partial terms for invoice ID: {}", invoice.getId());

      if (invoice != null && !CollectionUtils.isEmpty(invoice.getInvoiceTermList())) {
        if (Beans.get(InvoiceTermPfpService.class)
            .generateInvoiceTermsAfterPfpPartial(invoice.getInvoiceTermList())) {
          response.setReload(true);
          logger.info(
              "PFP partial terms generated successfully for invoice ID: {}", invoice.getId());
        }
      }

    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void fillEstimatedPaymentDate(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Filling estimated payment date for invoice ID: {}", invoice.getId());
      if (invoice.getDueDate() == null) {
        return;
      }
      invoice = Beans.get(InvoiceService.class).computeEstimatedPaymentDate(invoice);
      response.setValues(invoice);
      logger.info("Estimated payment date filled successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error filling estimated payment date for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void managePfpStatusOnInvoiceTerm(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Managing PFP status on invoice term for invoice ID: {}", invoice.getId());
      if (invoice == null || CollectionUtils.isEmpty(invoice.getInvoiceTermList())) {
        return;
      }
      Integer pfpStatus =
          Beans.get(InvoiceTermPfpService.class)
              .checkOtherInvoiceTerms(invoice.getInvoiceTermList());
      if (pfpStatus != null) {
        response.setValue("pfpValidateStatusSelect", pfpStatus);
        logger.info(
            "PFP status managed successfully on invoice term for invoice ID: {}", invoice.getId());
      }

    } catch (Exception e) {
      logger.error(
          "Error managing PFP status on invoice term for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  @ErrorException
  public void updateThirdPartyPayerPartner(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);

    logger.info("Updating third-party payer partner for invoice ID: {}", invoice.getId());

    Beans.get(InvoiceService.class).updateThirdPartyPayerPartner(invoice);

    response.setValue("invoiceTermList", invoice.getInvoiceTermList());
    logger.info(
        "Third-party payer partner updated successfully for invoice ID: {}", invoice.getId());
  }

  public void setInvoiceLinesScale(ActionRequest request, ActionResponse response) {
    Invoice invoice = request.getContext().asType(Invoice.class);
    try {
      logger.info("Setting invoice lines scale for invoice ID: {}", invoice.getId());
      if (invoice == null || CollectionUtils.isEmpty(invoice.getInvoiceTermList())) {
        return;
      }

      Map<String, Map<String, Object>> attrsMap = new HashMap<>();
      Beans.get(InvoiceLineGroupService.class)
          .setInvoiceLineScale(invoice, attrsMap, "invoiceLineList.");
      Beans.get(InvoiceLineTaxGroupService.class)
          .setInvoiceLineTaxScale(invoice, attrsMap, "invoiceLineTaxList.");

      response.setAttrs(attrsMap);
      logger.info("Invoice lines scale set successfully for invoice ID: {}", invoice.getId());
    } catch (Exception e) {
      logger.error("Error setting invoice lines scale for invoice ID: {}", invoice.getId(), e);
      TraceBackService.trace(response, e);
    }
  }

  public void updateBalance(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);

      Invoice newInvoice = Beans.get(InvoiceService.class).updateBalanceAfterInvoice(invoice);
      logger.info("Invoice balance {}", invoice);
      response.setValues(newInvoice);

    } catch (AxelorException e) {
      logger.error("Ошибка при обновлении баланса после создания счета: ", e);
    }
  }

  public void applyAmountRemainingToBalance(ActionRequest request, ActionResponse response)
      throws AxelorException {
    Invoice invoice = request.getContext().asType(Invoice.class);
    Beans.get(InvoiceService.class).applyAmountRemainingToBalance(invoice.getId());
  }

  public void showInvoices(ActionRequest request, ActionResponse response) throws AxelorException {

    List<Long> ids =
        (List)
            (((List) request.getContext().get("_ids"))
                .stream()
                    .filter(ObjectUtils::notEmpty)
                    .map(input -> Long.parseLong(input.toString()))
                    .collect(Collectors.toList()));

    Invoice invoice = Beans.get(InvoiceManagementRepository.class).find(ids.get(0));
    logger.info("Invoice data{}", invoice);

    BirtTemplate invoiceBirtTemplate =
        invoice.getCompany().getAccountConfig().getInvoiceBirtTemplate();

    logger.info("BirtTemplate Test 2 {}", invoiceBirtTemplate);
    if (ObjectUtils.isEmpty(invoiceBirtTemplate)) {
      throw new AxelorException(
          TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
          I18n.get(BaseExceptionMessage.BIRT_TEMPLATE_CONFIG_NOT_FOUND));
    }

    String name = I18n.get("Invoice");
    String fileLink =
        Beans.get(BirtTemplateService.class)
            .generate(
                invoiceBirtTemplate,
                null,
                Map.of("InvoiceIds", getSelectedOrAllRecordIds(request)),
                name + "-${date}",
                false,
                invoiceBirtTemplate.getFormat())
            .getFileLink();

    logger.debug("Printing " + name);
    logger.debug("FileLink " + fileLink);

    response.setView(ActionView.define(name).add("html", fileLink).map());
  }

  @SuppressWarnings("unchecked")
  private <T extends Model> String getSelectedOrAllRecordIds(ActionRequest request) {
    String recordIds = "";

    List<Integer> idList = (List<Integer>) request.getContext().get("_ids");

    if (idList == null) {
      idList = new ArrayList<>();
      JpaSecurity security = Beans.get(JpaSecurity.class);
      Criteria criteria = Criteria.parse(request);
      Class<T> contextClass = (Class<T>) request.getContext().getContextClass();
      List<?> objects =
          criteria
              .createQuery(contextClass, security.getFilter(JpaSecurity.CAN_READ, contextClass))
              .select("id")
              .fetch(-1, -1);
      for (Object object : objects) {
        if (object instanceof Map) {
          Long id = (Long) ((Map<String, Object>) object).get("id");
          idList.add(Integer.parseInt(id.toString()));
        }
      }
    }
    if (ObjectUtils.notEmpty(idList)) {
      recordIds = Joiner.on(",").join(idList);
    }
    logger.debug("Selected RecordIds {}", recordIds);
    return recordIds;
  }

  public void invoiceShowOimo(ActionRequest request, ActionResponse response) {
    try {
      Invoice invoice = request.getContext().asType(Invoice.class);
      response.setView(
          ActionView.define(I18n.get("Invoice"))
              .model(Invoice.class.getName())
              .add("form", "invoice-oimo-form")
              .param("show-toolbar", "true")
              .param("show-confirm", "true")
              .context("_showRecord", invoice.getId())
              .map());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
      logger.error("Error displaying meter view", e);
    }
  }
}
