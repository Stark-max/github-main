package com.axelor.apps.telephony.command.updaters;

import com.axelor.apps.telephony.db.CallType;
import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.auth.AuditableRunner;
import com.axelor.db.JPA;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import com.axelor.meta.db.MetaFile;
import com.axelor.meta.db.repo.MetaFileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class AbstractEventUpdater {

  private static final Logger logger = LoggerFactory.getLogger(VarSetEventUpdater.class);
  private static final ObjectMapper objectMapper = new ObjectMapper();

  public abstract void update() throws Exception;

  protected void updateAttrs(TelephonyCall call, String variableName, String variableValue) {
    String currentAttrs = call.getAttrs();
    ObjectNode attrsNode = getAttrsNode(currentAttrs);

    if (variableName != null && !variableName.isEmpty()) {
      attrsNode.put(variableName, variableValue);
      try {
        String updatedAttrs = objectMapper.writeValueAsString(attrsNode);
        call.setAttrs(updatedAttrs);
        // logger.debug("Обновленные attrs для звонка {}: {}", call.getSourceIdentifier(),
        // updatedAttrs);
      } catch (Exception e) {
        logger.error(
            "Не удалось сериализовать attrs для звонка {}: {}",
            call.getSourceIdentifier(),
            e.getMessage());
      }
    }
  }

  protected ObjectNode getAttrsNode(String currentAttrs) {
    ObjectNode attrsNode;
    if (currentAttrs != null && !currentAttrs.isEmpty() && !currentAttrs.equalsIgnoreCase("null")) {
      try {
        attrsNode = (ObjectNode) objectMapper.readTree(currentAttrs);
      } catch (Exception e) {
        logger.error("Не удалось разобрать существующий JSON attrs: {}", currentAttrs, e);
        attrsNode = objectMapper.createObjectNode();
      }
    } else {
      attrsNode = objectMapper.createObjectNode();
    }
    return attrsNode;
  }

  protected void fillDataFromJson(TelephonyCall call) {
    if (call == null) {
      return;
    }
    String currentAttrs = call.getAttrs();
    if (currentAttrs == null || currentAttrs.isEmpty() || "null".equalsIgnoreCase(currentAttrs)) {
      return;
    }
    try {
      JsonNode root = objectMapper.readTree(currentAttrs);
      if (root.has("__DIRECTION")) {
        String callTypeValue = root.get("__DIRECTION").asText();
        logger.info("CallType: {}", callTypeValue);
        CallType callType = getCallTypeByValue(callTypeValue);
        logger.info("Call Type: {}", callType);
        if (callType != null) {
          call.setCallType(callType);
        } else {
          logger.error(
              "Не удалось установить CallType для звонка {}: неизвестный код '{}'",
              call.getSourceIdentifier(),
              callTypeValue);
        }
      }
      if (root.has("__MIXMON_ID")) {
        String mixmonId = root.get("__MIXMON_ID").asText();
        int dotIndex = mixmonId.lastIndexOf('.');
        if (dotIndex != -1) {
          mixmonId = mixmonId.substring(0, dotIndex);
        }
        call.setRecordIdentifier(mixmonId);
      }
      if (root.has("MIXMONITOR_FILENAME")) {
        String filename = root.get("MIXMONITOR_FILENAME").asText();
        JPA.runInTransaction(
            () -> {
              AuditableRunner runner = Beans.get(AuditableRunner.class);
              try {
                runner.run(
                    () -> {
                      MetaFileRepository metaFileRepo = Beans.get(MetaFileRepository.class);
                      MetaFile existing =
                          Query.of(MetaFile.class)
                              .filter("self.filePath = :path")
                              .bind("path", filename)
                              .fetchOne();

                      if (existing != null) {
                        call.setRecordingPath(existing);
                        logger.info(
                            "Уже существующий MetaFile найден, id={} для пути: {}",
                            existing.getId(),
                            filename);
                      } else {
                        MetaFile metaFile = new MetaFile();
                        metaFile.setFileName(call.getSourceIdentifier());
                        metaFile.setFilePath(filename);
                        metaFile.setFileSize(0L);
                        metaFile.setFileType(root.get("__MON_FMT").asText());
                        metaFile.setDescription("Запись звонка: " + call.getSourceIdentifier());
                        metaFileRepo.save(metaFile);
                        call.setRecordingPath(metaFile);
                        logger.info(
                            "Новый MetaFile сохранен для звонка {}: {}, id={}",
                            call.getSourceIdentifier(),
                            filename,
                            metaFile.getId());
                      }
                      return null;
                    });
              } catch (Exception e) {
                throw new RuntimeException(e);
              }
            });
      }
    } catch (Exception e) {
      logger.error(
          "Не удалось извлечь CALLTYPE / __MIXMON_ID / MIXMONITOR_FILENAME из JSON attrs: {}",
          e.getMessage(),
          e);
    }
  }

  protected CallType getCallTypeByValue(String value) {
    for (CallType type : CallType.values()) {
      if (type.getValue().equalsIgnoreCase(value.toLowerCase())) {
        return type;
      }
    }
    logger.error("Неизвестный код CallType '{}'", value);
    return null;
  }
}
