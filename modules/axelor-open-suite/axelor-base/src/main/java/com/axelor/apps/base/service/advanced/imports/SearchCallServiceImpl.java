package com.axelor.apps.base.service.advanced.imports;

import com.axelor.common.ObjectUtils;
import java.util.Map;

public class SearchCallServiceImpl implements SearchCallService {
  @Override
  public Boolean validate(String searchCall) {
    if (ObjectUtils.notEmpty(searchCall)) {
      try {
        String className = searchCall.split("\\:")[0];
        String method = searchCall.split("\\:")[1];
        Class<?> klass = Class.forName(className);
        klass.getMethod(method, Map.class);
      } catch (Exception e) {
        return false;
      }
    }
    return true;
  }
}
