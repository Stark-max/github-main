package com.axelor.apps.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InitService {

  private static final Logger logger = LoggerFactory.getLogger(InitService.class);

  /**
   * Список операторов, аналог OperatorList из вашего TypeScript-кода. Можно хранить как static или
   * как обычное поле класса, в зависимости от того, как вы планируете им пользоваться.
   */
  public static final List<ChatOperator> operatorList = new ArrayList<>();

  @Inject private Chat2deskHookService chat2deskHookService;

  /**
   * Метод, который будет вызываться один раз при старте бина (аналог OnModuleInit). Требует
   * подключения CDI / управляемых бинов (например, Guice в Axelor).
   */
  @PostConstruct
  public void init() {
    logger.info("InitService: calling runHook() and findOperators()");
    runHook();
    findOperators();
  }

  /** Аналог вашего RunHook(), вызываем checkHook() из Chat2deskHookService. */
  public void runHook() {
    // Предполагается, что checkHook() внутри сам всё сделает (в предыдущем примере).
    chat2deskHookService.checkHook();
  }

  /**
   * Аналог вашего findOperators(). Получаем список операторов, фильтруем по role != 'deleted',
   * добавляем в общий список operatorList.
   */
  public void findOperators() {
    // Получаем операторов
    JsonNode operators = chat2deskHookService.getOperators();

    // Если произошла ошибка, возвращается строка "Error" (см. предыдущий код),
    // поэтому проверяем:
    if (operators == null || (operators.isTextual() && "Error".equals(operators.asText()))) {
      logger.warn("Could not retrieve operators from Chat2Desk.");
      return;
    }

    // Если всё ок, ожидаем, что вернулся массив data (JsonNode)
    if (operators.isArray()) {
      for (JsonNode operator : operators) {
        String role = operator.path("role").asText("");
        // Пропускаем, если удалён
        if (!"deleted".equals(role)) {
          ChatOperator newOperator = new ChatOperator();
          newOperator.setID(operator.path("id").asInt());
          newOperator.setNAME(operator.path("first_name").asText(""));
          newOperator.setEMAIL(operator.path("email").asText(""));

          // Аналог console.log(newOperator)
          logger.info(
              "Found operator: ID={}, NAME={}, EMAIL={}",
              newOperator.getID(),
              newOperator.getNAME(),
              newOperator.getEMAIL());

          operatorList.add(newOperator);
        }
      }
    }
    logger.info("Operators count: {}", operatorList.size());
  }

  /**
   * Аналог вашего ChatOperator интерфейса из TS. Можно оформить как полноценный Java-класс со
   * стандартными методами.
   */
  public static class ChatOperator {
    private int ID;
    private String NAME;
    private String EMAIL;

    public int getID() {
      return ID;
    }

    public void setID(int ID) {
      this.ID = ID;
    }

    public String getNAME() {
      return NAME;
    }

    public void setNAME(String NAME) {
      this.NAME = NAME;
    }

    public String getEMAIL() {
      return EMAIL;
    }

    public void setEMAIL(String EMAIL) {
      this.EMAIL = EMAIL;
    }
  }
}
