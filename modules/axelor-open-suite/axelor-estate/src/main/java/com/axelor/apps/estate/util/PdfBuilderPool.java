package com.axelor.apps.estate.util;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.File;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PdfBuilderPool {

  private static final Logger log = LoggerFactory.getLogger(PdfBuilderPool.class);

  private final Queue<PdfRendererBuilder> builderPool = new ConcurrentLinkedQueue<>();
  private final AtomicInteger totalCreated = new AtomicInteger(0);
  private final AtomicInteger poolHits = new AtomicInteger(0);
  private final AtomicInteger poolMisses = new AtomicInteger(0);

  private static final int MAX_POOL_SIZE = 5;

  public PdfRendererBuilder getBuilder() {
    PdfRendererBuilder builder = builderPool.poll();

    if (builder != null) {
      poolHits.incrementAndGet();
      log.debug("🔄 Builder reused from pool | Pool size: {}", builderPool.size());
      return builder;
    }

    poolMisses.incrementAndGet();
    builder = createConfiguredBuilder();
    totalCreated.incrementAndGet();

    log.debug(
        "🆕 New builder created | Total: {} | Hits: {} | Misses: {}",
        totalCreated.get(),
        poolHits.get(),
        poolMisses.get());

    return builder;
  }

  public void logStatistics() {
    int hits = poolHits.get();
    int misses = poolMisses.get();
    int total = hits + misses;
    double hitRate = total > 0 ? (double) hits / total * 100 : 0;

    log.info(
        "📊 Builder pool stats | Created: {} | Hits: {} | Misses: {} | Hit rate: {:.1f}% | Pool size: {}",
        totalCreated.get(), hits, misses, hitRate, builderPool.size());
  }

  private PdfRendererBuilder createConfiguredBuilder() {
    PdfRendererBuilder builder = new PdfRendererBuilder();

    builder.useDefaultPageSize(210, 297, PdfRendererBuilder.PageSizeUnits.MM);
    builder.usePdfAConformance(PdfRendererBuilder.PdfAConformance.PDFA_2_U);

    File fontFile = PdfResourceCache.getCachedFontFile();
    if (fontFile != null && fontFile.exists()) {
      try {
        builder.useFont(fontFile, "Arial", 400, PdfRendererBuilder.FontStyle.NORMAL, true);
        log.debug("🔤 Font configured for builder from cache");
      } catch (Exception e) {
        log.warn("⚠️ Failed to setup font for builder: {}", e.getMessage());
      }
    }

    return builder;
  }
}
