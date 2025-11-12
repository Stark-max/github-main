package com.axelor.apps.telephony.utils;

import com.axelor.apps.telephony.db.TelephonyCall;
import com.axelor.apps.telephony.db.repo.TelephonyCallManagementRepository;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import com.axelor.meta.db.MetaFile;
import com.axelor.meta.db.repo.MetaFileRepository;
import com.google.inject.Singleton;
import java.io.File;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class CallRecordingService {

  private static final Logger logger = LoggerFactory.getLogger(CallRecordingService.class);

  /**
   * Сохраняет запись звонка. Если файл по указанному пути существует, создаётся (или используется
   * существующий) MetaFile, после чего обновляется объект TelephonyCall.
   *
   * @param call объект звонка, для которого обновляется информация о записи
   * @param recordingPath путь к файлу записи на диске
   */
  public void saveCallRecording(TelephonyCall call, String recordingPath) {
    File file = new File(recordingPath);
    if (!file.exists()) {
      logger.warn("Файл записи не найден по пути: {}", recordingPath);
      return;
    }
    // Попытка найти существующий MetaFile по пути записи
    MetaFileRepository metaFileRepo = Beans.get(MetaFileRepository.class);
    MetaFile metaFile =
        Query.of(MetaFile.class)
            .filter("self.filePath = :path")
            .bind("path", recordingPath)
            .fetchOne();

    if (metaFile == null) {
      metaFile = new MetaFile();
      metaFile.setFilePath(recordingPath);
      metaFile.setFileName(call.getSourceIdentifier());
      metaFile.setFileSize(file.length());
      metaFile.setFileType(getFileExtension(file.getName()));
      metaFile.setDescription("Call recording: " + call.getSourceIdentifier());
      metaFileRepo.save(metaFile);
      logger.info(
          "Создан новый MetaFile для записи звонка с sourceIdentifier={}",
          call.getSourceIdentifier());
    } else {
      logger.info("Используется существующий MetaFile с id={} для записи звонка", metaFile.getId());
    }
    // Обновление объекта звонка с информацией о записи
    call.setRecordingPath(metaFile);
    Beans.get(TelephonyCallManagementRepository.class).save(call);
    logger.info(
        "Запись звонка сохранена для звонка с sourceIdentifier={}", call.getSourceIdentifier());
  }

  /**
   * Получает файл записи звонка.
   *
   * @param call объект звонка, для которого требуется получить файл записи
   * @return объект File, если запись существует и файл найден на диске, иначе null
   */
  public File getCallRecording(TelephonyCall call) {
    MetaFile metaFile = call.getRecordingPath();
    if (metaFile == null) {
      logger.warn(
          "Запись для звонка с sourceIdentifier={} отсутствует", call.getSourceIdentifier());
      return null;
    }
    File file = new File(metaFile.getFilePath());
    if (!file.exists()) {
      logger.warn(
          "Файл записи не найден по пути: {} для звонка с sourceIdentifier={}",
          metaFile.getFilePath(),
          call.getSourceIdentifier());
      return null;
    }
    return file;
  }

  /**
   * Вспомогательный метод для получения расширения файла.
   *
   * @param fileName имя файла
   * @return расширение файла или пустую строку, если оно не найдено
   */
  private String getFileExtension(String fileName) {
    int dotIndex = fileName.lastIndexOf('.');
    if (dotIndex != -1 && dotIndex < fileName.length() - 1) {
      return fileName.substring(dotIndex + 1);
    }
    return "";
  }
}
