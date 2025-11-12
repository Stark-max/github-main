package com.axelor.apps.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class MessageQueueService {

  private static final Logger logger = LoggerFactory.getLogger(MessageQueueService.class);

  // Храним задания (JSON) просто в памяти
  private final List<JsonNode> queue = new ArrayList<>();

  // Сервис, который реально обрабатывает сообщения
  @Inject private MessageProcessorService messageProcessorService;

  /** enqueue(JsonNode jobData): Метод добавляет «задачу» (JSON) во внутренний список (очередь). */
  public void enqueue(JsonNode jobData) {
    logger.info("Enqueued job data: {}", jobData);
    // Добавляем в список
    queue.add(jobData);
  }

  /**
   * processQueue(): Метод, который можно вызвать вручную или по планировщику, обходит все элементы
   * в очереди, обрабатывает их и затем очищает очередь.
   */
  public void processQueue() {
    logger.info("Processing queued messages... Queue size: {}", queue.size());

    // Обходим все сохранённые задания
    for (JsonNode item : queue) {
      try {
        // Обрабатываем через MessageProcessorService
        messageProcessorService.handleMessages(item);
      } catch (Exception e) {
        logger.error("Error processing item: {}", item, e);
      }
    }

    // После обработки очищаем очередь
    queue.clear();
    logger.info("Done processing queue. Queue is now empty.");
  }
}
