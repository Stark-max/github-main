package com.axelor.apps.estate.service;

import com.axelor.meta.CallMethod;

public interface ApiService {

  @CallMethod
  void setDefaultValue(String name);
}
