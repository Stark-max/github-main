package com.axelor.apps.account.web.validation;

import com.axelor.apps.account.db.PaymentMode;
import com.axelor.apps.account.db.PaymentVoucher;
import com.axelor.apps.account.db.repo.PaymentModeRepository;
import com.axelor.apps.account.db.repo.PaymentVoucherRepository;
import com.axelor.apps.account.exception.PaymentErrorCode;
import com.axelor.apps.account.service.payment.*;
import com.axelor.apps.account.service.payment.paymentvoucher.PaymentVoucherLoadService;
import com.axelor.apps.base.db.Product;
import com.axelor.apps.base.db.repo.ProductRepository;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.service.EstateService;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.math.BigDecimal;
import java.util.*;
import javax.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaymentValidation {

  private final PaymentVoucherRepository paymentVoucherRepository;
  private final EstateRepository estateRepository;
  private final ProductRepository productRepository;
  private final PaymentModeRepository paymentModeRepository;
  private final PaymentVoucherLoadService paymentVoucherLoadService;
  private final EstateService estateService;
  private static final Logger LOG = LoggerFactory.getLogger(PaymentValidation.class);

  @Inject
  public PaymentValidation(
      PaymentVoucherRepository paymentVoucherRepository,
      EstateRepository estateRepository,
      ProductRepository productRepository,
      PaymentModeRepository paymentModeRepository,
      PaymentVoucherLoadService paymentVoucherLoadService,
      EstateService estateService) {
    this.paymentVoucherRepository = paymentVoucherRepository;
    this.estateRepository = estateRepository;
    this.productRepository = productRepository;
    this.paymentModeRepository = paymentModeRepository;
    this.paymentVoucherLoadService = paymentVoucherLoadService;
    this.estateService = estateService;
  }

  public String getValue(Map<String, Object> payload, String key) {
    if (payload.containsKey(key)) {
      Object value = payload.get(key);
      return value instanceof String ? (String) value : "";
    }
    return null;
  }

  public Response universalValidate(
      Map<String, Object> payload, List<PaymentValidationRule> rules) {
    for (PaymentValidationRule rule : rules) {
      Response error = rule.validate(payload);
      if (error != null) {
        return error;
      }
    }
    return null;
  }

  public List<PaymentValidationRule> getRules() {
    return List.of(
        new FieldPresenceRule("command", PaymentErrorCode.commandFieldMissingError, true),
        new FieldPresenceRule("token", PaymentErrorCode.tokenFieldMissingError, true),

        new FieldPresenceRule("account", PaymentErrorCode.emptyAccountError, true, "check", "pay"),

        new FieldPresenceRule(
            "txn_id", PaymentErrorCode.emptyPaymentIdError, true, "pay", "check_pay_status"),

        new FieldPresenceRule("txn_date", PaymentErrorCode.dateFieldMissingError, true, "pay"),
        new FieldPresenceRule("sum", PaymentErrorCode.amountFieldMissingError, true, "pay"),
        new FieldPresenceRule("service", PaymentErrorCode.serviceTypeMissingError, true, "pay"),
        new DateFormatRule("txn_date","yyyy-MM-dd", PaymentErrorCode.invalidDateFormatError,"pay" ),
        new AbonentNotFoundRule(PaymentErrorCode.abonentNotFoundError,"account","pay","check"),
        new InvalidCommandRule(
            PaymentErrorCode.invalidCommandError,
            List.of("check", "pay", "check_pay_status", "show_service")));
  }

  public String simplifyName(Estate estate) {
    if (estate == null || estate.getEstateSubscriber() == null) {
      return "";
    }

    String fullName = estate.getEstateSubscriber().getSimpleFullName();
    if (fullName == null || fullName.isEmpty()) {
      return "";
    }

    String[] nameParts = fullName.trim().split("\\s+");
    if (nameParts.length == 0) {
      return "";
    }

    StringBuilder result = new StringBuilder(nameParts[0]);

    for (int i = 1; i < nameParts.length; i++) {
      if (!nameParts[i].isEmpty()) {
        result.append(" ").append(nameParts[i].charAt(0)).append(".");
      }
    }

    return result.toString();
  }

  public Response validate(Map<String, Object> payload) {
    return universalValidate(payload, getRules());
  }

  public Response processCheck(Map<String, Object> payload) {
    String token = getValue(payload, "token");
    String account = getValue(payload, "account");

    PaymentMode paymentMode =
            paymentModeRepository.all().filter("self.token = :token").bind("token", token).fetchOne();
    Estate estateAccount =
            estateRepository
                    .all()
                    .filter("self.estateAccount = :account")
                    .bind("account", account)
                    .fetchOne();

    if (paymentMode == null) {
      return PaymentErrorCode.clientValidationFailedError;
    }
    if (estateAccount == null) {
      return PaymentErrorCode.abonentNotFoundError;
    }

    return Response.ok(
                    Map.of(
                            "success", true,
                            "comment", simplifyName(estateAccount),
                            "result", 0))
            .build();
  }

  @Transactional
  public Response processPay(Map<String, Object> payload) {
    try {
      BigDecimal sumValue = new BigDecimal(getValue(payload, "sum"));
      if (sumValue.compareTo(BigDecimal.ZERO) == 0) {
        return PaymentErrorCode.sumZeroError;
      }
    } catch (Exception e) {
      return PaymentErrorCode.invalidAmountFormatError;
    }

    String token = getValue(payload, "token");
    String account = getValue(payload, "account");
    String txnId = getValue(payload, "txn_id");
    String txnDate = getValue(payload, "txn_date");
    String sum = getValue(payload, "sum");
    String service = getValue(payload, "service");

    PaymentVoucher existingVoucher =
            paymentVoucherRepository
                    .all()
                    .filter("self.txnId = :txnId")
                    .bind("txnId", txnId)
                    .fetchOne();
    if (existingVoucher != null) {
      return PaymentErrorCode.duplicatePaymentIdError;
    }

    PaymentMode paymentMode =
            paymentModeRepository.all().filter("self.token = :token").bind("token", token).fetchOne();
    Estate estateAccount =
            estateRepository
                    .all()
                    .filter("self.estateAccount = :account")
                    .bind("account", account)
                    .fetchOne();
    Product product =
            productRepository
                    .all()
                    .filter("self.serviceId = :service")
                    .bind("service", Long.parseLong(service))
                    .fetchOne();

    if (paymentMode == null) {
      return PaymentErrorCode.clientValidationFailedError;
    }
    if (estateAccount == null) {
      return PaymentErrorCode.abonentNotFoundError;
    }
    if (product == null) {
      return PaymentErrorCode.serviceNotFoundError;
    }

    try {
      PaymentVoucher paymentVoucher =
              paymentVoucherLoadService.createPaymentVoucher(
                      paymentMode, estateAccount, txnId, txnDate, new BigDecimal(sum), product);
      paymentVoucherRepository.save(paymentVoucher);
      try {
        estateService.updateEstateBalance(estateAccount, paymentVoucher.getPaidAmount());
      } catch (Exception balanceUpdateEx) {
        LOG.error("Balance update failed for voucher {}", paymentVoucher.getId(), balanceUpdateEx);
        paymentVoucherRepository.remove(paymentVoucher);
      }
      return Response.ok(
                      Map.of(
                              "success", true,
                              "txn_id", paymentVoucher.getTxnId(),
                              "sum", paymentVoucher.getPaidAmount(),
                              "comment", "Платёж сохранён.",
                              "result", 0))
              .build();
    } catch (Exception e) {
      return PaymentErrorCode.paymentCreationError;
    }
  }

  public Response processCheckPayStatus(Map<String, Object> payload) {
    String token = getValue(payload, "token");
    String txnId = getValue(payload, "txn_id");

    PaymentMode paymentMode =
            paymentModeRepository.all().filter("self.token = :token").bind("token", token).fetchOne();
    PaymentVoucher paymentVoucher =
            paymentVoucherRepository
                    .all()
                    .filter("self.txnId = :txnId")
                    .bind("txnId", txnId)
                    .fetchOne();

    if (paymentMode == null) {
      return PaymentErrorCode.clientValidationFailedError;
    }
    if (paymentVoucher == null) {
      return PaymentErrorCode.paymentNotFoundError;
    }

    return Response.ok(
                    Map.of(
                            "success", true,
                            "result", 0,
                            "comment", "Payment status: COMPLETED.",
                            "txn_id", txnId,
                            "sum", paymentVoucher.getPaidAmount()))
            .build();
  }

  public Response processShowService(Map<String, Object> payload) {
    var products =
            productRepository
                    .all()
                    .filter("self.tariffStatus = :status")
                    .bind("status", "Active")
                    .fetch();

    if (products.isEmpty()) {
      return PaymentErrorCode.noServicesError;
    }

    var productDetails =
            products.stream()
                    .map(
                            product -> {
                              String name = product.getName() != null ? product.getName() : "";
                              String description =
                                      product.getDescription() != null ? product.getDescription() : "";

                              return Map.of(
                                      "service", name,
                                      "id", product.getServiceId(),
                                      "description", description);
                            })
                    .toList();

    return Response.ok(
                    Map.of(
                            "success", true,
                            "result", 0,
                            "date", productDetails))
            .build();
  }

  public Response processCommand(String command, Map<String, Object> payload) {
    // Выполнить универсальную валидацию
    Response validationError = universalValidate(payload, getRules());
    if (validationError != null) {
      return validationError;
    }
    switch (command) {
      case "check":
        return processCheck(payload);
      case "pay":
        return processPay(payload);
      case "check_pay_status":
        return processCheckPayStatus(payload);
      case "show_service":
        return processShowService(payload);
      default:
        return Response.status(Response.Status.SERVICE_UNAVAILABLE).build();
    }
  }
}
