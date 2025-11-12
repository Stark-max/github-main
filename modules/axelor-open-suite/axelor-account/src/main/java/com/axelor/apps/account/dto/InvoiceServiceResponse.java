package com.axelor.apps.account.dto;

import com.axelor.apps.account.db.InvoiceLine;
import com.axelor.apps.estate.db.Estate;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Информации об услуге (воду, электричества и т.д.)")
public record InvoiceServiceResponse(
        @Schema(description = "ID услуги", example = "1")
        Long id,
        @Schema(description = "Название муниципальной предприятии (МП), осуществляющий услугу. ❗НУЖНО ДОРАБОТАТЬ ЭТО ПОЛЕ!!!", example = "Водоканал Токмок")
        String nameOfMP, // Доработка этого поле. Это название поля
        @Schema(description = "Тип или вид услуги (вода, газ, мусор и т.д.)", example = "Вода")
        String typeOfService,
        @Schema(description = "Суб-лицевой счет абонента в МП данной услуги", example = "12345678")
        String estateSubAccount,
        @Schema(description = "Начисление за данную услугу, которую нужно оплатить", example = "450.00")
        BigDecimal amountToPay,
        @Schema(description = "Статус данного счета, оплачен ли или нет. ❗НУЖНО ДОРАБОТАТЬ ЭТО ПОЛЕ!!!", example = "Не оплачено")
        String status // Вот это нужно в будущем что-то делать. Это нужно для статуса, что оплачен или нет
) {
    public static InvoiceServiceResponse fromInvoiceLine(InvoiceLine invoiceLine, Estate estate) {
        return new InvoiceServiceResponse(
                invoiceLine.getId(),
                "НУЖНО ДОРАБОТАТЬ ЭТО ПОЛЕ!!!",
                invoiceLine.getProductName(),
                getSubAccount(invoiceLine.getProductName(), estate),
                invoiceLine.getInTaxTotal(),
                "НУЖНО ДОРАБОТАТЬ ЭТО ПОЛЕ!!!"
        );
    }

    private static String getSubAccount(String typeOfService, Estate estate) {
        return switch (typeOfService) {
            case "Heating" -> estate.getHeatingAccount();
            case "Water" -> estate.getWaterAccount();
            case "Sewerage" -> estate.getSewerageAccount();
            default -> "Произошла ошибка";
        };
    }
}
