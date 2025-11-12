package com.axelor.apps.estate.service;

import com.axelor.app.AppSettings;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.meta.db.MetaFile;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;

public class MegaComQrServiceImpl implements MegaComQrService {

    private static final String API_URL = "https://app1.megacom.kg:9090/testsite-api/qr/united/generate/v2";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public MetaFile generateQrForUnifiedReceiptFile(UnifiedReceipt receipt) throws Exception {
        QrGenerateRequest requestPayload = createQrGenerateRequest(receipt);
        QrGenerateResponse apiResponse = callMegaComApi(requestPayload);
        String qrDataString = apiResponse.getData();
        if (!"SUCCESS".equalsIgnoreCase(apiResponse.getStatus()) || qrDataString == null || qrDataString.isBlank()) {
            String errorMessage = apiResponse.getMessage() != null ? apiResponse.getMessage() : "No data in response";
            throw new Exception("Не удалось сгенерировать данные для QR от API MegaPay. Статус: " + apiResponse.getStatus() + ", Сообщение: " + errorMessage);
        }

        MetaFile metaFile = createQrImageFromString(apiResponse.getData(), "img/");
        receipt.setQrCodeImage(metaFile);
        receipt.setQrTransactionId(apiResponse.qrTransactionId);
        return metaFile;
    }

    public MetaFile createQrImageFromString(String qrData, String baseFileName)
            throws WriterException, IOException {

        QRCodeWriter qrCodeWriter = new QRCodeWriter();
        BitMatrix bitMatrix = qrCodeWriter.encode(qrData, BarcodeFormat.QR_CODE, 250, 250);
        BufferedImage qrImage = MatrixToImageWriter.toBufferedImage(bitMatrix);

        File tempImageFile = null;
        try {
            tempImageFile = File.createTempFile(baseFileName + "-", ".png");
            ImageIO.write(qrImage, "png", tempImageFile);

            String uploadDir = System.getProperty("java.io.tmpdir") + File.separator + ".axelor";
            File dir = new File(uploadDir);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            String finalFileName = baseFileName.replaceAll("[^a-zA-Z0-9.-]", "_")
                    + "_"
                    + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date())
                    + ".png";

            File destinationFile = new File(dir, finalFileName);

            Files.copy(tempImageFile.toPath(), destinationFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

            MetaFile metaFile = new MetaFile();
            metaFile.setFileName(finalFileName);
            metaFile.setFilePath(finalFileName);
            metaFile.setFileSize(destinationFile.length());
            metaFile.setDescription("QR-код, сгенерированный " + new Date());

            return metaFile;

        } finally {
            if (tempImageFile != null && tempImageFile.exists()) {
                tempImageFile.delete();
            }
        }
    }

    private QrGenerateResponse callMegaComApi(QrGenerateRequest requestPayload) throws IOException, InterruptedException {
        String requestBody = objectMapper.writeValueAsString(requestPayload);

        String authToken = generateAuthToken();

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type", "application/json")
                .header("Authorization", "Basic " + authToken)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        QrGenerateResponse qrResponse;
        if (response.statusCode() != 200) {
            throw new IOException("Ошибка API MegaCom: " + response.statusCode() + " - " + response.body());
        }
        try {
            qrResponse = objectMapper.readValue(response.body(), QrGenerateResponse.class);
        } catch (JsonProcessingException e) {
            throw new IOException("Ошибка обработки ответа API MegaCom: " + e.getMessage(), e);
        }
        if (qrResponse.getStatus() == null || qrResponse.getData() == null) {
            throw new IOException("Некорректный ответ от API MegaCom: " + response.body());
        }
        return qrResponse;
    }

    private QrGenerateRequest createQrGenerateRequest(UnifiedReceipt receipt) {
        QrGenerateRequest request = new QrGenerateRequest();
        request.setQrType("DYNAMIC");
        request.setServiceId(300);
        request.setDestination(receipt.getEstate().getEstateAccount());
        request.setPaymentAmount(receipt.getTotalAmount().doubleValue());
        request.setPaymentComment("Оплата единого платежа");
        request.setAmountEditable(false);
        request.setDestinationEditable(false);
        return request;
    }

    private String generateAuthToken() {
        String username = AppSettings.get().get("megacom.qr.username");
        String password = AppSettings.get().get("megacom.qr.password");
        String valueToEncode = username + ":" + password;
        return Base64.getEncoder().encodeToString(valueToEncode.getBytes());
    }

    static class QrGenerateRequest {
        @JsonProperty("qrType")
        String qrType = "DYNAMIC";
        @JsonProperty("serviceId")
        Integer serviceId;
        @JsonProperty("destination")
        String destination;
        @JsonProperty("paymentAmount")
        Double paymentAmount;
        @JsonProperty("paymentComment")
        String paymentComment;
        @JsonProperty("amountEditable")
        Boolean amountEditable;
        @JsonProperty("destinationEditable")
        Boolean destinationEditable;

        public Double getPaymentAmount() {
            return paymentAmount;
        }

        public String getDestination() {
            return destination;
        }

        public void setAmountEditable(Boolean amountEditable) {
            this.amountEditable = amountEditable;
        }

        public void setDestination(String destination) {
            this.destination = destination;
        }

        public void setDestinationEditable(Boolean destinationEditable) {
            this.destinationEditable = destinationEditable;
        }

        public void setPaymentAmount(Double paymentAmount) {
            this.paymentAmount = paymentAmount;
        }

        public void setPaymentComment(String paymentComment) {
            this.paymentComment = paymentComment;
        }

        public void setQrType(String qrType) {
            this.qrType = qrType;
        }

        public void setServiceId(Integer serviceId) {
            this.serviceId = serviceId;
        }
    }

    static class QrGenerateResponse {
        @JsonProperty("status")
        String status;
        @JsonProperty("data")
        String data;
        @JsonProperty("message")
        String message;
        @JsonProperty("qrTransactionId")
        String qrTransactionId;

        public String getData() {
            return data;
        }

        public String getMessage() {
            return message;
        }

        public String getStatus() {
            return status;
        }

        public void setData(String data) {
            this.data = data;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public void setStatus(String status) {
            this.status = status;
        }
    }
}
