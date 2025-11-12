package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.Integration;
import com.axelor.apps.estate.db.repo.IntegrationRepository;
import com.axelor.inject.Beans;
import com.google.inject.persist.Transactional;
import java.lang.invoke.MethodHandles;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ApiServiceImpl implements ApiService {
  private static final Logger logger =
      LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Override
  @Transactional(rollbackOn = {Exception.class})
  public void setDefaultValue(String name) {
    logger.info("Setting default value for {}", name);
    List<Integration> apis = Beans.get(IntegrationRepository.class).all().fetch();
    logger.info("Found {} integrations", apis);
    apis.forEach(
        api -> {
          if (api.getName().equals(name)) {
            logger.info("Setting default value for {}", api);
            api.setIsChosen(true);
          } else {
            logger.info("Default value for {}", api);
            api.setIsChosen(false);
          }
          Beans.get(IntegrationRepository.class).save(api);
        });
  }
}
