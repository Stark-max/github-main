package com.axelor.apps.base.service.advanced.imports;

import com.axelor.common.ObjectUtils;
import com.axelor.common.StringUtils;
import com.axelor.db.EntityHelper;
import com.axelor.db.JPA;
import com.axelor.db.Model;
import com.axelor.db.mapper.Mapper;
import com.axelor.db.mapper.Property;
import com.axelor.meta.ActionExecutor;
import com.axelor.meta.ActionHandler;
import com.axelor.meta.MetaStore;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.ContextEntity;
import com.axelor.rpc.ContextHandlerFactory;
import com.axelor.rpc.Resource;
import com.google.inject.Inject;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ActionServiceImpl implements ActionService {

  private static final Logger logger = LoggerFactory.getLogger(ActionServiceImpl.class);

  @Inject protected ActionExecutor executor;

  private String modelName;
  private Map<String, Object> context;

  @Override
  public Boolean validate(String actions) {
    //    logger.info("Starting validation for actions: {}", actions);
    if (StringUtils.isBlank(actions)) {
      //      logger.info("Validation failed: actions string is blank.");
      return false;
    }

    List<String> actionNameList = Arrays.asList(actions.split("\\,"));
    if (ObjectUtils.isEmpty(actionNameList)) {
      //      logger.info("Validation failed: action name list is empty after splitting.");
      return false;
    }

    boolean result =
        !actionNameList.stream()
            .anyMatch(
                name -> {
                  boolean notFound = MetaStore.getAction(name) == null;
                  if (notFound) {
                    //        logger.info("Validation failed: Action '{}' not found in MetaStore.",
                    // name);
                  }
                  return notFound;
                });
    //    logger.info("Validation completed: result = {}", result);
    return result;
  }

  @Override
  public Object apply(String actions, Object bean) {
    if (StringUtils.isBlank(actions) || bean == null) {
      return bean;
    }
    final Class<? extends Model> klass = (Class<? extends Model>) bean.getClass();
    this.modelName = klass.getName();
    this.context = Mapper.toMap(bean);

    apply(actions);
    Object updatedBean = updateBean(bean);
    return updatedBean;
  }

  @SuppressWarnings("unchecked")
  protected void apply(String actions) {
    ActionHandler handler = createHandler(actions);
    Object value = handler.execute();
    ActionResponse response = (ActionResponse) value;
    List<Map<String, Object>> dataList = (List<Map<String, Object>>) response.getData();
    for (Map<String, Object> map : dataList) {
      updateContext(map);
    }
  }

  protected ActionHandler createHandler(String action) {
    ActionRequest request = new ActionRequest();
    Map<String, Object> data = new HashMap<>();
    request.setData(data);
    request.setModel(modelName);
    request.setAction(action);
    data.put("context", context);
    ActionHandler handler = executor.newActionHandler(request);
    return handler;
  }

  @SuppressWarnings("unchecked")
  protected void updateContext(Map<String, Object> value) {
    if (value == null) {
      return;
    }
    Object values = value.get("values");
    Map<String, Object> map = new HashMap<>();

    if (values instanceof ContextEntity) {
      map = ((ContextEntity) values).getContextMap();
    } else if (values instanceof Model) {
      map = Mapper.toMap(value);
    } else if (values instanceof Map) {
      map = (Map<String, Object>) values;
    }

    values = value.get("attrs");
    if (values instanceof Map) {
      Map<?, ?> attrsMap = (Map<?, ?>) values;
      for (Object key : attrsMap.keySet()) {
        String name = key.toString();
        Map<String, Object> attrs = (Map<String, Object>) attrsMap.get(key);
        if (attrs.containsKey("value")) {
          map.put(name, attrs.get("value"));
        }
        if (attrs.containsKey("value:set")) {
          map.put(name, attrs.get("value:set"));
        }
      }
    }
    context.putAll(map);
  }

  @SuppressWarnings("unchecked")
  protected <T extends Model> Object updateBean(Object bean) {
    final Class<T> klass = (Class<T>) JPA.model(this.modelName);
    T updatedBean = Mapper.toBean(klass, this.context);
    for (Property property : JPA.fields(klass)) {
      Object oldValue = property.get(bean);
      Object newValue = property.get(updatedBean);
      if (!ObjectUtils.isEmpty(newValue) && property.valueChanged(updatedBean, oldValue)) {
        Object validatedValue = this.validate(property, newValue);
        property.set(bean, validatedValue);
      }
    }
    return bean;
  }

  protected Object validate(Property property, Object value) {
    if (property == null) {
      return value;
    }
    if (property.isCollection() && value instanceof Collection) {
      value =
          ((Collection<?>) value)
              .stream().map(item -> createOrFind(property, item)).collect(Collectors.toList());
    } else if (property.isReference()) {
      value = createOrFind(property, value);
    }
    return value;
  }

  protected Object createOrFind(Property property, Object item) {
    if (item == null) {
      return item;
    }
    final Long id = ((Model) item).getId();
    if (id == null || id <= 0) {
      return EntityHelper.getEntity(
          ContextHandlerFactory.newHandler(property.getTarget(), Resource.toMapCompact(item))
              .getProxy());
    }
    final Object bean = JPA.em().find(property.getTarget(), id);
    return bean;
  }
}
