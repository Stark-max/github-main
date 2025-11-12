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
package com.axelor.apps.base.service;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.repo.TraceBackRepository;
import com.axelor.apps.base.exceptions.BaseExceptionMessage;
import com.axelor.dms.db.DMSFile;
import com.axelor.dms.db.repo.DMSFileRepository;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.MetaFiles;
import com.axelor.meta.db.MetaFile;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import java.io.*;
import java.io.BufferedInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import org.apache.commons.io.FileUtils;
import org.apache.tika.Tika;
import org.apache.tika.detect.AutoDetectReader;
import org.apache.tika.exception.TikaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DMSImportWizardServiceImpl implements DMSImportWizardService {

  @Inject private MetaFiles metaFiles;

  private Logger LOG = LoggerFactory.getLogger(getClass());

  @Override
  public void importDMS(MetaFile metaFile) throws AxelorException {
    File file = MetaFiles.getPath(metaFile).toFile();
    if (isAudioFile(file)) {
      try (FileInputStream fis = new FileInputStream(file)) {
        saveAudio(fis, file.getName());
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    } else {
      try (ZipFile zipFile = new ZipFile(file);
          ZipInputStream zipInputStream = validateZip(file)) {
        createDmsTree(zipInputStream, zipFile);
      } catch (IOException | UnsupportedOperationException e) {
        throw new AxelorException(
            TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
            I18n.get(BaseExceptionMessage.DMS_IMPORT_FILE_PROCESS_ERROR));
      }
      throw new AxelorException(
          TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
          I18n.get(BaseExceptionMessage.DMS_IMPORT_PROCESS_SUCCESS_MESSAGE));
    }
  }

  protected ZipInputStream validateZip(File file) throws AxelorException {
    try (AutoDetectReader autoDetectReader = new AutoDetectReader(new FileInputStream(file));
        ZipInputStream zis =
            new ZipInputStream(new FileInputStream(file), autoDetectReader.getCharset())) {
      return zis;
    } catch (IOException | TikaException e) {
      throw new AxelorException(
          TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
          I18n.get(BaseExceptionMessage.DMS_IMPORT_INVALID_ZIP_ERROR));
    }
  }

  @Transactional(rollbackOn = {Exception.class})
  public void createDmsTree(ZipInputStream zipInputStream, ZipFile zipfile) throws IOException {
    ZipEntry zipEntry = zipInputStream.getNextEntry();
    Map<String, DMSFile> dmsMap = new HashMap<>();
    while (zipEntry != null) {
      String fileName = getFileName(zipEntry);
      DMSFile dmsFile = new DMSFile();
      dmsFile.setFileName(fileName);
      String parentName = getParentName(zipEntry, fileName);
      dmsFile.setParent(dmsMap.get(parentName));
      LOG.debug("Praent file: {}", dmsFile.getParent());
      if (zipEntry.isDirectory()) {
        dmsFile.setIsDirectory(true);
        dmsFile = Beans.get(DMSFileRepository.class).save(dmsFile);
        dmsMap.put(zipEntry.getName(), dmsFile);
        LOG.debug("DMS Directory created: {}", dmsFile.getFileName());
      } else {
        String fileType = fileName.substring(fileName.indexOf(".") + 1);
        try {
          File tempDir = File.createTempFile("", "");
          File file = new File(tempDir, fileName);
          InputStream is = zipfile.getInputStream(zipEntry);
          FileUtils.copyInputStreamToFile(is, file);
          MetaFiles.checkType(file);
          MetaFile metaFile = metaFiles.upload(zipInputStream, fileName);
          dmsFile.setMetaFile(metaFile);
          dmsFile = Beans.get(DMSFileRepository.class).save(dmsFile);
          LOG.debug("DMS File created: {}", dmsFile.getFileName());
        } catch (IllegalArgumentException e) {
          LOG.debug("File type is not allowed : {}", fileType);
        }
      }
      zipEntry = zipInputStream.getNextEntry();
    }
  }

  protected String getFileName(ZipEntry zipEntry) {
    String entryName = zipEntry.getName();
    String[] names = entryName.split(File.separator);
    return names[names.length - 1];
  }

  protected String getParentName(ZipEntry zipEntry, String fileName) {
    String entryName = zipEntry.getName();
    return entryName.substring(0, entryName.lastIndexOf(File.separator + fileName) + 1);
  }

  @Transactional(rollbackOn = {Exception.class})
  public void saveAudio(InputStream audioStream, String fileName) throws Exception {
    BufferedInputStream bis =
        audioStream instanceof BufferedInputStream
            ? (BufferedInputStream) audioStream
            : new BufferedInputStream(audioStream);
    bis.mark(10 * 1024 * 1024);
    Tika tika = new Tika();
    String mimeType = tika.detect(bis, fileName);
    bis.reset();
    if (!"audio/mpeg".equalsIgnoreCase(mimeType)
        && !"audio/wav".equalsIgnoreCase(mimeType)
        && !"audio/x-wav".equalsIgnoreCase(mimeType)
        && !"audio/vnd.wave".equalsIgnoreCase(mimeType)
        && !"audio/wave".equalsIgnoreCase(mimeType)) {
      throw new IllegalArgumentException("Unsupported audio MIME type: " + mimeType);
    }
    MetaFile metaFile = metaFiles.upload(bis, fileName);

    DMSFile dmsFile = new DMSFile();
    dmsFile.setFileName(fileName);
    dmsFile.setIsDirectory(false);
    dmsFile.setMetaFile(metaFile);
    dmsFile = Beans.get(DMSFileRepository.class).save(dmsFile);
    LOG.debug("Audio file created: {}", dmsFile.getFileName());
  }

  public boolean isAudioFile(File file) {
    try {
      AudioFileFormat aff = AudioSystem.getAudioFileFormat(file);
      LOG.info("AFF {}", aff.getFormat());
      return true;
    } catch (UnsupportedAudioFileException | IOException e) {
      return false;
    }
  }
}
