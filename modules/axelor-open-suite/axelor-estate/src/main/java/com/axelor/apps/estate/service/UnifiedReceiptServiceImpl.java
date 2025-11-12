package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.estate.db.DataImportWizard;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.db.repo.UnifiedReceiptRepository;
import com.axelor.apps.estate.util.UnifiedReceiptServiceUtil;
import com.axelor.db.JPA;
import com.axelor.inject.Beans;
import com.axelor.meta.db.MetaFile;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import com.google.common.collect.Lists;
import com.google.inject.Inject;
import org.hibernate.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.persistence.EntityManager;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class UnifiedReceiptServiceImpl implements UnifiedReceiptService {

    private final Logger log = LoggerFactory.getLogger(getClass());

    @Inject private final UnifiedReceiptRepository unifiedReceiptRepository;
    @Inject private final EstateRepository estateRepository;

    private static final int MEMORY_BATCH_SIZE = 2000;
    private static final int MAX_PARALLEL_THREADS = 6;
    private static final int PARTITION_SIZE = 5000;

    private final List<SupplierDataProcessor> processors;
    private final SupplierDataProcessor defaultProcessor;

    private final DateTimeFormatter formatter =
            DateTimeFormatter.ofPattern("LLLL yyyy", new Locale("ru"));

    private final DateTimeFormatter fileDateFormatter = DateTimeFormatter.ofPattern("M/d/yy");

    private final AtomicLong estateIdGenerator = new AtomicLong();
    private final AtomicLong receiptIdGenerator = new AtomicLong();
    private final AtomicLong blockIdGenerator = new AtomicLong();

    private static final String UPDATE_ESTATE_HEATING_ACCOUNT_SQL =
            "UPDATE estate_estate SET heating_account = ? WHERE id = ?";

    private static final String UPDATE_ESTATE_TAZALYK_ACCOUNT_SQL =
            "UPDATE estate_estate SET sewerage_account = ? WHERE id = ?";

    private static final String UPDATE_ESTATE_VODOKANAL_ACCOUNT_SQL =
            "UPDATE estate_estate SET water_account = ? WHERE id = ?";

    private static final String INSERT_RECEIPT_SQL =
            "INSERT INTO estate_unified_receipt (id, estate, period_date, number_receipt, generation_date, status, total_amount, total_debt, period, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0)";

    private static final String INSERT_BLOCK_SQL =
            "INSERT INTO estate_unified_receipt_block ("
                    + "id, receipt, supplier, total_amount, total_debt, overpayment, penalty, paid_amount, "
                    + "for_this_period_amount, count_livings, block_account, block_date, "
                    + "water_meter_start_reading, water_meter_end_reading, water_consumption, water_tariff, water_charged, water_recalculation, water_subtotal, water_taxes,"
                    + "sewerage_meter_start_reading, sewerage_meter_end_reading, sewerage_consumption, sewerage_tariff, sewerage_charged, sewerage_recalculation, sewerage_subtotal, sewerage_taxes, tariff,"
                    + "version) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)";

    private static final String UPDATE_BLOCK_SQL =
            "UPDATE estate_unified_receipt_block SET "
                    + "total_amount = ?, total_debt = ?, overpayment = ?, penalty = ?, paid_amount = ?, "
                    + "for_this_period_amount = ?, count_livings = ?, block_account = ?, block_date = ?, "
                    + "water_meter_start_reading = ?, water_meter_end_reading = ?, water_consumption = ?, water_tariff = ?, water_charged = ?, water_recalculation = ?, water_subtotal = ?, water_taxes = ?,"
                    + "sewerage_meter_start_reading = ?, sewerage_meter_end_reading = ?, sewerage_consumption = ?, sewerage_tariff = ?, sewerage_charged = ?, sewerage_recalculation = ?, sewerage_subtotal = ?, sewerage_taxes = ?, tariff = ?,"
                    + "version = version + 1 WHERE id = ?";


    public record AddrParts(String streetName, Integer houseNum, String liter, Integer flatNum) {
    }

    private static class GlobalCache {
        final ConcurrentHashMap<String, Long> partnerIds = new ConcurrentHashMap<>();
        final ConcurrentHashMap<String, Long> estateIdsByAddressKey = new ConcurrentHashMap<>();
        final ConcurrentHashMap<String, StreetInfo> streetInfoByNormalizedName =
                new ConcurrentHashMap<>();
        final ConcurrentHashMap<String, Long> receiptIds = new ConcurrentHashMap<>();
        final ConcurrentHashMap<String, Long> existingBlocks = new ConcurrentHashMap<>();
    }

    private static class JdbcBatchData {
        final List<ReceiptData> newReceipts = new ArrayList<>();
        final List<ReceiptUpdateData> receiptUpdates = new ArrayList<>();
        final List<BlockData> blocks = new ArrayList<>();
        final List<BlockUpdateData> blockUpdates = new ArrayList<>();
        final List<EstateAccountUpdateData> estateAccountUpdates = new ArrayList<>();
    }

    private record EstateAccountUpdateData(Long estateId, String accountNumber, String sql) {
    }

    public record StreetInfo(Long id, String originalName) {
    }

    private record ReceiptData(
            Long id,
            Long estateId,
            LocalDate periodDate,
            String numberReceipt,
            LocalDateTime generationDate,
            String status,
            String period,
            BigDecimal totalAmount,
            BigDecimal totalDebt,
            BigDecimal forThisPeriodAmount) {
    }

    private record ReceiptUpdateData(
            long receiptId,
            BigDecimal amountDelta,
            BigDecimal debtDelta,
            BigDecimal forThisPeriodAmount) {
    }

    private record BlockData(
            Long id, Long receiptId, Long supplierId,
            BigDecimal totalAmount, BigDecimal totalDebt, BigDecimal overpayment, BigDecimal penalty,
            BigDecimal paidAmount,
            BigDecimal forThisPeriodAmount, Integer countLiving, String blockAccount, LocalDate blockDate,
            String waterMeterStartReading, String waterMeterEndReading, BigDecimal waterConsumption,
            BigDecimal waterTariff, BigDecimal waterCharged, BigDecimal waterRecalculation, BigDecimal waterSubtotal,
            String sewerageMeterStartReading, String sewerageMeterEndReading, BigDecimal sewerageConsumption,
            BigDecimal sewerageTariff, BigDecimal sewerageCharged, BigDecimal sewerageRecalculation,
            BigDecimal sewerageSubtotal, BigDecimal waterTaxes, BigDecimal sewerageTaxes, BigDecimal tariff
    ) {
    }

    private record BlockUpdateData(
            Long id,
            BigDecimal totalAmount, BigDecimal totalDebt, BigDecimal overpayment, BigDecimal penalty,
            BigDecimal paidAmount,
            BigDecimal forThisPeriodAmount, Integer countLiving, String blockAccount, LocalDate blockDate,
            String waterMeterStartReading, String waterMeterEndReading, BigDecimal waterConsumption,
            BigDecimal waterTariff, BigDecimal waterCharged, BigDecimal waterRecalculation, BigDecimal waterSubtotal,
            String sewerageMeterStartReading, String sewerageMeterEndReading, BigDecimal sewerageConsumption,
            BigDecimal sewerageTariff, BigDecimal sewerageCharged, BigDecimal sewerageRecalculation,
            BigDecimal sewerageSubtotal, BigDecimal waterTaxes, BigDecimal sewerageTaxes, BigDecimal tariff
    ) {
    }

    @Inject
    public UnifiedReceiptServiceImpl(
            UnifiedReceiptRepository unifiedReceiptRepository, EstateRepository estateRepository) {
        this.unifiedReceiptRepository = unifiedReceiptRepository;
        this.estateRepository = estateRepository;

        this.processors =
                List.of(
                        new TeplosnabDataProcessor(), new TazalykDataProcessor(), new VodokanalDataProcessor());
        this.defaultProcessor = new DefaultDataProcessor();
    }

    @Override
    public void processUpload(ActionRequest request, ActionResponse response) {
        long totalStartTime = System.currentTimeMillis();
        try {
            Context context = request.getContext();
            DataImportWizard wizard = context.asType(DataImportWizard.class);

            Partner supplier = wizard.getSupplier();
            if (supplier == null) {
                response.setError("Необходимо выбрать поставщика.");
                return;
            }
            LocalDate periodDate = LocalDate.of(wizard.getYear(), wizard.getMonth(), 1);

            SupplierDataProcessor processor = getProcessorFor(supplier);
            if (processor instanceof DefaultDataProcessor) {
                response.setError("Для поставщика '" + supplier.getName() + "' не настроен импорт данных.");
                return;
            }

            byte[] fileData = getFileData(wizard.getImportFile());
            if (fileData == null || fileData.length == 0) {
                response.setError("Файл для импорта не найден или пуст.");
                return;
            }

            List<Map<String, String>> records = DataFileParser.parseAndNormalizeFile(fileData, processor);
            if (records.isEmpty()) {
                response.setError("В файле не найдено записей для импорта.");
                return;
            }

            int processedCount = executeImport(records, supplier, periodDate, processor);

            JPA.runInTransaction(
                    () -> {
                        synchronizeSequences(JPA.em());
                    });

            response.setCanClose(true);
            response.setReload(true);
        } catch (IllegalArgumentException e) {
            log.error("[Import] Validation error during import: {}", e.getMessage(), e);
            response.setError(e.getMessage());
        } catch (Exception e) {
            log.error("[Import] A critical error occurred during import process.", e);
            response.setError("Произошла критическая ошибка: " + e.getMessage());
        }
    }

    private int executeImport(
            List<Map<String, String>> records,
            Partner supplier,
            LocalDate periodDate,
            SupplierDataProcessor processor)
            throws InterruptedException, ExecutionException, TimeoutException {
        GlobalCache globalCache = preloadCaches(records, periodDate, supplier);
        initializeIdGenerators();

        final ConcurrentMap<String, Set<String>> skippedStreets = new ConcurrentHashMap<>();

        Map<String, List<Map<String, String>>> groupedByAddress =
                records.parallelStream()
                        .map(
                                record -> {
                                    AddrParts addrParts = processor.parseAddress(record.get("address"));
                                    if (addrParts == null
                                            || addrParts.streetName() == null
                                            || addrParts.houseNum() == null) {
                                        return new AbstractMap.SimpleEntry<String, Map<String, String>>(
                                                "INVALID_ADDRESS", record);
                                    }
                                    String normalizedStreet = normalizeStreetNameForMatching(addrParts.streetName());
                                    String addressKey =
                                            createAddressKey(
                                                    normalizedStreet,
                                                    addrParts.houseNum(),
                                                    addrParts.liter(),
                                                    addrParts.flatNum());
                                    return new AbstractMap.SimpleEntry<>(addressKey, record);
                                })
                        .filter(entry -> entry.getKey() != null && !entry.getKey().equals("INVALID_ADDRESS"))
                        .collect(
                                Collectors.groupingBy(
                                        Map.Entry::getKey,
                                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));

        List<List<Map<String, String>>> receiptDataBatches = new ArrayList<>();
        List<Map<String, String>> currentBatch = new ArrayList<>();

        for (List<Map<String, String>> receiptGroup : groupedByAddress.values()) {
            if (currentBatch.size() + receiptGroup.size() > MEMORY_BATCH_SIZE) {
                receiptDataBatches.add(currentBatch);
                currentBatch = new ArrayList<>();
            }
            currentBatch.addAll(receiptGroup);
        }
        if (!currentBatch.isEmpty()) {
            receiptDataBatches.add(currentBatch);
        }

        final AtomicInteger processedCount = new AtomicInteger(0);
        ExecutorService executor = Executors.newFixedThreadPool(MAX_PARALLEL_THREADS);
        CompletionService<Integer> completionService = new ExecutorCompletionService<>(executor);
        try {
            for (int i = 0; i < receiptDataBatches.size(); i++) {
                final int batchIndex = i;
                final List<Map<String, String>> batch = receiptDataBatches.get(i);

                completionService.submit(
                        () -> processBatchWithJdbc(
                                batch,
                                batchIndex + 1,
                                receiptDataBatches.size(),
                                supplier,
                                periodDate,
                                globalCache,
                                processor,
                                skippedStreets));
            }
            for (int i = 0; i < receiptDataBatches.size(); i++) {
                processedCount.addAndGet(completionService.take().get());
            }
        } finally {
            executor.shutdown();
            executor.awaitTermination(60, TimeUnit.SECONDS);
        }

        forceRecalculateReceiptTotalsAfterImport(periodDate, supplier);
        if (!skippedStreets.isEmpty()) {
            log.warn("==================== SKIPPED STREETS REPORT ====================");
            log.warn(
                    "The following {} unique normalized street keys were not found. "
                            + "This caused records with the listed original names to be skipped:",
                    skippedStreets.size());
            log.warn("---");

            List<String> sortedSkippedKeys = new ArrayList<>(skippedStreets.keySet());
            Collections.sort(sortedSkippedKeys);

            for (String skippedKey : sortedSkippedKeys) {
                Set<String> originalNames = skippedStreets.get(skippedKey);

                String originalNamesStr = originalNames.stream()
                        .map(s -> "'" + s + "'")
                        .collect(Collectors.joining(", "));

                log.warn("FAILED KEY  : '{}'", skippedKey);
                log.warn("  Original(s) : {}", originalNamesStr);
                log.warn("---");
            }

            log.warn("For comparison, here are some valid keys from the database:");
            globalCache.streetInfoByNormalizedName.entrySet().stream()
                    .forEach(entry -> {
                        log.info("  -> Valid Key: '{}', DB Name: '{}'", entry.getKey(), entry.getValue().originalName());
                    });

            log.warn("==================================================================");
        }

        return processedCount.get();
    }

    private Integer processBatchWithJdbc(
            List<Map<String, String>> batch,
            int batchNum,
            int totalBatches,
            Partner supplier,
            LocalDate periodDate,
            GlobalCache globalCache,
            SupplierDataProcessor processor,
            ConcurrentMap<String, Set<String>> skippedStreets) {
        long batchStartTime = System.currentTimeMillis();

        try {
            JPA.runInTransaction(
                    () -> {
                        JdbcBatchData jdbcData = new JdbcBatchData();
                        for (Map<String, String> record : batch) {
                            prepareRecordForJdbc(
                                    record, supplier, periodDate, globalCache, jdbcData, processor, skippedStreets);
                        }
                        executeJdbcBatches(jdbcData);
                    });
            return batch.size();
        } catch (Exception e) {
            log.error("[Import] Failure in batch {}/{}.", batchNum, totalBatches, e);
            throw new RuntimeException("Batch processing failed.", e);
        }
    }

    private void loadReceiptIdsToCache(LocalDate periodDate, ConcurrentHashMap<String, Long> cache) {
        JPA.em()
                .createQuery(
                        "SELECT r.estate.id, r.id FROM UnifiedReceipt r WHERE r.periodDate = :periodDate",
                        Object[].class)
                .setParameter("periodDate", periodDate)
                .getResultStream()
                .filter(row -> row[0] != null)
                .forEach(
                        row -> {
                            String estateIdKey = ((Long) row[0]).toString();
                            Long receiptId = (Long) row[1];
                            cache.put(estateIdKey, receiptId);
                        });
    }

    private void prepareRecordForJdbc(
            Map<String, String> record,
            Partner supplier,
            LocalDate periodDate,
            GlobalCache globalCache,
            JdbcBatchData jdbcData,
            SupplierDataProcessor processor,
            ConcurrentMap<String, Set<String>> skippedStreets) {

        processor.normalizeRecord(record);

        String fullName = record.get("fullName");
        if (fullName == null || fullName.trim().isEmpty()) {
            fullName = record.get("abonent");
            if (fullName != null) {
                record.put("fullName", fullName);
            }
        }

        String accountNumber = record.get("accountNumber");
        String address = record.get("address");

        if (UnifiedReceiptServiceUtil.isEmpty(fullName) || UnifiedReceiptServiceUtil.isEmpty(accountNumber)) {
            return;
        }

        AddrParts addrParts = processor.parseAddress(address);
        if (addrParts == null || addrParts.streetName() == null || addrParts.houseNum() == null) {
            return;
        }

        String originalStreetName = addrParts.streetName().trim();
        String normalizedCleanStreet = normalizeStreetNameForMatching(originalStreetName);

        if (!globalCache.streetInfoByNormalizedName.containsKey(normalizedCleanStreet)) {
            skippedStreets.computeIfAbsent(
                    normalizedCleanStreet,
                    k -> ConcurrentHashMap.newKeySet()
            ).add(originalStreetName);
            return;
        }

        String addressKey =
                createAddressKey(
                        normalizedCleanStreet, addrParts.houseNum(), addrParts.liter(), addrParts.flatNum());

        Long estateId = (addressKey != null) ? globalCache.estateIdsByAddressKey.get(addressKey) : null;

        if (estateId == null) {
            log.warn(
                    "[SKIP] Estate not found by address: '{}'. Generated address key: '{}'. Skipping account: '{}'",
                    address,
                    addressKey,
                    accountNumber);
            return;
        }

        updateSubAccount(supplier, accountNumber, estateId, jdbcData);

        BigDecimal totalAmountDue = UnifiedReceiptServiceUtil.parseDecimal(record.get("totalAmount"));
        BigDecimal debtAtStart = UnifiedReceiptServiceUtil.parseDecimal(record.get("totalDebt"));
        BigDecimal forThisPeriod = UnifiedReceiptServiceUtil.parseDecimal(record.get("amountForPeriod"));
        BigDecimal penalty = UnifiedReceiptServiceUtil.parseDecimal(record.get("penalty"));
        BigDecimal paidAmount = UnifiedReceiptServiceUtil.parseDecimal(record.get("paidAmount"));
        BigDecimal overpayment = UnifiedReceiptServiceUtil.parseDecimal(record.get("overpayment"));
        Integer residents = UnifiedReceiptServiceUtil.parseInteger(record.get("residents"));
        LocalDate blockDate = parseFileDate(record.get("invoiceDate"));
        BigDecimal waterTaxes = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterTaxes"));
        BigDecimal sewerageTaxes = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageTaxes"));
        BigDecimal tariff = UnifiedReceiptServiceUtil.parseDecimal(record.get("tariff"));
        blockDate = (blockDate != null) ? blockDate : LocalDate.now();

        String waterStart = record.get("waterMeterStartReading");
        String waterEnd = record.get("waterMeterEndReading");
        BigDecimal waterConsumption = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterConsumption"));
        BigDecimal waterTariff = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterTariff"));
        BigDecimal waterCharged = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterCharged"));
        BigDecimal waterRecalc = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterRecalculation"));
        BigDecimal waterSubtotal = UnifiedReceiptServiceUtil.parseDecimal(record.get("waterSubtotal"));

        String sewerageStart = record.get("sewerageMeterStartReading");
        String sewerageEnd = record.get("sewerageMeterEndReading");
        BigDecimal sewerageConsumption = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageConsumption"));
        BigDecimal sewerageTariff = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageTariff"));
        BigDecimal sewerageCharged = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageCharged"));
        BigDecimal sewerageRecalc = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageRecalculation"));
        BigDecimal sewerageSubtotal = UnifiedReceiptServiceUtil.parseDecimal(record.get("sewerageSubtotal"));

        if (forThisPeriod == null) {
            if (totalAmountDue != null && debtAtStart != null && paidAmount != null) {
                forThisPeriod = totalAmountDue.subtract(debtAtStart).add(paidAmount);
            } else {
                forThisPeriod = BigDecimal.ZERO;
            }
        }

        Long receiptId;
        String receiptCacheKey = estateId.toString();
        synchronized (globalCache.receiptIds) {
            receiptId = globalCache.receiptIds.get(receiptCacheKey);
            if (receiptId == null) {
                Long newId = receiptIdGenerator.incrementAndGet();
                String receiptNumber = "URCP-" + periodDate.format(DateTimeFormatter.ofPattern("yyyyMM")) + "-" + estateId;
                jdbcData.newReceipts.add(new ReceiptData(newId, estateId, periodDate, receiptNumber, LocalDateTime.now(), "NEW", formatter.format(periodDate), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                receiptId = newId;
                globalCache.receiptIds.put(receiptCacheKey, receiptId);
            }
        }

        String blockKey = createBlockKey(estateId, supplier.getId(), periodDate);
        Long existingBlockId = globalCache.existingBlocks.get(blockKey);
        if (existingBlockId == null) {
            Long newBlockId = blockIdGenerator.incrementAndGet();
            jdbcData.blocks.add(
                    new BlockData(
                            newBlockId, receiptId, supplier.getId(),
                            totalAmountDue, debtAtStart, overpayment, penalty, paidAmount,
                            forThisPeriod, residents, accountNumber, blockDate,
                            waterStart, waterEnd, waterConsumption, waterTariff, waterCharged, waterRecalc, waterSubtotal,
                            sewerageStart, sewerageEnd, sewerageConsumption, sewerageTariff, sewerageCharged, sewerageRecalc, sewerageSubtotal, waterTaxes, sewerageTaxes, tariff
                    )
            );
            globalCache.existingBlocks.put(blockKey, newBlockId);
        } else {
            jdbcData.blockUpdates.add(
                    new BlockUpdateData(
                            existingBlockId,
                            totalAmountDue, debtAtStart, overpayment, penalty, paidAmount,
                            forThisPeriod, residents, accountNumber, blockDate,
                            waterStart, waterEnd, waterConsumption, waterTariff, waterCharged, waterRecalc, waterSubtotal,
                            sewerageStart, sewerageEnd, sewerageConsumption, sewerageTariff, sewerageCharged, sewerageRecalc, sewerageSubtotal, waterTaxes, sewerageTaxes, tariff
                    )
            );

        }

    }

    private LocalDate parseFileDate(String dateStr) {
        if (UnifiedReceiptServiceUtil.isEmpty(dateStr)) return null;
        try {
            return LocalDate.parse(dateStr, fileDateFormatter);
        } catch (DateTimeParseException e) {
            log.warn("Cannot parse date: {}. Expected format: M/d/yy (e.g., 5/24/24)", dateStr);
            return null;
        }
    }

    private void executeJdbcBatches(JdbcBatchData jdbcData) {
        recalculateReceiptTotals(jdbcData);
        Session session = JPA.em().unwrap(Session.class);
        session.doWork(
                conn -> {
                    if (!jdbcData.newReceipts.isEmpty()) {
                        try (PreparedStatement stmt = conn.prepareStatement(INSERT_RECEIPT_SQL)) {
                            for (ReceiptData r : jdbcData.newReceipts) {
                                stmt.setLong(1, r.id());
                                stmt.setLong(2, r.estateId());
                                stmt.setDate(3, Date.valueOf(r.periodDate()));
                                stmt.setString(4, r.numberReceipt());
                                stmt.setTimestamp(5, Timestamp.valueOf(r.generationDate()));
                                stmt.setString(6, r.status());
                                stmt.setBigDecimal(7, r.totalAmount());
                                stmt.setBigDecimal(8, r.totalDebt());
                                stmt.setString(9, r.period());
                                stmt.addBatch();
                            }
                            stmt.executeBatch();
                        }
                    }

                    if (!jdbcData.receiptUpdates.isEmpty()) {
                        jdbcData.receiptUpdates.sort(Comparator.comparing(ReceiptUpdateData::receiptId));

                        String updateSql =
                                "UPDATE estate_unified_receipt SET total_amount = total_amount + ?, total_debt = total_debt + ?, version = version + 1 WHERE id = ?";

                        try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                            for (ReceiptUpdateData u : jdbcData.receiptUpdates) {
                                stmt.setBigDecimal(1, u.amountDelta());
                                stmt.setBigDecimal(2, u.debtDelta());
                                stmt.setLong(3, u.receiptId());
                                stmt.addBatch();
                            }
                            stmt.executeBatch();
                            log.info(
                                    "[JDBC] Updated {} existing receipts by adding new totals.",
                                    jdbcData.receiptUpdates.size());
                        }
                    }

                    if (!jdbcData.blockUpdates.isEmpty()) {
                        try (PreparedStatement stmt = conn.prepareStatement(UPDATE_BLOCK_SQL)) {
                            for (BlockUpdateData u : jdbcData.blockUpdates) {
                                int i = 1;
                                stmt.setBigDecimal(i++, u.totalAmount());
                                stmt.setBigDecimal(i++, u.totalDebt());
                                stmt.setBigDecimal(i++, u.overpayment());
                                stmt.setBigDecimal(i++, u.penalty());
                                stmt.setBigDecimal(i++, u.paidAmount());
                                stmt.setBigDecimal(i++, u.forThisPeriodAmount());
                                stmt.setObject(i++, u.countLiving());
                                stmt.setString(i++, u.blockAccount());
                                stmt.setDate(i++, Date.valueOf(u.blockDate()));
                                stmt.setString(i++, u.waterMeterStartReading());
                                stmt.setString(i++, u.waterMeterEndReading());
                                stmt.setBigDecimal(i++, u.waterConsumption());
                                stmt.setBigDecimal(i++, u.waterTariff());
                                stmt.setBigDecimal(i++, u.waterCharged());
                                stmt.setBigDecimal(i++, u.waterRecalculation());
                                stmt.setBigDecimal(i++, u.waterSubtotal());
                                stmt.setBigDecimal(i++, u.waterTaxes());
                                stmt.setString(i++, u.sewerageMeterStartReading());
                                stmt.setString(i++, u.sewerageMeterEndReading());
                                stmt.setBigDecimal(i++, u.sewerageConsumption());
                                stmt.setBigDecimal(i++, u.sewerageTariff());
                                stmt.setBigDecimal(i++, u.sewerageCharged());
                                stmt.setBigDecimal(i++, u.sewerageRecalculation());
                                stmt.setBigDecimal(i++, u.sewerageSubtotal());
                                stmt.setBigDecimal(i++, u.sewerageTaxes());
                                stmt.setBigDecimal(i++, u.tariff());
                                stmt.setLong(i++, u.id());
                                stmt.addBatch();
                            }
                            stmt.executeBatch();
                            log.info("[JDBC] Updated {} existing blocks with detailed data.", jdbcData.blockUpdates.size());
                        }
                    }

                    if (!jdbcData.blocks.isEmpty()) {
                        try (PreparedStatement stmt = conn.prepareStatement(INSERT_BLOCK_SQL)) {
                            for (BlockData b : jdbcData.blocks) {
                                int i = 1;
                                stmt.setLong(i++, b.id());
                                stmt.setLong(i++, b.receiptId());
                                stmt.setLong(i++, b.supplierId());
                                stmt.setBigDecimal(i++, b.totalAmount());
                                stmt.setBigDecimal(i++, b.totalDebt());
                                stmt.setBigDecimal(i++, b.overpayment());
                                stmt.setBigDecimal(i++, b.penalty());
                                stmt.setBigDecimal(i++, b.paidAmount());
                                stmt.setBigDecimal(i++, b.forThisPeriodAmount());
                                stmt.setObject(i++, b.countLiving());
                                stmt.setString(i++, b.blockAccount());
                                stmt.setDate(i++, Date.valueOf(b.blockDate()));
                                stmt.setString(i++, b.waterMeterStartReading());
                                stmt.setString(i++, b.waterMeterEndReading());
                                stmt.setBigDecimal(i++, b.waterConsumption());
                                stmt.setBigDecimal(i++, b.waterTariff());
                                stmt.setBigDecimal(i++, b.waterCharged());
                                stmt.setBigDecimal(i++, b.waterRecalculation());
                                stmt.setBigDecimal(i++, b.waterSubtotal());
                                stmt.setBigDecimal(i++, b.waterTaxes());
                                stmt.setString(i++, b.sewerageMeterStartReading());
                                stmt.setString(i++, b.sewerageMeterEndReading());
                                stmt.setBigDecimal(i++, b.sewerageConsumption());
                                stmt.setBigDecimal(i++, b.sewerageTariff());
                                stmt.setBigDecimal(i++, b.sewerageCharged());
                                stmt.setBigDecimal(i++, b.sewerageRecalculation());
                                stmt.setBigDecimal(i++, b.sewerageSubtotal());
                                stmt.setBigDecimal(i++, b.sewerageTaxes());
                                stmt.setBigDecimal(i++, b.tariff());
                                stmt.addBatch();
                            }
                            stmt.executeBatch();
                            log.info("[JDBC] Inserted {} new blocks with detailed data.", jdbcData.blocks.size());
                        }
                    }
                    if (!jdbcData.estateAccountUpdates.isEmpty()) {
                        log.info(
                                "[ACCOUNT] Processing {} estate account updates...",
                                jdbcData.estateAccountUpdates.size());

                        Map<String, List<EstateAccountUpdateData>> groupedBySql =
                                jdbcData.estateAccountUpdates.stream()
                                        .collect(Collectors.groupingBy(EstateAccountUpdateData::sql));

                        for (Map.Entry<String, List<EstateAccountUpdateData>> entry : groupedBySql.entrySet()) {
                            String sql = entry.getKey();
                            List<EstateAccountUpdateData> updates = entry.getValue();

                            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                                for (EstateAccountUpdateData update : updates) {
                                    stmt.setString(1, update.accountNumber());
                                    stmt.setLong(2, update.estateId());
                                    stmt.addBatch();
                                }

                                int[] updateCounts = stmt.executeBatch();

                                for (int i = 0; i < updateCounts.length; i++) {
                                    if (updateCounts[i] == 0) {
                                        log.warn(
                                                "[ACCOUNT] No rows updated for estate={}, account={}",
                                                updates.get(i).estateId(),
                                                updates.get(i).accountNumber());
                                    }
                                }

                            } catch (SQLException e) {
                                log.error("[ACCOUNT] Error executing account updates with SQL: {}", sql, e);
                                throw e;
                            }
                        }
                    } else {
                        log.info("[ACCOUNT] No estate account updates to process.");
                    }
                });
    }

    private void initializeIdGenerators() {
        EntityManager em = JPA.em();
        long maxEstateId =
                em.createQuery("SELECT COALESCE(MAX(e.id), 0L) FROM Estate e", Long.class)
                        .getSingleResult();
        long maxReceiptId =
                em.createQuery("SELECT COALESCE(MAX(r.id), 0L) FROM UnifiedReceipt r", Long.class)
                        .getSingleResult();
        long maxBlockId =
                em.createQuery("SELECT COALESCE(MAX(b.id), 0L) FROM UnifiedReceiptBlock b", Long.class)
                        .getSingleResult();

        estateIdGenerator.set(maxEstateId + 1000);
        receiptIdGenerator.set(maxReceiptId + 1000);
        blockIdGenerator.set(maxBlockId + 1000);
        log.debug("ID generators initialized.");
    }

    private GlobalCache preloadCaches(
            List<Map<String, String>> records, LocalDate periodDate, Partner partner)
            throws InterruptedException, ExecutionException, TimeoutException {
        log.debug("Preloading caches...");
        GlobalCache cache = new GlobalCache();

        Set<String> fullNames =
                records.parallelStream()
                        .map(r -> r.get("fullName"))
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

        CompletableFuture<Void> allCachesFuture =
                CompletableFuture.allOf(
                        CompletableFuture.runAsync(
                                () ->
                                        loadIdsToCache(
                                                "SELECT p.fullName, p.id FROM Partner p WHERE p.fullName IN :keys",
                                                fullNames,
                                                cache.partnerIds)),
                        CompletableFuture.runAsync(
                                () -> {
                                    log.info("[Cache] Preloading ALL estates to build address keys...");

                                    String query =
                                            "SELECT e.id, s.nameRu, e.estateNum, e.estateAddLiter, e.estateSubNum "
                                                    + "FROM Estate e LEFT JOIN e.estateDarekStreet s";

                                    JPA.em()
                                            .createQuery(query, Object[].class)
                                            .getResultStream()
                                            .forEach(
                                                    row -> {
                                                        Long estateId = (Long) row[0];
                                                        String streetName = (String) row[1];
                                                        Integer houseNum = (Integer) row[2];
                                                        String liter = (String) row[3];
                                                        Integer flatNum = (Integer) row[4];

                                                        if (streetName != null && houseNum != null) {
                                                            String normalizedStreet = normalizeStreetNameForMatching(streetName);
                                                            String addressKey =
                                                                    createAddressKey(normalizedStreet, houseNum, liter, flatNum);
                                                            if (addressKey != null) {
                                                                cache.estateIdsByAddressKey.put(addressKey, estateId);
                                                            }
                                                        }
                                                    });
                                    log.info(
                                            "[Cache] Preloaded {} estates with address keys.",
                                            cache.estateIdsByAddressKey.size());
                                }),
                        CompletableFuture.runAsync(
                                () -> {
                                    log.info("[Cache] Preloading ALL streets...");
                                    JPA.em()
                                            .createQuery(
                                                    "SELECT s.id, s.nameRu FROM com.axelor.apps.estate.db.DarekStreet s",
                                                    Object[].class)
                                            .getResultStream()
                                            .forEach(
                                                    row -> {
                                                        Long id = (Long) row[0];
                                                        String originalName = (String) row[1];
                                                        if (originalName != null) {
                                                            String normalizedName = normalizeStreetNameForMatching(originalName);
                                                            log.debug(
                                                                    "Street '{}' normalized to '{}'", originalName, normalizedName);
                                                            if (!normalizedName.isEmpty()) {
                                                                cache.streetInfoByNormalizedName.put(
                                                                        normalizedName, new StreetInfo(id, originalName));
                                                            }
                                                        }
                                                    });
                                    log.info(
                                            "[Cache] Preloaded {} streets.", cache.streetInfoByNormalizedName.size());
                                }),
                        CompletableFuture.runAsync(() -> loadReceiptIdsToCache(periodDate, cache.receiptIds)),
                        CompletableFuture.runAsync(
                                () ->
                                        loadExistingBlocksToCache(partner.getId(), periodDate, cache.existingBlocks)));

        allCachesFuture.get(60, TimeUnit.SECONDS);
        log.debug("Caches preloaded successfully.");
        return cache;
    }

    private void recalculateReceiptTotals(JdbcBatchData jdbcData) {
        Map<Long, List<BlockData>> newBlocksByReceipt =
                jdbcData.blocks.stream().collect(Collectors.groupingBy(BlockData::receiptId));

        for (Map.Entry<Long, List<BlockData>> entry : newBlocksByReceipt.entrySet()) {
            Long receiptId = entry.getKey();
            List<BlockData> newBlocks = entry.getValue();

            boolean isNewReceipt = jdbcData.newReceipts.stream().anyMatch(r -> r.id().equals(receiptId));

            BigDecimal amountToPay = BigDecimal.ZERO;
            BigDecimal debtOverall = BigDecimal.ZERO;

            for (BlockData block : newBlocks) {
                if (block.totalAmount() != null) {
                    if (block.totalAmount().compareTo(BigDecimal.ZERO) > 0) {
                        amountToPay = amountToPay.add(block.totalAmount());
                    }
                }
                if (block.totalDebt() != null && block.totalDebt().compareTo(BigDecimal.ZERO) > 0) {
                    debtOverall = debtOverall.add(block.totalDebt());
                }
            }

            if (isNewReceipt) {

                Iterator<ReceiptData> iterator = jdbcData.newReceipts.iterator();
                while (iterator.hasNext()) {
                    ReceiptData receipt = iterator.next();
                    if (receipt.id().equals(receiptId)) {
                        iterator.remove();
                        jdbcData.newReceipts.add(
                                new ReceiptData(
                                        receipt.id(),
                                        receipt.estateId(),
                                        receipt.periodDate(),
                                        receipt.numberReceipt(),
                                        receipt.generationDate(),
                                        receipt.status(),
                                        receipt.period(),
                                        amountToPay,
                                        debtOverall,
                                        receipt.forThisPeriodAmount()));
                        break;
                    }
                }
            } else {
                jdbcData.receiptUpdates.add(
                        new ReceiptUpdateData(receiptId, amountToPay, debtOverall, BigDecimal.ZERO));
            }
        }
    }

    private void loadIdsToCache(
            String query, Set<String> keys, ConcurrentHashMap<String, Long> cache) {
        if (keys.isEmpty()) return;
        for (List<String> partition : Lists.partition(new ArrayList<>(keys), PARTITION_SIZE)) {
            JPA.em()
                    .createQuery(query, Object[].class)
                    .setParameter("keys", partition)
                    .getResultStream()
                    .forEach(row -> cache.put((String) row[0], (Long) row[1]));
        }
    }

    public static String createAddressKey(
            String normalizedCleanStreet, Integer houseNum, String liter, Integer flatNum) {
        if (normalizedCleanStreet == null || normalizedCleanStreet.isEmpty() || houseNum == null) {
            return null;
        }
        String literPart = (liter != null ? liter.toLowerCase().replaceAll("[^a-zа-я0-9]", "") : "");
        String flatPart = (flatNum != null ? flatNum.toString() : "");

        return String.join("-", normalizedCleanStreet, houseNum.toString(), literPart, flatPart);
    }

    public String normalizeStreetNameForMatching(String name) {
        if (name == null) return "";

        String result = name.toLowerCase().replace("ё", "е").trim();

        result = result.replaceAll("^(г\\.?|город|с\\.?|село|с-о|кооп\\.?|дача)\\s*(-|\\s)?", "");
        result = result.replaceAll("^(токмок|бишкек),?\\s*", "");

        result =
                result.replaceAll(
                        "\\b(улица|ул|уч|проспект|пр-т|пр|переулок|пер|заезд|проезд|промзона|пош|жби|заез)\\.?\\b",
                        "");

        result = result.replaceAll("\\s+(д|дом|кв|квартира)\\.?\\s*\\d+.*$", "");
        result = result.replaceAll("\\s+д\\.?\\b", " ");

        result = result.replaceAll("^[\\s\\.]+|[\\s\\.]+$", "");

        result = result.replaceAll("\\s+", " ");

        result = result
                .replaceAll("\\bзкосмодемьянской\\b", "зоикосмодемьянской")
                .replaceAll("\\bолегакошевого\\b", "кошевого")
                .replaceAll("\\bкурчатого\\b", "курчатова")
                .replaceAll("\\bлеманова\\b", "лиманова")
                .replaceAll("\\bпаркова\\b", "парковая")
                .replaceAll("\\bциалковского\\b", "циолковского")
                .replaceAll("\\bмроскова\\b", "мрасковой");

        result =
                result
                        .replaceAll("\\bс\\s+искра\\s+шарабас\\b", "искрашарабас")
                        .replaceAll("\\bс\\.?\\s*искра\\s+шарабас\\b", "искрашарабас")
                        .replaceAll("\\bлебединовка\\s+береговая\\b", "лебединовкабереговая")
                        .replaceAll("\\bс-о\\s+лебединовка\\s+береговая\\b", "лебединовкабереговая")
                        .replaceAll("\\bчуй\\s+проектируемая\\b", "чуйпроектируемая")
                        .replaceAll("\\bс\\.?\\s*чуй\\s+проектируемая\\b", "чуйпроектируемая")
                        .replaceAll("\\bчуй\\s+бригадная\\b", "чуйбригадная")
                        .replaceAll("\\bс\\.?\\s*чуй\\s+бригадная\\b", "чуйбригадная")
                        .replaceAll("\\bчуй\\s+ибраимова\\b", "чуйибраимова")
                        .replaceAll("\\bс\\.?\\s*чуй\\s+ибраимова\\b", "чуйибраимова")
                        .replaceAll("\\bкирова\\s*-\\s*неделина\\b", "кировнеделина")
                        .replaceAll("\\bкирова\\s*-\\s*шамсинская\\b", "кировшамсинская")
                        .replaceAll("\\bленина\\s*-\\s*ворошилова\\b", "ленинаворошилова")
                        .replaceAll("\\bленина\\s*-\\s*з\\.?\\s*космодемьянская\\b", "лениназкосмодемьянская")
                        .replaceAll("\\bленина\\s*-\\s*комсомольская\\b", "ленинакомсомольская")
                        .replaceAll("\\bленина\\s*-\\s*шамсинская\\b", "ленинашамсинская")
                        .replaceAll("\\bсоветская\\s*-\\s*д\\.?\\s*унларова\\b", "советскаядунларова")
                        .replaceAll("\\b50\\s*лет\\s*киргизии\\s+промзона\\b", "пятьдесятлеткиргизиипромзона")
                        .replaceAll("\\bрынок\\s+базар\\b", "рынокбазар");

        result =
                result
                        .replaceAll("\\bпромзона\\b", "промышленная")
                        .replaceAll("\\b50\\s*лет\\s*киргизии\\b", "пятьдесятлеткиргизии")
                        .replaceAll("\\b8\\s*марта\\b", "восьмоемарта")
                        .replaceAll("\\bзои\\s*космодемьянской\\b", "зоикосмодемьянской")
                        .replaceAll("\\bз\\.?\\s*космодемьянская\\b", "зоикосмодемьянской")
                        .replaceAll("\\bтоголок\\s*молдо\\b", "тоголокмолдо")
                        .replaceAll("\\bт[ -]?молдо\\b", "тоголокмолдо")
                        .replaceAll("\\bманап\\s*бия?\\b", "манап бий")
                        .replaceAll("\\bманайбий\\b", "манап бий")
                        .replaceAll("\\bв\\.?\\s*луговая\\b", "верхнелуговая")
                        .replaceAll("\\bверхне\\s*-?\\s*луговая\\b", "верхнелуговая")
                        .replaceAll("\\bн\\.?\\s*луговая\\b", "нижнелуговая")
                        .replaceAll("\\bнижне\\s*-?\\s*луговая\\b", "нижнелуговая")
                        .replaceAll("\\bибрагимова\\s*рр\\b", "ибрагимова")
                        .replaceAll("\\bобъездная\\s*дорога\\b", "объезднаядорога")
                        .replaceAll("\\bобьездная\\b", "объезднаядорога")
                        .replaceAll("\\bдбабаева\\b", "бабаева")
                        .replaceAll("\\bтокмакская\\b", "токмакская")
                        .replaceAll("\\bская\\b", "токмакская")
                        .replaceAll("\\bлесхоз\\b", "лесхозныйный")
                        .replaceAll("\\bлесхозныйный\\b", "лесхозныйный")
                        .replaceAll("\\bкр[ .]армейская\\b", "красноармейская")
                        .replaceAll("дбабаева", "бабаева")
                        .replaceAll("\\bтаджиеваюсупа\\b", "таджиева юсупа")
                        .replaceAll("\\bю.таджиева\\b", "таджиеваюсупа")
                        .replaceAll("\\bю. таджиева\\b", "таджиеваюсупа")
                        .replaceAll("\\bбереговая юг\\b", "береговая")
                        .replaceAll("\\bзкосмодемьянской\\b", "зоикосмодемьянской")
                        .replaceAll("\\bзкосмодемьянской\\b", "зоикосмодемьянской")
                        .replaceAll("\\bинтернациональнаяюг\\b", "интернациональная")
                        .replaceAll("\\bтерешкова\\b", "терешковой")
                        .replaceAll("\\bцентральный\\s*рынок\\b", "центральныйрынок");

        result =
                result
                        .replaceAll("\\bгагарина\\b", "агарина")
                        .replaceAll("\\bсеверная\\b", "еверная")
                        .replaceAll("\\bсеверцева\\b", "еверцева")
                        .replaceAll("\\bсарбагышева\\b", "арбагышева")
                        .replaceAll("\\bсаадаева\\b", "аадаева")
                        .replaceAll("\\bсоветская\\b", "оветская")
                        .replaceAll("\\bспортивная\\b", "портивная")
                        .replaceAll("\\bстадионная\\b", "тадионная")
                        .replaceAll("\\bстанционная\\b", "танционная")
                        .replaceAll("\\bстепная\\b", "тепная")
                        .replaceAll("\\bстроительная\\b", "троительная")
                        .replaceAll("\\bстекольный\\b", "текольный")
                        .replaceAll("\\bсвеклопункт\\b", "веклопункт")
                        .replaceAll("\\bсвердлова\\b", "вердлова")
                        .replaceAll("\\bслободская\\b", "лободская")
                        .replaceAll("\\bсвердлова\\b", "вердлова")
                        .replaceAll("\\bгоголя\\b", "оголя")
                        .replaceAll("\\bгравийная\\b", "равийная")
                        .replaceAll("\\bгромова\\b", "ромова")
                        .replaceAll("\\bгвардейская\\b", "вардейская")
                        .replaceAll("\\bгерцена\\b", "ерцена")
                        .replaceAll("\\bтулебердиева\\b", "тюлебердиева")
                        .replaceAll("\\bбокомбаева\\b", "боконбаева")
                        .replaceAll("\\bкомсомолькая\\b", "комсомольская")
                        .replaceAll("\\bтокмокская\\b", "токмакская")
                        .replaceAll("\\bшамшы\\b", "шамсинская")
                        .replaceAll("\\bдружба\\b", "дружбы")
                        .replaceAll("\\bдзержинская\\b", "дзержинского")
                        .replaceAll("\\bс\\.?\\s*прогресс\\b", "прогресс")
                        .replaceAll("\\bс\\.?\\s*ак-бешим\\b", "акбешим")
                        .replaceAll("\\bак\\s*-?\\s*бешим\\b", "акбешим")
                        .replaceAll("\\bл\\.?\\s*толстого\\b", "толстого")
                        .replaceAll("\\bр\\.?\\s*зорге\\b", "зорге")
                        .replaceAll("\\bм\\.?\\s*расковой\\b", "мрасковой")
                        .replaceAll("\\bколь\\s*-\\s*тор\\b", "кольтор")
                        .replaceAll("\\bак\\s*-\\s*бешим\\b", "акбешим");

        result =
                result
                        .replaceAll("\\bсибраимова\\b", "ибраимова")
                        .replaceAll("\\bвосточная\\b", "восточная")
                        .replaceAll("\\bлтолстого\\b", "толстого")
                        .replaceAll("\\bрзорге\\b", "зорге")
                        .replaceAll("\\bулайманкулова\\b", "комсомольская")
                        .replaceAll("\\bключевая\\b", "ключевая");

        result =
                result
                        .replaceAll("\\b70\\s*лет\\s*октября\\b", "семьдесятлетоктября")
                        .replaceAll("\\b70летоктября\\b", "семьдесятлетоктября")
                        .replaceAll("\\bгорького\\b", "горького")
                        .replaceAll("\\bм\\.?\\s*горького\\b", "горького")
                        .replaceAll("\\bолега кошевого\\b", "кошевого")
                        .replaceAll("\\bо\\.?\\s*кошевого\\b", "кошевого")
                        .replaceAll("\\bлесхозныйный\\b", "лесхозный")
                        .replaceAll("\\bиваницина\\b", "иваницына")
                        .replaceAll("\\bкуйбышева 1й п/р\\b", "куйбышева")
                        .replaceAll("\\bкуйбышева 2й/з-зд\\b", "куйбышева")
                        .replaceAll("\\bкарасуйская\\b", "карасуйский")
                        .replaceAll("\\bучительская\\b", "учительский")
                        .replaceAll("\\bм.роскова\\b", "мрасковой")
                        .replaceAll("\\bпобеды 2-й -зд\\b", "победы")
                        .replaceAll("\\bпобеды 3-й -зд\\b", "победы")
                        .replaceAll("\\bравийная 1-й -зд\\b", "равийная")
                        .replaceAll("\\bтадионная 2\\b", "тадионная")
                        .replaceAll("\\bмк\\b", "мкр")
                        .replaceAll("\\b(\\d+)мк\\b", "$1мкр")
                        .replaceAll("\\bключевая\\b", "ключевая")
                        .replaceAll("\\bлесхозная\\b", "лесхозный")
                        .replaceAll("\\bз.космодемьянской\\b", "зоикосмодемьянской")
                        .replaceAll("\\bинтернациональная -юг\\b", "интернациональная")
                        .replaceAll("\\bкомсомольская юг\\b", "комсомольская")
                        .replaceAll("\\bсулайманкулова\\b", "сулайманкулова");
        return result;
    }

    private byte[] getFileData(MetaFile metaFile) {
        if (metaFile == null) return null;
        try {
            java.io.File file = Beans.get(com.axelor.meta.MetaFiles.class).getPath(metaFile).toFile();
            return Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            log.warn("Could not read import file: {}", e.getMessage());
            return null;
        }
    }

    private SupplierDataProcessor getProcessorFor(Partner supplier) {
        return processors.stream()
                .filter(p -> p.supports(supplier))
                .findFirst()
                .orElse(defaultProcessor);
    }

    private static String createBlockKey(Long estateId, Long supplierId, LocalDate periodDate) {
        return estateId + "-" + supplierId + "-" + periodDate.toString();
    }

    private void loadExistingBlocksToCache(Long supplierId, LocalDate periodDate, ConcurrentHashMap<String, Long> cache) {
        String query =
                "SELECT b.id, r.estate.id FROM UnifiedReceiptBlock b "
                        + "JOIN b.receipt r WHERE b.supplier.id = :supplierId AND r.periodDate = :periodDate";

        JPA.em()
                .createQuery(query, Object[].class)
                .setParameter("supplierId", supplierId)
                .setParameter("periodDate", periodDate)
                .getResultStream()
                .forEach(
                        row -> {
                            Long blockId = (Long) row[0];
                            Long estateId = (Long) row[1];
                            String blockKey = createBlockKey(estateId, supplierId, periodDate);
                            cache.put(blockKey, blockId);
                        });
    }

    private void updateSubAccount(
            Partner supplier, String accountNumber, Long estateId, JdbcBatchData jdbcData) {
        String supplierName = supplier.getName().toLowerCase();
        String updateSql;

        if (supplierName.contains("теплоснабжение")
                || supplierName.contains("тепло")
                || supplierName.contains("отопление")) {
            updateSql = UPDATE_ESTATE_HEATING_ACCOUNT_SQL;
        } else if (supplierName.contains("тазалык")
                || supplierName.contains("канализац")
                || supplierName.contains("сточн")) {
            updateSql = UPDATE_ESTATE_TAZALYK_ACCOUNT_SQL;
        } else if (supplierName.contains("водоканал")
                || supplierName.contains("вода")
                || supplierName.contains("водоснабжение")
                || supplierName.contains("водоконал")) {
            updateSql = UPDATE_ESTATE_VODOKANAL_ACCOUNT_SQL;
        } else {
            log.warn(
                    "[ACCOUNT] Unknown supplier type: '{}'. Available patterns: теплоснабжение/тепло/отопление, тазалык/канализац/сточн, водоканал/вода/водоснабжение. Account '{}' will not be updated.",
                    supplier.getName(),
                    accountNumber);
            return;
        }

        jdbcData.estateAccountUpdates.add(
                new EstateAccountUpdateData(estateId, accountNumber, updateSql));
    }

    private void forceRecalculateReceiptTotalsAfterImport(LocalDate periodDate, Partner supplier) {
        JPA.runInTransaction(
                () -> {
                    String query =
                            """
                                    SELECT DISTINCT r.id, r.estate.id
                                    FROM UnifiedReceipt r
                                    JOIN r.blocks b
                                    WHERE r.periodDate = :periodDate
                                    AND b.supplier.id = :supplierId
                                    """;

                    List<Object[]> receiptData =
                            JPA.em()
                                    .createQuery(query, Object[].class)
                                    .setParameter("periodDate", periodDate)
                                    .setParameter("supplierId", supplier.getId())
                                    .getResultList();

                    for (Object[] data : receiptData) {
                        Long receiptId = (Long) data[0];

                        String blockQuery =
                                """
                                        SELECT b.totalAmount, b.totalDebt
                                        FROM UnifiedReceiptBlock b
                                        WHERE b.receipt.id = :receiptId
                                        """;

                        List<Object[]> blockData =
                                JPA.em()
                                        .createQuery(blockQuery, Object[].class)
                                        .setParameter("receiptId", receiptId)
                                        .getResultList();

                        BigDecimal totalAmountToPay = BigDecimal.ZERO;
                        BigDecimal totalDebtOverall = BigDecimal.ZERO;
                        BigDecimal totalBalance = BigDecimal.ZERO;

                        for (Object[] block : blockData) {
                            BigDecimal blockAmount = (BigDecimal) block[0];
                            BigDecimal blockDebt = (BigDecimal) block[1];

                            if (blockAmount != null) {
                                totalBalance = totalBalance.add(blockAmount);

                                if (blockAmount.compareTo(BigDecimal.ZERO) > 0) {
                                    totalAmountToPay = totalAmountToPay.add(blockAmount);
                                }
                            }
                            if (blockDebt != null && blockDebt.compareTo(BigDecimal.ZERO) > 0) {
                                totalDebtOverall = totalDebtOverall.add(blockDebt);
                            }
                        }

                        String updateQuery =
                                """
                                        UPDATE UnifiedReceipt r
                                        SET r.totalAmount = :totalAmountToPay, r.totalDebt = :totalDebtOverall
                                        WHERE r.id = :receiptId
                                        """;

                        JPA.em()
                                .createQuery(updateQuery)
                                .setParameter("totalAmountToPay", totalAmountToPay)
                                .setParameter("totalDebtOverall", totalDebtOverall)
                                .setParameter("receiptId", receiptId)
                                .executeUpdate();
                    }
                });
    }

    private void synchronizeSequences(EntityManager em) {
        try {
            long maxReceiptId = (Long) em.createQuery("SELECT COALESCE(MAX(id), 0L) FROM UnifiedReceipt").getSingleResult();
            em.createNativeQuery("SELECT setval('estate_unified_receipt_seq', ?, true)")
                    .setParameter(1, maxReceiptId)
                    .getSingleResult();

            long maxBlockId = (Long) em.createQuery("SELECT COALESCE(MAX(id), 0L) FROM UnifiedReceiptBlock").getSingleResult();
            em.createNativeQuery("SELECT setval('estate_unified_receipt_block_seq', ?, true)")
                    .setParameter(1, maxBlockId)
                    .getSingleResult();

            long maxPartnerId =
                    (Long) em.createQuery("SELECT COALESCE(MAX(id), 0L) FROM Partner").getSingleResult();
            em.createNativeQuery("SELECT setval('base_partner_seq', ?, true)")
                    .setParameter(1, maxPartnerId)
                    .getSingleResult();

        } catch (Exception e) {
            log.error(
                    "[DB Sync] Failed to synchronize sequences. This may cause issues with new record creation.",
                    e);
        }
    }
}
