package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.db.UnifiedReceiptBlock;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.db.repo.UnifiedReceiptRepository;
import com.axelor.apps.estate.util.PdfBuilderPool;
import com.axelor.apps.estate.util.PdfResourceCache;
import com.axelor.apps.estate.util.UnifiedReceiptServiceUtil;
import com.axelor.db.JPA;
import com.axelor.meta.db.MetaFile;
import com.axelor.rpc.ActionResponse;
import com.google.inject.Inject;
import com.itextpdf.html2pdf.ConverterProperties;
import com.itextpdf.html2pdf.HtmlConverter;
import com.itextpdf.io.font.FontProgram;
import com.itextpdf.io.font.FontProgramFactory;
import com.itextpdf.layout.font.FontProvider;
import com.itextpdf.styledxmlparser.css.media.MediaDeviceDescription;
import com.itextpdf.styledxmlparser.css.media.MediaType;
import org.hibernate.Hibernate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Named;
import javax.persistence.EntityManager;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;

public class UnifiedReceiptPdfServiceImpl implements UnifiedReceiptPdfService {

    private final Logger log = LoggerFactory.getLogger(getClass());
    @Inject
    private UnifiedReceiptRepository unifiedReceiptRepository;

    @Inject
    private EstateRepository estateRepository;

    @Inject
    private PdfBuilderPool pdfBuilderPool;

    @Inject MegaComQrService megaComQrService;

    @Inject
    @Named("pdfGeneratorExecutor")
    private ExecutorService executor;

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd.MM.yyyy");
    private final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private static final Map<String, String> TEMPLATE_CACHE = new ConcurrentHashMap<>();
    private static final String MAIN_TEMPLATE_PATH = "/templates/unified_receipt_template.html";
    private static final String SUPPLIER_BLOCK_TEMPLATE_PATH = "/templates/supplier_block_template.html";
    private static final String EMPTY_BLOCK_TEMPLATE_PATH = "/templates/empty_block_template.html";
    private final ThreadLocal<ConverterProperties> threadLocalConverterProperties =
            ThreadLocal.withInitial(this::createConverterProperties);

    private static class PdfGenerationResult {
        final long estateId;
        final UnifiedReceipt receipt;
        final File tempPdfFile;
        final boolean success;
        final String errorMessage;

        public PdfGenerationResult(long estateId, UnifiedReceipt receipt, File tempPdfFile) {
            this.estateId = estateId;
            this.receipt = receipt;
            this.tempPdfFile = tempPdfFile;
            this.success = true;
            this.errorMessage = null;
        }

        public PdfGenerationResult(long estateId, String errorMessage) {
            this.estateId = estateId;
            this.receipt = null;
            this.tempPdfFile = null;
            this.success = false;
            this.errorMessage = errorMessage;
        }
    }

    private record CompanyInfo(String name, String inn, String address, String phone) {
    }

    @Override
    public void generateReceiptPdf(UnifiedReceipt receipt) {
        JPA.runInTransaction(
                () -> {
                    generatePdfAndSaveMetaFile(receipt);
                });
    }

    private void generatePdfAndSaveMetaFile(UnifiedReceipt receipt) {
        String receiptNumber = receipt.getNumberReceipt() != null ? receipt.getNumberReceipt() : "ID:" + receipt.getId();

        File tempPdf = null;
        try {
            String htmlContent = generateHtmlFromTemplate(receipt);
            tempPdf = File.createTempFile("receipt-" + receiptNumber + "-", ".pdf");
            convertHtmlToPdfWithIText(htmlContent, tempPdf);
            saveAsMetaFile(tempPdf, receipt);
        } catch (Exception e) {
            throw new RuntimeException("Не удалось сгенерировать PDF для квитанции: " + receiptNumber, e);
        } finally {
            if (tempPdf != null && tempPdf.exists()) {
                tempPdf.delete();
            }
        }
    }

    private void convertHtmlToPdfWithIText(String htmlContent, File pdfFile) throws Exception {
        try (FileOutputStream outputStream = new FileOutputStream(pdfFile)) {
            HtmlConverter.convertToPdf(htmlContent, outputStream, threadLocalConverterProperties.get());
        } catch (Exception e) {
            throw e;
        }
    }

    private ConverterProperties createConverterProperties() {
        try {
            ConverterProperties properties = new ConverterProperties();

            properties.setBaseUri("");

            MediaDeviceDescription mediaDeviceDescription = new MediaDeviceDescription(MediaType.PRINT);
            properties.setMediaDeviceDescription(mediaDeviceDescription);

            FontProvider fontProvider = createFontProvider();
            properties.setFontProvider(fontProvider);

            properties.setImmediateFlush(false);
            return properties;

        } catch (Exception e) {
            throw new RuntimeException("Failed to create ConverterProperties", e);
        }
    }

    private FontProvider createFontProvider() {
        try {
            FontProvider fontProvider = new FontProvider();

            fontProvider.addStandardPdfFonts();

            try {
                InputStream arialStream =
                        UnifiedReceiptPdfServiceImpl.class.getResourceAsStream("/fonts/Arial.ttf");

                if (arialStream != null) {
                    byte[] fontBytes = readInputStreamToBytes(arialStream);
                    arialStream.close();

                    if (fontBytes.length > 0) {
                        FontProgram fontProgram = FontProgramFactory.createFont(fontBytes);
                        fontProvider.addFont(fontProgram);

                        log.debug("🔤 Arial font loaded successfully | Size: {} KB", fontBytes.length / 1024);
                    }
                } else {
                    log.warn("⚠️ Arial.ttf not found in classpath, using system fonts");
                }

                fontProvider.addStandardPdfFonts();

                addGoogleFonts(fontProvider);

            } catch (Exception e) {
                log.warn("⚠️ Не удалось загрузить пользовательские шрифты: {}", e.getMessage());
            }

            return fontProvider;

        } catch (Exception e) {
            throw new RuntimeException("Failed to create FontProvider", e);
        }
    }

    private void addGoogleFonts(FontProvider fontProvider) {
        try {
            InputStream robotoStream =
                    UnifiedReceiptPdfServiceImpl.class.getResourceAsStream("/fonts/Roboto-Regular.ttf");

            if (robotoStream != null) {
                byte[] robotoBytes = readInputStreamToBytes(robotoStream);
                robotoStream.close();

                if (robotoBytes.length > 0) {
                    FontProgram robotoProgram = FontProgramFactory.createFont(robotoBytes);
                    fontProvider.addFont(robotoProgram);
                }
            }

            InputStream dejavuStream =
                    UnifiedReceiptPdfServiceImpl.class.getResourceAsStream("/fonts/DejaVuSans.ttf");

            if (dejavuStream != null) {
                byte[] dejavuBytes = readInputStreamToBytes(dejavuStream);
                dejavuStream.close();

                if (dejavuBytes.length > 0) {
                    FontProgram dejavuProgram = FontProgramFactory.createFont(dejavuBytes);
                    fontProvider.addFont(dejavuProgram);
                }
            }

        } catch (Exception e) {
            log.debug("⚠️ Some Google fonts could not be loaded: {}", e.getMessage());
        }
    }

    private String generateHtmlFromTemplate(UnifiedReceipt receipt) {
        String mainTemplate = loadTemplate(MAIN_TEMPLATE_PATH);
        Map<String, String> templateData = prepareTemplateData(receipt);
        return replacePlaceholders(mainTemplate, templateData);
    }

    private Map<String, String> prepareTemplateData(UnifiedReceipt receipt) {
        Map<String, String> data = new HashMap<>();

        data.put("PERIOD", getSafeString(receipt.getPeriod()));
        data.put("GENERATION_DATE", formatDate(receipt.getGenerationDate()));
        data.put("PRINT_DATE", DATE_FORMAT.format(new Date()));
        data.put("RECEIPT_NUMBER", getSafeString(receipt.getNumberReceipt()));

        if (receipt.getEstate() != null) {
            Estate estate = receipt.getEstate();
            data.put("ACCOUNT_NUMBER", getSafeString(estate.getEstateAccount()));
            data.put(
                    "CLIENT_NAME",
                    estate.getEstateSubscriber() != null
                            ? getSafeString(estate.getEstateSubscriber().getFullName())
                            : "Не указано");
            data.put("ADDRESS", getSafeString(estate.getViewTitleEstate()));

            Integer countLivingQuant = estate.getEstateLivingQuant();
            if(countLivingQuant == null || countLivingQuant == 0) {
                for(UnifiedReceiptBlock block : receipt.getBlocks()) {
                    if(block.getCountLivings() != null && block.getCountLivings() > 0) {
                        countLivingQuant = block.getCountLivings();
                        break;
                    }
                }
            }

            data.put(
                    "LIVING_QUANTITY", countLivingQuant.toString());
            data.put(
                    "AREA",
                    estate.getEstateArea() != null ? estate.getEstateArea().toString() : "Не указано");
        } else {
            data.put("ACCOUNT_NUMBER", "Не указано");
            data.put("CLIENT_NAME", "Не указано");
            data.put("ADDRESS", "Не указано");
            data.put("LIVING_QUANTITY", "1");
            data.put("AREA", "Не указано");
        }

        data.put("SUPPLIER_BLOCKS", generateSupplierBlocksHtml(receipt));

        BigDecimal totalAmountToPay = BigDecimal.ZERO;
        BigDecimal totalDebtOverall = BigDecimal.ZERO;
        boolean hasBlocks = receipt.getBlocks() != null && !receipt.getBlocks().isEmpty();

        if (hasBlocks) {
            for (UnifiedReceiptBlock block : receipt.getBlocks()) {
                BigDecimal blockAmount = block.getTotalAmount();
                if (blockAmount != null) {
                    if (blockAmount.compareTo(BigDecimal.ZERO) > 0) {
                        totalAmountToPay = totalAmountToPay.add(blockAmount);
                    }
                }

                BigDecimal blockDebt = block.getTotalDebt();
                if (blockDebt != null && blockDebt.compareTo(BigDecimal.ZERO) > 0) {
                    totalDebtOverall = totalDebtOverall.add(blockDebt);
                }
            }
        }

        data.put("TOTAL_AMOUNT", formatAmountPlain(totalAmountToPay));
        data.put("TOTAL_DEBT", formatAmountPlain(totalDebtOverall));

        data.put("IS_EMPTY_RECEIPT", !hasBlocks ? "true" : "false");

        data.put("QR_PAYMENT_SECTION", generateQrPaymentSection(receipt));

        data.put("TOKMAK_LOGO", PdfResourceCache.getCachedImageDataUri("/img/Tokmak.png", "image/png"));
        data.put("QR_CODE", PdfResourceCache.getCachedImageDataUri("/img/qr-code.png", "image/png"));
        data.put(
                "GOOGLE_PLAY",
                PdfResourceCache.getCachedImageDataUri("/img/get-it-on-google-play.png", "image/png"));
        data.put(
                "APP_STORE",
                PdfResourceCache.getCachedImageDataUri(
                        "/img/download_on_the_app_store_badge-logo_brandlogos.net_zyp2x.png", "image/png"));
        data.put("ELQR_LOGO", PdfResourceCache.getCachedImageDataUri("/img/elqr.png", "image/png"));
        return data;
    }

    private String createDataUriFromMetaFile(MetaFile metaFile, String mimeType) {
        if (metaFile == null || metaFile.getFilePath() == null) {
            log.warn("⚠️ Попытка создать Data URI из пустого MetaFile.");
            return "";
        }

        try {
            String filePath = System.getProperty("java.io.tmpdir")
                    + File.separator + ".axelor"
                    + File.separator + metaFile.getFilePath();

            File file = new File(filePath);
            if (!file.exists()) {
                log.error("❌ Файл не найден по пути: {}", filePath);
                return "";
            }

            byte[] fileContent = Files.readAllBytes(file.toPath());
            String base64String = Base64.getEncoder().encodeToString(fileContent);

            return String.format("data:%s;base64,%s", mimeType, base64String);
        } catch (IOException e) {
            log.error("❌ Ошибка чтения файла {} для создания Data URI: {}", metaFile.getFilePath(), e.getMessage());
            return "";
        }
    }

    private String generateQrPaymentSection(UnifiedReceipt receipt) {
        String receiptNumber = receipt.getNumberReceipt();
        BigDecimal totalAmountToPay = receipt.getTotalAmount();

        if (totalAmountToPay == null || totalAmountToPay.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug(
                    "💰 Final amount is zero or negative, skipping QR section | Receipt: {}", receiptNumber);
            return "";
        }

        if (receipt.getBlocks() == null || receipt.getBlocks().isEmpty()) {
            log.debug("📭 No blocks in receipt {} - skipping QR section", receiptNumber);
            return "";
        }

        String qrCodeDataUri;
        try {
            MetaFile qrImage = megaComQrService.generateQrForUnifiedReceiptFile(receipt);
            qrCodeDataUri = createDataUriFromMetaFile(qrImage, "png");
        } catch (Exception e) {
            log.error("❌ Не удалось сгенерировать QR-код для секции оплаты {}: {}. Используется заглушка.", receipt.getNumberReceipt(), e.getMessage());
            qrCodeDataUri = createDataUriFromClasspath("/img/qr-code.png", "image/png");
        }

        StringBuilder qrSection = new StringBuilder();
        qrSection.append("<td class=\"qr-column-payment\">\n");
        qrSection.append("    <table class=\"payment-layout-table\">\n");
        qrSection.append("        <tbody>\n");
        qrSection.append("            <tr>\n");
        qrSection.append("                <td class=\"payment-details\">\n");
        qrSection.append("                    <h4>Төлөөгө / К оплате:</h4>\n");
        qrSection.append("                    <table class=\"payment-details-table\">\n");
        qrSection.append("                        <tbody>\n");

        for (UnifiedReceiptBlock block : receipt.getBlocks()) {
            if (block.getSupplier() != null) {
                BigDecimal blockAmountToPay = block.getTotalAmount();

                if (blockAmountToPay == null || blockAmountToPay.compareTo(BigDecimal.ZERO) < 0) {
                    blockAmountToPay = BigDecimal.ZERO;
                }

                String supplierName = block.getSupplier().getName();

                qrSection.append("                            <tr>\n");
                qrSection
                        .append("                                <td>")
                        .append(escapeHtml(supplierName))
                        .append(":</td>\n");
                qrSection
                        .append("                                <td class=\"amount-cell\"><strong>")
                        .append(formatAmountPlain(blockAmountToPay))
                        .append(" сом</strong></td>\n");
                qrSection.append("                            </tr>\n");
            }
        }

        qrSection.append("                            <tr class=\"payment-details-total-row\">\n");
        qrSection.append("                                <td><strong>ЖАЛПЫ ТӨЛӨМ / ИТОГО К ОПЛАТЕ:</strong></td>\n");
        qrSection
                .append("                                <td class=\"amount-cell\"><strong>")
                .append(formatAmountPlain(totalAmountToPay))
                .append(" сом</strong></td>\n");
        qrSection.append("                            </tr>\n");

        qrSection.append("                        </tbody>\n");
        qrSection.append("                    </table>\n");
        qrSection.append("                </td>\n");

        qrSection.append("                <td class=\"payment-qr-area\">\n");
        qrSection.append("                    <div class=\"elqr-simple\">\n");
        qrSection
                .append("                        <img class=\"qr-elqr-logo-clean\" src=\"")
                .append(createDataUriFromClasspath("/img/elqr.png", "image/png"))
                .append("\" alt=\"ELQR\" />\n");
        qrSection.append("                        <span class=\"elqr-text-clean\">ELQR</span>\n");
        qrSection.append("                    </div>\n");
        qrSection
                .append("                    <img class=\"qr-placeholder-large\" src=\"")
                .append(qrCodeDataUri)
                .append("\" alt=\"QR-код для оплаты\" />\n");
        qrSection.append(
                "                    <div class=\"qr-scan-text\">Камераны төлөм үчүн бурчайсыз / Наведите камеру для оплаты</div>\n");
        qrSection.append("                </td>\n");

        qrSection.append("            </tr>\n");
        qrSection.append("        </tbody>\n");
        qrSection.append("    </table>\n");
        qrSection.append("</td>\n");

        return qrSection.toString();
    }

    private String generateSupplierBlocksHtml(UnifiedReceipt receipt) {
        String receiptNumber = receipt.getNumberReceipt();

        if (receipt.getBlocks() == null || receipt.getBlocks().isEmpty()) {
            log.debug("📭 No blocks found, generating empty block | Receipt: {}", receiptNumber);
            return generateEmptyBlockHtml(receipt);
        }

        StringBuilder blocks = new StringBuilder();

        long templateLoadStartTime = System.currentTimeMillis();
        String supplierTemplate = loadTemplate(SUPPLIER_BLOCK_TEMPLATE_PATH);

        long minBlockTime = Long.MAX_VALUE;
        long maxBlockTime = 0;

        for (UnifiedReceiptBlock block : receipt.getBlocks()) {
            if (block.getSupplier() != null) {
                long blockStartTime = System.currentTimeMillis();

                Map<String, String> blockData = prepareSupplierBlockData(block, receipt);
                String processedBlock = replacePlaceholders(supplierTemplate, blockData);
                blocks.append(processedBlock);

                long blockDuration = System.currentTimeMillis() - blockStartTime;

                minBlockTime = Math.min(minBlockTime, blockDuration);
                maxBlockTime = Math.max(maxBlockTime, blockDuration);
            }
        }

        return blocks.toString();
    }

    private String generateEmptyBlockHtml(UnifiedReceipt receipt) {
        String emptyTemplate = loadTemplate(EMPTY_BLOCK_TEMPLATE_PATH);

        Map<String, String> data = new HashMap<>();
        data.put("PERIOD", getSafeString(receipt.getPeriod()));
        data.put("EMPTY_MESSAGE", "НЕТ НАЧИСЛЕНИЙ ЗА ДАННЫЙ ПЕРИОД");
        data.put("EMPTY_MESSAGE_KG", "БУЛ МЕЗГИЛДЕ ЭСЕПТЕЛГЕН АКЫЛАР ЖОК");

        return replacePlaceholders(emptyTemplate, data);
    }

    private Map<String, String> prepareSupplierBlockData(UnifiedReceiptBlock block, UnifiedReceipt receipt) {
        String supplierName = block.getSupplier() != null ? block.getSupplier().getName() : "Unknown";

        Map<String, String> data = new HashMap<>();

        String supplierType = determineSupplierType(supplierName);
        CompanyInfo companyInfo = getCompanyInfo(supplierType);

        data.put("SUPPLIER_NAME", escapeHtml(companyInfo.name()));
        data.put("SUPPLIER_INN", escapeHtml(companyInfo.inn()));
        data.put("SUPPLIER_ADDRESS", escapeHtml(companyInfo.address()).replace("\\n", "<br/>"));
        data.put("SUPPLIER_PHONE", escapeHtml(companyInfo.phone()));

        if (receipt.getEstate() != null) {
            Estate estate = receipt.getEstate();
            data.put("BLOCK_ACCOUNT", getSafeString(block.getBlockAccount()));
            data.put("BLOCK_CLIENT_NAME",
                    estate.getEstateSubscriber() != null ?
                            getSafeString(estate.getEstateSubscriber().getFullName()) : "Көрсөтүлгөн эмес / Не указано");
            data.put("BLOCK_ADDRESS", getSafeString(estate.getViewTitleEstate()));
        } else {
            data.put("BLOCK_ACCOUNT", "Көрсөтүлгөн эмес / Не указано");
            data.put("BLOCK_CLIENT_NAME", "Көрсөтүлгөн эмес / Не указано");
            data.put("BLOCK_ADDRESS", "Көрсөтүлгөн эмес / Не указано");
        }

        data.put("BLOCK_DATE", formatDate(block.getBlockDate()));

        BigDecimal amountForPeriod = block.getForThisPeriodAmount();
        BigDecimal debtAtStart = block.getTotalDebt();
        BigDecimal overpaymentAtStart = block.getOverpayment();
        BigDecimal finalTotalAmount = block.getTotalAmount();
        BigDecimal paidAmount = block.getPaidAmount();

        if (amountForPeriod == null) amountForPeriod = BigDecimal.ZERO;
        if (paidAmount == null) paidAmount = BigDecimal.ZERO;
        if (debtAtStart == null) debtAtStart = BigDecimal.ZERO;
        if (overpaymentAtStart == null) overpaymentAtStart = BigDecimal.ZERO;
        if (finalTotalAmount == null) finalTotalAmount = BigDecimal.ZERO;

        if(supplierType.equals("water")) {
            BigDecimal penaltyCharged = block.getPenalty();
            amountForPeriod = amountForPeriod.add(penaltyCharged);
        }

        data.put("BLOCK_PERIOD_AMOUNT", formatAmountPlain(amountForPeriod));
        data.put("BLOCK_DEBT_AMOUNT", formatAmountPlain(debtAtStart));
        data.put("BLOCK_OVERPAYMENT", formatAmountPlain(overpaymentAtStart));
        data.put("BLOCK_TOTAL_AMOUNT", formatAmountPlain(finalTotalAmount));
        data.put("BLOCK_PAID", formatAmountPlain(paidAmount));

        String serviceTable;
        if ("water".equals(supplierType)) {
            serviceTable = generateVodokanalServiceTable(block);
        } else if ("heat".equals(supplierType)) {
            serviceTable = generateTeploSnabServiceTable(block);
        } else if ("tazalyk".equals(supplierType)) {
            serviceTable = generateTazalykServiceTable(block);
        } else {
            serviceTable = "<p>Кызмат колдоого алынбайт / Услуга не поддерживается</p>";
        }

        data.put("SERVICE_TABLE", serviceTable);
        return data;
    }

    private String generateTeploSnabServiceTable(UnifiedReceiptBlock block) {
        BigDecimal debtAtStart = block.getTotalDebt();
        BigDecimal overpaymentAtStart = block.getOverpayment();
        BigDecimal heatingCharged = block.getForThisPeriodAmount();
        BigDecimal penaltyCharged = block.getPenalty();
        BigDecimal paidAmount = block.getPaidAmount();
        BigDecimal finalTotalToPay = block.getTotalAmount();

        if (debtAtStart == null) debtAtStart = BigDecimal.ZERO;
        if (overpaymentAtStart == null) overpaymentAtStart = BigDecimal.ZERO;
        if (heatingCharged == null) heatingCharged = BigDecimal.ZERO;
        if (penaltyCharged == null) penaltyCharged = BigDecimal.ZERO;
        if (paidAmount == null) paidAmount = BigDecimal.ZERO;
        if (finalTotalToPay == null) finalTotalToPay = BigDecimal.ZERO;

        return String.format("""
                        <table class="services-table">
                            <thead>
                                <tr>
                                    <th>Кызмат/Көрсөткүч / Услуга/Показатель</th>
                                    <th>Карыз/Ашыкча төлөм<br/>башталышта / Долг/Переплата<br/>на начало</th>
                                    <th>Эсептелди<br/>(кызмат) / Начислено<br/>(услуга)</th>
                                    <th>Эсептелди<br/>(пеня) / Начислено<br/>(пеня)</th>
                                    <th>Төлөндү / Оплачено</th>
                                    <th class="total-col">Жалпы төлөм / Итого к оплате</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr>
                                    <td>Жылуулук берүү / Теплоснабжение</td>
                                    <td class="center">%s</td> <!-- Отображаем баланс на начало -->
                                    <td class="center">%s</td> <!-- Начислено за отопление -->
                                    <td class="center">%s</td> <!-- Начислено пени -->
                                    <td class="center">%s</td> <!-- Оплачено -->
                                    <td class="center"><strong>%s</strong></td> <!-- Итоговая сумма к оплате -->
                                </tr>
                            </tbody>
                        </table>
                        """,
                overpaymentAtStart.compareTo(BigDecimal.ZERO) > 0
                        ? "-" + formatAmountPlain(overpaymentAtStart)
                        : formatAmountPlain(debtAtStart),

                formatAmountPlain(heatingCharged),
                formatAmountPlain(penaltyCharged),
                formatAmountPlain(paidAmount),
                formatAmountPlain(finalTotalToPay)
        );
    }

    private String generateTazalykServiceTable(UnifiedReceiptBlock block) {
        BigDecimal serviceCharged = block.getForThisPeriodAmount();
        Integer residents = block.getCountLivings();
        BigDecimal tariff = block.getTariff();

        if (serviceCharged == null) serviceCharged = BigDecimal.ZERO;
        if (residents == null || residents == 0) residents = 1;
        if (tariff == null) tariff = BigDecimal.ZERO;

        return String.format("""
                        <table class="services-table">
                            <thead>
                                <tr>
                                    <th>Кызмат / Услуга</th>
                                    <th>Жашагандардын<br/>саны / Кол-во<br/>проживающих</th>
                                    <th>Тариф / Тариф</th>
                                    <th class="total-col">Сумма / Сумма</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr>
                                    <td>Таштанды алып кетүү (Тазалык) / Вывоз ТБО (Тазалык)</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center"><strong>%s</strong></td>
                                </tr>
                            </tbody>
                        </table>
                        """,
                residents.toString(),
                formatAmountPlain(tariff),
                formatAmountPlain(serviceCharged)
        );
    }

    private String loadTemplate(String templatePath) {
        return TEMPLATE_CACHE.computeIfAbsent(
                templatePath,
                path -> {
                    try (InputStream is = getClass().getResourceAsStream(path)) {
                        if (is == null) {
                            log.error("❌ Шаблон не найден: {}", path);
                            throw new RuntimeException("Шаблон не найден: " + path);
                        }
                        try (BufferedReader reader =
                                     new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                            StringBuilder content = new StringBuilder(8192);
                            String line;

                            while ((line = reader.readLine()) != null) {
                                content.append(line).append('\n');
                            }
                            return content.toString();
                        }
                    } catch (IOException e) {
                        log.error("❌ Ошибка загрузки шаблона {}: {}", path, e.getMessage(), e);
                        throw new RuntimeException("Ошибка загрузки шаблона: " + path, e);
                    }
                });
    }

    private String replacePlaceholders(String template, Map<String, String> data) {
        String result = template;

        for (Map.Entry<String, String> entry : data.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue() : "";

            result = result.replace(placeholder, value);
        }
        return result;
    }

    private String determineSupplierType(String supplierName) {
        String name = supplierName.toLowerCase();
        if (name.contains("водоконал")) return "water";
        if (name.contains("тазалык")) return "tazalyk";
        if (name.contains("теплоснабжение") || name.contains("тепло")) return "heat";
        return "universal";
    }

    private CompanyInfo getCompanyInfo(String supplierType) {
        return switch (supplierType) {
            case "water" -> new CompanyInfo(
                    "МП «Токмок Водоканал»",
                    "00508199010010",
                    "Чуйская область, город Токмок,\nул.Ленина, дом 1",
                    "телефон для справок: 03138 32078");
            case "tazalyk" -> new CompanyInfo(
                    "МП «Токмок Тазалык»",
                    "02602202210169",
                    "Чуйская область, Токмок\nул. Ленина, дом 377",
                    "телефон для справок: 146");
            case "heat" -> new CompanyInfo(
                    "МП «Токмок Теплоснабжение»",
                    "40112201710060",
                    "Чуйская область, Токмок\n" + "ул. Шамсинская, дом 59 а.",
                    "телефон для справок: 3-30-96");
            default -> new CompanyInfo("Управляющая Компания", "00000000000000", "г. Бишкек", "");
        };
    }

    private String createDataUriFromClasspath(String resourcePath, String mimeType) {
        try (InputStream inputStream = getClass().getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                log.warn("⚠️ Не удалось найти ресурс в classpath: {}", resourcePath);
                return "";
            }
            byte[] fileContent = readInputStreamToBytes(inputStream);
            String base64String = Base64.getEncoder().encodeToString(fileContent);
            return String.format("data:%s;base64,%s", mimeType, base64String);
        } catch (IOException e) {
            log.error("❌ Ошибка чтения ресурса '{}' из classpath: {}", resourcePath, e.getMessage());
            return "";
        }
    }

    private byte[] readInputStreamToBytes(InputStream inputStream) throws IOException {
        return getBytes(inputStream);
    }

    public static byte[] getBytes(InputStream inputStream) throws IOException {
        try (ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] data = new byte[8192];
            int nRead;
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            return buffer.toByteArray();
        }
    }

    private String getSafeString(Object obj) {
        return obj != null ? obj.toString() : "Не указано";
    }

    private String formatDate(Object dateObj) {
        if (dateObj == null) return "Не указано";

        if (dateObj instanceof LocalDateTime localDateTime) {
            Date dateToFormat = Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());
            return DATE_FORMAT.format(dateToFormat);
        }

        if (dateObj instanceof LocalDate) {
            Date dateToFormat = Date.from(((LocalDate) dateObj).atStartOfDay(ZoneId.systemDefault()).toInstant());
            return DATE_FORMAT.format(dateToFormat);
        }

        return getSafeString(dateObj);
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private void saveAsMetaFile(File tempPdf, UnifiedReceipt receipt) throws IOException {
        String uploadDir = System.getProperty("java.io.tmpdir") + File.separator + ".axelor";
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            log.debug("📁 Upload directory created | Path: {} | Success: {}", uploadDir, created);
        }

        String fullAddress = receipt.getEstate() != null
                ? receipt.getEstate().getViewTitleEstate()
                : "Не указано";

        String period = receipt.getPeriod();

        period = period.replaceAll(" ", "_");
        fullAddress = fullAddress.replaceAll("[^a-zA-Z0-9а-яА-ЯёЁ\\s]", "_").trim();

        String fileName = fullAddress + "_" + period + ".pdf";

        File dest = getFile(tempPdf, dir, fileName);

        MetaFile metaFile = new MetaFile();
        metaFile.setFileName(fileName);
        metaFile.setFilePath(fileName);
        metaFile.setFileSize(dest.length());
        metaFile.setDescription("Квитанция об оплате № " + receipt.getNumberReceipt());
        receipt.setPdfFile(metaFile);
    }

    private static File getFile(File tempPdf, File dir, String fileName) throws IOException {
        File dest = new File(dir, fileName);
        try (InputStream in = new FileInputStream(tempPdf);
             OutputStream out = new FileOutputStream(dest);
             BufferedInputStream bis = new BufferedInputStream(in, 16384);
             BufferedOutputStream bos = new BufferedOutputStream(out, 16384)) {
            byte[] buf = new byte[16384];
            int len;
            while ((len = bis.read(buf)) > 0) {
                bos.write(buf, 0, len);
            }
        }
        return dest;
    }

    @Override
    public void processStableBatches(
            List<Long> receiptIds, ActionResponse response, long totalStartTime) {
        if (receiptIds == null || receiptIds.isEmpty()) {
            response.setError("Список ID для обработки пуст.");
            return;
        }

        final List<UnifiedReceipt> receiptsToProcess;
        try {
            receiptsToProcess = unifiedReceiptRepository.all()
                    .filter("self.id IN :ids")
                    .bind("ids", receiptIds)
                    .fetch();

            logInfo(String.format("✅ Batch fetch complete. Found %d of %d receipts in the database.",
                    receiptsToProcess.size(), receiptIds.size()));

            JPA.runInTransaction(() -> {
                logInfo("🚀 Starting force-initialization of lazy-loaded data...");
                for (UnifiedReceipt receipt : receiptsToProcess) {
                    Hibernate.initialize(receipt.getEstate());
                    if (receipt.getEstate() != null) {
                        Hibernate.initialize(receipt.getEstate().getEstateSubscriber());
                    }

                    Hibernate.initialize(receipt.getBlocks());
                    if (receipt.getBlocks() != null) {
                        for (UnifiedReceiptBlock block : receipt.getBlocks()) {
                            Hibernate.initialize(block.getSupplier());
                        }
                    }
                }
            });

        } catch (Exception e) {
            logError("Критическая ошибка при пакетной выборке или инициализации квитанций. Операция прервана.");
            log.error("Stack trace for fetch/init failure:", e);
            response.setError("Ошибка при получении данных из базы. Операция прервана.");
            return;
        }

        if (receiptsToProcess.size() < receiptIds.size()) {
            Set<Long> foundIds = receiptsToProcess.stream().map(UnifiedReceipt::getId).collect(Collectors.toSet());
            List<Long> missingIds = receiptIds.stream().filter(id -> !foundIds.contains(id)).collect(Collectors.toList());
            log.warn("⚠️ Не удалось найти {} квитанций. ID, которые отсутствуют: {}", missingIds.size(), missingIds);
        }

        List<CompletableFuture<Boolean>> futures =
                receiptsToProcess.stream()
                        .map(
                                receipt ->
                                        CompletableFuture.supplyAsync(
                                                () -> {
                                                    try {
                                                        JPA.runInTransaction(
                                                                () -> {
                                                                    generatePdfAndSaveMetaFile(receipt);
                                                                });
                                                        return true;
                                                    } catch (Exception e) {
                                                        log.error("❌ Ошибка при обработке квитанции ID {}: {}", receipt.getId(), e.getMessage());
                                                        log.debug("Stack trace for failed receipt ID {}", receipt.getId(), e);
                                                        return false;
                                                    }
                                                },
                                                executor))
                        .toList();

        CompletableFuture<Void> allOf =
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

        try {
            allOf.get();
        } catch (Exception e) {
            log.error("❌ Критическая ошибка при ожидании завершения пакетной обработки", e);
            Thread.currentThread().interrupt();
        }

        pdfBuilderPool.logStatistics();
        PdfResourceCache.logCacheStats();
    }

    @Override
    public void generateReceiptPdfForEstates(List<Long> estateIds) {
        if (estateIds == null || estateIds.isEmpty()) {
            logError("Список ID недвижимостей пуст");
            return;
        }

        LocalDate currentPeriod = LocalDate.now().withDayOfMonth(1);
        generateReceiptPdfForEstatesBatch(estateIds, currentPeriod, null);
    }

    @Override
    public void generateReceiptPdfForEstatesInternal(List<Long> estateIds, LocalDate periodDate) {
        generateReceiptPdfForEstatesBatch(estateIds, periodDate, null);
    }

    @Override
    public void generateReceiptPdfForEstatesBatch(
            List<Long> estateIds, LocalDate periodDate, ActionResponse response) {
        if (estateIds == null || estateIds.isEmpty()) {
            if (response != null) response.setError("Список недвижимостей для обработки пуст.");
            return;
        }
        if (periodDate == null) {
            periodDate = LocalDate.now().withDayOfMonth(1);
        }

        if (executor == null) {
            log.error("FATAL: ExecutorService is not injected! Parallel processing is impossible.");
            if (response != null)
                response.setError("Критическая ошибка конфигурации: пул потоков не инициализирован.");
            return;
        }

        LocalDate finalPeriodDate = periodDate;

        Map<Long, Estate> estatesById = estateRepository.all()
                .filter("self.id IN :ids")
                .bind("ids", estateIds)
                .fetch()
                .stream()
                .collect(Collectors.toMap(Estate::getId, e -> e));

        List<UnifiedReceipt> allExistingReceipts = unifiedReceiptRepository.all()
                .filter("self.estate.id IN :estateIds AND self.periodDate = :date")
                .bind("estateIds", estateIds)
                .bind("date", finalPeriodDate)
                .fetch();

        Map<Long, List<UnifiedReceipt>> receiptsByEstateId = allExistingReceipts.stream()
                .collect(Collectors.groupingBy(r -> r.getEstate().getId()));

        List<CompletableFuture<PdfGenerationResult>> futures =
                estateIds.stream()
                        .map(
                                estateId ->
                                        CompletableFuture.supplyAsync(
                                                () -> {
                                                    try {
                                                        Estate estate = estatesById.get(estateId);
                                                        List<UnifiedReceipt> existingReceipts =
                                                                receiptsByEstateId.getOrDefault(estateId, Collections.emptyList());

                                                        if (estate == null) {
                                                            return new PdfGenerationResult(estateId, "Estate not found");
                                                        }

                                                        UnifiedReceipt receipt =
                                                                createConsolidatedReceipt(
                                                                        estate, finalPeriodDate, existingReceipts);

                                                        String htmlContent = generateHtmlFromTemplate(receipt);
                                                        File tempPdf = File.createTempFile("receipt-" + estateId + "-", ".pdf");
                                                        convertHtmlToPdfWithIText(htmlContent, tempPdf);

                                                        return new PdfGenerationResult(estateId, receipt, tempPdf);
                                                    } catch (Exception e) {
                                                        log.error("❌ Estate ID {} failed in PDF generation phase", estateId, e);
                                                        return new PdfGenerationResult(estateId, e.getMessage());
                                                    }
                                                },
                                                executor))
                        .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        List<PdfGenerationResult> results =
                futures.stream().map(CompletableFuture::join).toList();

        List<PdfGenerationResult> successfulResults =
                results.stream().filter(r -> r.success).toList();

        try {
            final int BATCH_SIZE = 50;

            for (int i = 0; i < successfulResults.size(); i += BATCH_SIZE) {
                List<PdfGenerationResult> batch =
                        successfulResults.subList(i, Math.min(i + BATCH_SIZE, successfulResults.size()));

                JPA.runInTransaction(
                        () -> {
                            EntityManager em = JPA.em();

                            Map<Long, Estate> estateCache = new HashMap<>();
                            for (PdfGenerationResult result : batch) {
                                assert result.receipt != null;
                                Long estateId = result.receipt.getEstate().getId();
                                if (!estateCache.containsKey(estateId)) {
                                    Estate estate = em.find(Estate.class, estateId);
                                    estateCache.put(estateId, estate);
                                }
                            }

                            List<MetaFile> metaFiles = new ArrayList<>();
                            List<UnifiedReceipt> receipts = new ArrayList<>();

                            for (PdfGenerationResult result : batch) {
                                try {
                                    assert result.receipt != null;
                                    Estate managedEstate = estateCache.get(result.receipt.getEstate().getId());
                                    result.receipt.setEstate(managedEstate);

                                    saveAsMetaFile(result.tempPdfFile, result.receipt);
                                    metaFiles.add(result.receipt.getPdfFile());
                                    receipts.add(result.receipt);

                                } catch (Exception e) {
                                    log.error(
                                            "Error preparing result for estate {}: {}", result.estateId, e.getMessage());
                                    throw new RuntimeException(e);
                                }
                            }

                            for (MetaFile metaFile : metaFiles) {
                                em.persist(metaFile);
                            }

                            em.flush();

                            for (UnifiedReceipt receipt : receipts) {
                                em.persist(receipt);
                            }

                            em.flush();
                        });
            }
        } catch (Exception e) {
            log.error("❌ Critical error during optimized batch save", e);
            if (response != null)
                response.setError("Критическая ошибка при оптимизированном сохранении в БД.");
        } finally {
            results.forEach(
                    r -> {
                        if (r.tempPdfFile != null) r.tempPdfFile.delete();
                    });
        }

        long successCount = successfulResults.size();
        long errorCount = results.size() - successCount;

        if (response != null) {
            if (errorCount == 0) {
                response.setInfo(String.format("✅ Успешно создано %d квитанций.", successCount));
            }
        }
    }

    private UnifiedReceipt createConsolidatedReceipt(
            Estate estate, LocalDate periodDate, List<UnifiedReceipt> existingReceipts) {
        UnifiedReceipt consolidatedReceipt = new UnifiedReceipt();
        consolidatedReceipt.setEstate(estate);
        consolidatedReceipt.setPeriodDate(periodDate);
        consolidatedReceipt.setGenerationDate(LocalDateTime.now());

        String receiptNumber =
                String.format(
                        "UNIFIED-%d-%s",
                        estate.getId(), periodDate.format(DateTimeFormatter.ofPattern("yyyyMM")));
        consolidatedReceipt.setNumberReceipt(receiptNumber);

        String periodText =
                periodDate.format(DateTimeFormatter.ofPattern("LLLL yyyy", new Locale("ru")));
        consolidatedReceipt.setPeriod(periodText);

        List<UnifiedReceiptBlock> consolidatedBlocks = new ArrayList<>();

        BigDecimal totalAmountToPay = BigDecimal.ZERO;
        BigDecimal totalDebtOverall = BigDecimal.ZERO;

        if (!existingReceipts.isEmpty()) {
            Map<Long, List<UnifiedReceiptBlock>> blocksBySupplier = new HashMap<>();

            for (UnifiedReceipt receipt : existingReceipts) {
                if (receipt.getBlocks() != null) {
                    for (UnifiedReceiptBlock block : receipt.getBlocks()) {
                        if (block.getSupplier() != null) {
                            Long supplierId = block.getSupplier().getId();
                            blocksBySupplier.computeIfAbsent(supplierId, k -> new ArrayList<>()).add(block);
                        }
                    }
                }
            }

            for (Map.Entry<Long, List<UnifiedReceiptBlock>> entry : blocksBySupplier.entrySet()) {
                UnifiedReceiptBlock consolidatedBlock =
                        consolidateBlocksForSupplier(entry.getValue(), consolidatedReceipt, periodDate);
                consolidatedBlocks.add(consolidatedBlock);

                BigDecimal blockTotal = consolidatedBlock.getTotalAmount();
                if (blockTotal != null && blockTotal.compareTo(BigDecimal.ZERO) > 0) {
                    totalAmountToPay = totalAmountToPay.add(blockTotal);
                }

                BigDecimal blockDebt = consolidatedBlock.getTotalDebt();
                if (blockDebt != null && blockDebt.compareTo(BigDecimal.ZERO) > 0) {
                    totalDebtOverall = totalDebtOverall.add(blockDebt);
                }
            }
        }

        consolidatedReceipt.setBlocks(consolidatedBlocks);
        consolidatedReceipt.setTotalAmount(totalAmountToPay);
        consolidatedReceipt.setTotalDebt(totalDebtOverall);
        return consolidatedReceipt;
    }

    private UnifiedReceiptBlock createEmptyBlock(UnifiedReceipt receipt, LocalDate periodDate) {
        UnifiedReceiptBlock emptyBlock = new UnifiedReceiptBlock();
        emptyBlock.setReceipt(receipt);
        emptyBlock.setBlockDate(periodDate);
        emptyBlock.setTotalAmount(BigDecimal.ZERO);
        emptyBlock.setTotalDebt(BigDecimal.ZERO);
        emptyBlock.setForThisPeriodAmount(BigDecimal.ZERO);
        emptyBlock.setBlockAccount(receipt.getEstate().getEstateAccount());

        String emptyBlockHtml = generateEmptyBlockHtml(receipt);
        emptyBlock.setBlockHtml(emptyBlockHtml);

        return emptyBlock;
    }

    private UnifiedReceiptBlock consolidateBlocksForSupplier(
            List<UnifiedReceiptBlock> blocks, UnifiedReceipt receipt, LocalDate periodDate) {
        if (blocks.isEmpty()) {
            return createEmptyBlock(receipt, periodDate);
        }

        UnifiedReceiptBlock firstBlock = blocks.get(0);
        UnifiedReceiptBlock consolidatedBlock = new UnifiedReceiptBlock();

        consolidatedBlock.setReceipt(receipt);
        consolidatedBlock.setSupplier(firstBlock.getSupplier());
        consolidatedBlock.setBlockDate(periodDate);
        consolidatedBlock.setBlockAccount(receipt.getEstate().getEstateAccount());

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;
        BigDecimal forThisPeriodAmount = BigDecimal.ZERO;
        BigDecimal overpayment = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;
        BigDecimal penalty = BigDecimal.ZERO;

        for (UnifiedReceiptBlock block : blocks) {
            if (block.getTotalAmount() != null) totalAmount = totalAmount.add(block.getTotalAmount());
            if (block.getTotalDebt() != null) totalDebt = totalDebt.add(block.getTotalDebt());
            if (block.getForThisPeriodAmount() != null)
                forThisPeriodAmount = forThisPeriodAmount.add(block.getForThisPeriodAmount());
            if (block.getOverpayment() != null) overpayment = overpayment.add(block.getOverpayment());
            if (block.getPaidAmount() != null) paidAmount = paidAmount.add(block.getPaidAmount());
            if (block.getPenalty() != null) penalty = penalty.add(block.getPenalty());
        }

        consolidatedBlock.setTotalAmount(totalAmount);
        consolidatedBlock.setTotalDebt(totalDebt);
        consolidatedBlock.setForThisPeriodAmount(forThisPeriodAmount);
        consolidatedBlock.setOverpayment(overpayment);
        consolidatedBlock.setPaidAmount(paidAmount);
        consolidatedBlock.setPenalty(penalty);
        return consolidatedBlock;
    }

    private String generateVodokanalServiceTable(UnifiedReceiptBlock block) {
        String waterStartReading = getSafeString(block.getWaterMeterStartReading());
        String waterEndReading = getSafeString(block.getWaterMeterEndReading());
        BigDecimal waterConsumption = block.getWaterConsumption();
        BigDecimal waterTariff = block.getWaterTariff();
        BigDecimal waterCharged = block.getWaterCharged();
        BigDecimal waterRecalculation = block.getWaterRecalculation();
        BigDecimal waterSubtotal = block.getWaterSubtotal();
        BigDecimal waterTaxes = block.getWaterTaxes();

        String sewerageStartReading = getSafeString(block.getSewerageMeterStartReading());
        String sewerageEndReading = getSafeString(block.getSewerageMeterEndReading());
        BigDecimal sewerageConsumption = block.getSewerageConsumption();
        BigDecimal sewerageTariff = block.getSewerageTariff();
        BigDecimal sewerageCharged = block.getSewerageCharged();
        BigDecimal sewerageRecalculation = block.getSewerageRecalculation();
        BigDecimal sewerageSubtotal = block.getSewerageSubtotal();
        BigDecimal sewerageTaxes = block.getSewerageTaxes();

        return String.format("""
                        <table class="services-table">
                            <thead>
                                <tr>
                                    <th>Кызмат / Услуга</th>
                                    <th>Баштапкы<br/>көрсөткүчтөр / Начальные<br/>показания</th>
                                    <th>Учурдагы<br/>көрсөткүчтөр / Текущие<br/>показания</th>
                                    <th>Керектөө, м³ / Расход, м³</th>
                                    <th>Тариф / Тариф</th>
                                    <th>Эсептелди / Начислено</th>
                                    <th>Жыйынтык/НП / Сбор/НП</th>
                                    <th>Кайра эсептөө / Перерасчет</th>
                                    <th class="total-col">Жалпы / Итого</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr>
                                    <td>Суу менен камсыз кылуу / Водоснабжение</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center"><strong>%s</strong></td>
                                </tr>
                                <tr>
                                    <td>Суу агызуу (агымдык) / Водоотведение (стоки)</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center">%s</td>
                                    <td class="center"><strong>%s</strong></td>
                                </tr>
                            </tbody>
                        </table>
                        
                        """,
                waterStartReading,
                waterEndReading,
                formatAmountPlain(waterConsumption),
                formatAmountPlain(waterTariff),
                formatAmountPlain(waterCharged),
                formatAmountPlain(waterTaxes),
                formatAmountPlain(waterRecalculation),
                formatAmountPlain(waterSubtotal),

                sewerageStartReading != null ? sewerageStartReading : waterStartReading,
                sewerageEndReading != null ? sewerageEndReading : waterEndReading,
                formatAmountPlain(sewerageConsumption != null ? sewerageConsumption : BigDecimal.ZERO),
                formatAmountPlain(sewerageTariff),
                formatAmountPlain(sewerageCharged),
                formatAmountPlain(sewerageTaxes),
                formatAmountPlain(sewerageRecalculation),
                formatAmountPlain(sewerageSubtotal)
        );
    }

    private void logInfo(String message) {
        String timestamp = LocalDateTime.now().format(timeFormatter);
        log.info("[{}] ℹ️ {}", timestamp, message);
    }
    private void logError(String message) {
        String timestamp = LocalDateTime.now().format(timeFormatter);
        log.error("[{}] ❌ {}", timestamp, message);
    }

    private String formatAmountPlain(BigDecimal amount) {
        return UnifiedReceiptServiceUtil.formatDecimal(amount);
    }
}
