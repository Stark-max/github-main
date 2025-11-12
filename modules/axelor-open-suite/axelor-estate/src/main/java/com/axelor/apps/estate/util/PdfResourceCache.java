package com.axelor.apps.estate.util;

import java.io.*;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.axelor.apps.estate.service.UnifiedReceiptPdfServiceImpl.getBytes;

public class PdfResourceCache {

  private static final Logger log = LoggerFactory.getLogger(PdfResourceCache.class);

  private static final Map<String, String> IMAGE_CACHE = new ConcurrentHashMap<>();

  private static volatile File CACHED_FONT_FILE;
  private static final Object FONT_LOCK = new Object();

  public static String getCachedImageDataUri(String resourcePath, String mimeType) {
    String cacheKey = resourcePath + ":" + mimeType;

    return IMAGE_CACHE.computeIfAbsent(
        cacheKey,
        key -> {
          long startTime = System.currentTimeMillis();
          String result = loadImageFromClasspath(resourcePath, mimeType);
          long duration = System.currentTimeMillis() - startTime;

          log.debug(
              "🖼️ Image cached | Path: {} | Size: {} KB | Duration: {} ms",
              resourcePath,
              result.length() / 1024,
              duration);
          return result;
        });
  }

  public static File getCachedFontFile() {
    if (CACHED_FONT_FILE != null && CACHED_FONT_FILE.exists()) {
      return CACHED_FONT_FILE;
    }

    synchronized (FONT_LOCK) {
      if (CACHED_FONT_FILE != null && CACHED_FONT_FILE.exists()) {
        return CACHED_FONT_FILE;
      }

      try {
        long startTime = System.currentTimeMillis();

        try (InputStream fontStream =
            PdfResourceCache.class.getResourceAsStream("/fonts/Arial.ttf")) {
          if (fontStream != null) {
            byte[] fontBytes = readInputStreamToBytes(fontStream);

            if (fontBytes.length > 0) {
              CACHED_FONT_FILE = File.createTempFile("Arial", ".ttf");
              try (FileOutputStream fos = new FileOutputStream(CACHED_FONT_FILE)) {
                fos.write(fontBytes);
              }
              CACHED_FONT_FILE.deleteOnExit();

              long duration = System.currentTimeMillis() - startTime;
              log.info(
                  "🔤 Font cached globally | Size: {} KB | Duration: {} ms",
                  fontBytes.length / 1024,
                  duration);
            }
          }
        }
      } catch (Exception e) {
        log.warn("⚠️ Failed to cache font: {}", e.getMessage());
      }
    }

    return CACHED_FONT_FILE;
  }

  public static void logCacheStats() {
    log.info(
        "📊 Image cache stats | Cached images: {} | Font cached: {}",
        IMAGE_CACHE.size(),
        CACHED_FONT_FILE != null && CACHED_FONT_FILE.exists());
  }

  private static String loadImageFromClasspath(String resourcePath, String mimeType) {
    try (InputStream inputStream = PdfResourceCache.class.getResourceAsStream(resourcePath)) {
      if (inputStream == null) {
        log.warn("⚠️ Resource not found: {}", resourcePath);
        return "";
      }

      byte[] fileContent = readInputStreamToBytes(inputStream);
      String base64String = Base64.getEncoder().encodeToString(fileContent);
      return String.format("data:%s;base64,%s", mimeType, base64String);

    } catch (IOException e) {
      log.error("❌ Error loading resource '{}': {}", resourcePath, e.getMessage());
      return "";
    }
  }

  private static byte[] readInputStreamToBytes(InputStream inputStream) throws IOException {
    return getBytes(inputStream);
  }
}
