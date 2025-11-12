package com.axelor.apps.account.exception;

import java.util.Map;
import javax.ws.rs.core.Response;

public final class PaymentErrorCode {

  public static final int ERROR_ABONENT_NOT_FOUND = 1;
  public static final int ERROR_EMPTY_ACCOUNT = 2;
  public static final int ERROR_DUPLICATE_PAYMENT_ID = 3;
  public static int ERROR_COMMAND_FIELD_MISSING = 4;
  public static final int ERROR_TOKEN_FIELD_MISSING = 5;
  public static final int ERROR_EMPTY_PAYMENT_ID = 6;
  public static final int ERROR_DATE_FIELD_MISSING = 7;
  public static final int ERROR_AMOUNT_FIELD_MISSING = 8;
  public static final int ERROR_SERVICE_TYPE_MISSING = 9;
  public static final int ERROR_INVALID_DATE_FORMAT = 10;
  public static final int ERROR_INVALID_COMMAND = 11;
  public static final int ERROR_SERVICE_NOT_FOUND = 12;
  public static final int ERROR_NO_SERVICES = 13;
  public static final int ERROR_MULTIPLE_ABONENTS = 14;
  public static final int ERROR_PAYMENT_NOT_FOUND = 15;
  public static final int ERROR_DUPLICATE_PAYMENT = 16;
  public static final int ERROR_CLIENT_VALIDATION_FAILED = 17;
  public static final int ERROR_COMMAND_MISSING = 18;
  public static final int ERROR_SUM_ZERO = 19;
  public static final int ERROR_BALANCE_UPDATE_FAILED = 20;
  public static final int ERROR_PAYMENT_CREATION_FAILED = 21;
  public static final int ERROR_INVALID_AMOUNT_FORMAT = 22;
  public static final int ERROR_DATABASE_ERROR = 500;

  public static final String MESSAGE_ABONENT_NOT_FOUND = "Абонент не найден";
  public static final String MESSAGE_EMPTY_ACCOUNT = "Пустой лицевой счет";
  public static final String MESSAGE_DUPLICATE_PAYMENT_ID = "В системе уже есть оплата с данным идентификатором платежа";
  public static final String MESSAGE_COMMAND_FIELD_MISSING = "Не определено поле команды";
  public static final String MESSAGE_TOKEN_FIELD_MISSING = "Не определено поле токена";
  public static final String MESSAGE_EMPTY_PAYMENT_ID = "Индентификатор платежа пустой";
  public static final String MESSAGE_DATE_FIELD_MISSING = "Не определено поле даты";
  public static final String MESSAGE_AMOUNT_FIELD_MISSING = "Не определено поле суммы";
  public static final String MESSAGE_SERVICE_TYPE_MISSING = "Не определен тип оплачиваемой услуги";
  public static final String MESSAGE_INVALID_DATE_FORMAT = "Неправильный формат даты";
  public static final String MESSAGE_INVALID_COMMAND = "Неверная команда";
  public static final String MESSAGE_SERVICE_NOT_FOUND = "Указанная услуга не найдена";
  public static final String MESSAGE_NO_SERVICES = "Услуги отсутствуют";
  public static final String MESSAGE_MULTIPLE_ABONENTS = "В системе оказалось больше одного абонента с данным лицевым счетом";
  public static final String MESSAGE_PAYMENT_NOT_FOUND = "Оплата с данным идентификатором платежа не найдена";
  public static final String MESSAGE_DUPLICATE_PAYMENT = "Обнаружено более одного платежа с таким же идентификатором";
  public static final String MESSAGE_DATABASE_ERROR = "Произошла ошибка. Обратитесь в службу поддержки.";
  public static final String MESSAGE_CLIENT_VALIDATION_FAILED = "Неверный токен или IP-адрес";
  public static final String MESSAGE_COMMAND_MISSING = "Команда отсутствует";
  public static final String MESSAGE_SUM_ZERO = "Сумма платежа не может быть нулевой";
//  public static final String MESSAGE_BALANCE_UPDATE_FAILED = "Платёж создан, но не удалось обновить баланс";
  public static final String MESSAGE_PAYMENT_CREATION_FAILED = "Не удалось создать платёж: внутренняя ошибка сервера";
  public static final String MESSAGE_INVALID_AMOUNT_FORMAT = "Неверный формат суммы";

  private static Response createErrorResponse(int status, String errorMessage) {
    int httpStatus = status == ERROR_DATABASE_ERROR ?
            Response.Status.INTERNAL_SERVER_ERROR.getStatusCode() :
            Response.Status.BAD_REQUEST.getStatusCode();

    return Response.status(httpStatus)
            .entity(Map.of("result", status, "error", errorMessage))
            .build();
  }

  public static Response abonentNotFoundError =
      createErrorResponse(ERROR_ABONENT_NOT_FOUND, MESSAGE_ABONENT_NOT_FOUND);

  public static Response emptyAccountError =
      createErrorResponse(ERROR_EMPTY_ACCOUNT, MESSAGE_EMPTY_ACCOUNT);

  public static Response duplicatePaymentIdError =
      createErrorResponse(ERROR_DUPLICATE_PAYMENT_ID, MESSAGE_DUPLICATE_PAYMENT_ID);

  public static Response commandFieldMissingError =
      createErrorResponse(ERROR_COMMAND_FIELD_MISSING, MESSAGE_COMMAND_FIELD_MISSING);

  public static Response tokenFieldMissingError =
      createErrorResponse(ERROR_TOKEN_FIELD_MISSING, MESSAGE_TOKEN_FIELD_MISSING);

  public static Response emptyPaymentIdError =
      createErrorResponse(ERROR_EMPTY_PAYMENT_ID, MESSAGE_EMPTY_PAYMENT_ID);

  public static Response dateFieldMissingError =
      createErrorResponse(ERROR_DATE_FIELD_MISSING, MESSAGE_DATE_FIELD_MISSING);

  public static Response amountFieldMissingError =
      createErrorResponse(ERROR_AMOUNT_FIELD_MISSING, MESSAGE_AMOUNT_FIELD_MISSING);

  public static Response serviceTypeMissingError =
      createErrorResponse(ERROR_SERVICE_TYPE_MISSING, MESSAGE_SERVICE_TYPE_MISSING);

  public static Response invalidDateFormatError =
      createErrorResponse(ERROR_INVALID_DATE_FORMAT, MESSAGE_INVALID_DATE_FORMAT);

  public static Response invalidCommandError =
      createErrorResponse(ERROR_INVALID_COMMAND, MESSAGE_INVALID_COMMAND);

  public static Response serviceNotFoundError =
      createErrorResponse(ERROR_SERVICE_NOT_FOUND, MESSAGE_SERVICE_NOT_FOUND);

  public static Response noServicesError =
      createErrorResponse(ERROR_NO_SERVICES, MESSAGE_NO_SERVICES);

  public static Response multipleAbonentsError =
      createErrorResponse(ERROR_MULTIPLE_ABONENTS, MESSAGE_MULTIPLE_ABONENTS);

  public static Response paymentNotFoundError =
      createErrorResponse(ERROR_PAYMENT_NOT_FOUND, MESSAGE_PAYMENT_NOT_FOUND);

  public static Response duplicatePaymentError =
      createErrorResponse(ERROR_DUPLICATE_PAYMENT, MESSAGE_DUPLICATE_PAYMENT);

  public static Response databaseError =
      createErrorResponse(ERROR_DATABASE_ERROR, MESSAGE_DATABASE_ERROR);

  public static Response clientValidationFailedError =
          createErrorResponse(ERROR_CLIENT_VALIDATION_FAILED, MESSAGE_CLIENT_VALIDATION_FAILED);

  public static Response commandMissingError =
          createErrorResponse(ERROR_COMMAND_MISSING, MESSAGE_COMMAND_MISSING);

  public static final Response sumZeroError =
          createErrorResponse(ERROR_SUM_ZERO, MESSAGE_SUM_ZERO);

//  public static final Response balanceUpdateError =
//          createErrorResponse(ERROR_BALANCE_UPDATE_FAILED, MESSAGE_BALANCE_UPDATE_FAILED);

  public static final Response paymentCreationError =
          createErrorResponse(ERROR_PAYMENT_CREATION_FAILED, MESSAGE_PAYMENT_CREATION_FAILED);

  public static final Response invalidAmountFormatError =
          createErrorResponse(ERROR_INVALID_AMOUNT_FORMAT, MESSAGE_INVALID_AMOUNT_FORMAT);

}
