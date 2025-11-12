package com.axelor.apps.account.dto;

import com.axelor.apps.account.db.Invoice;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Информация об едином счете")
public record InvoiceResponse(
        @Schema(description = "ID единого счета", example = "1")
        Long invoiceId,
        @Schema(description = "За какой месяц сформирован данный единый счет", example = "май 2025")
        String period,
        @Schema(description = "Список суб-счетов услуг", type = "array")
        List<InvoiceServiceResponse> invoiceServiceResponses,
        @Schema(description = "Итоговое начисление (сумма всех услуг), которого нужно оплатить", example = "450.00")
        BigDecimal totalAmount,
        @Schema(description = "Статус квитанции (создан, оплачен, просрочено)", example = "Created")
        String status
) {
    public static InvoiceResponse fromInvoice(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceTopic(),
                invoice.getInvoiceLineList().stream().map(invoiceLine -> InvoiceServiceResponse.fromInvoiceLine(invoiceLine, invoice.getEstateId())).toList(),
                invoice.getInTaxTotal(),
                getStatus(invoice.getInvoiceStatus())
        );
    }

    public static String getStatus(String status) {
        return switch (status) {
            case "1" -> "Paid";
            case "2" -> "Auto-created";
            case "3" -> "Created";
            case "4" -> "Expired";
            default -> "Произошла ошибка";
        };
    }
}
