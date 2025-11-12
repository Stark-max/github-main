package com.axelor.apps.estate.web;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.BirtTemplate;
import com.axelor.apps.base.db.repo.BirtTemplateRepository;
import com.axelor.apps.base.db.repo.TraceBackRepository;
import com.axelor.apps.base.exceptions.BaseExceptionMessage;
import com.axelor.apps.base.service.birt.template.BirtTemplateService;
import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.repo.EstateManagementRepository;
import com.axelor.apps.estate.service.BillingService;
import com.axelor.apps.estate.service.EstateService;
import com.axelor.apps.estate.service.UnifiedReceiptPdfService;
import com.axelor.common.ObjectUtils;
import com.axelor.db.JpaSecurity;
import com.axelor.db.Model;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.axelor.rpc.Context;
import com.axelor.rpc.Criteria;
import com.google.common.base.Joiner;
import com.google.inject.Inject;
import java.lang.invoke.MethodHandles;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EstateController {

  protected EstateService estateService;
  protected EstateManagementRepository estateRepository;
  protected BillingService billingService;
  protected UnifiedReceiptPdfService unifiedReceiptPdfService;

  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @Inject
  public EstateController(
      EstateService estateService,
      EstateManagementRepository estateRepository,
      BillingService billingService,
      UnifiedReceiptPdfService unifiedReceiptPdfService) {
    this.estateService = estateService;
    this.estateRepository = estateRepository;
    this.billingService = billingService;
    this.unifiedReceiptPdfService = unifiedReceiptPdfService;
  }

  public void generate(ActionRequest request, ActionResponse response) throws AxelorException {
    final Instant startInstant = Instant.now();
    Estate estate = request.getContext().asType(Estate.class);

    try {
      Boolean generateMultiple = (Boolean) request.getContext().get("accountGenerate");
      if (request.getContext().get("estateSubNum") == null) {
        int lastHouse = Integer.parseInt(request.getContext().get("estateNum").toString());
        generateHouses(response, estate, generateMultiple, lastHouse);
      } else {
        int lastFloor = Integer.parseInt(request.getContext().get("estateSubNum").toString());
        generateApartments(response, estate, generateMultiple, lastFloor);
      }
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }

    setResponseInfo(response, estate, startInstant);
    response.setCanClose(true);
  }

  private void generateHouses(
      ActionResponse response, Estate estate, Boolean generateMultiple, int lastHouse)
      throws AxelorException {
    for (int i = 1; i <= lastHouse; i++) {
      if (estateService.isHouseAvailable(i, estate.getViewTitleEstate())) {
        if (generateMultiple) {
          estateService.createEstateAndAccount(i, estate);
        } else {
          estateService.createEstate(i, estate);
        }
      }
    }
    response.setReload(true);
    response.setCanClose(true);
  }

  private void generateApartments(
      ActionResponse response, Estate estate, Boolean generateMultiple, int lastFloor)
      throws AxelorException {
    for (int i = 1; i <= lastFloor; i++) {
      if (estateService.isApartmentNumberAvailable(i, estate.getViewTitleEstate())) {
        if (generateMultiple) {
          estateService.createApartmentAndAccount(i, estate);
        } else {
          estateService.createApartment(i, estate);
        }
      }
    }
    response.setReload(true);
    response.setCanClose(true);
  }

  public void setResponseInfo(ActionResponse response, Estate estate, Instant startInstant) {
    String typeMessage;
    int estateTypeId = estate.getEstateType().getId().intValue();
    switch (estateTypeId) {
      case 1:
        typeMessage = "House";
        break;
      case 2:
        typeMessage = "Apartment";
        break;
      case 3:
        typeMessage = "Office";
        break;
      default:
        typeMessage = "Estate";
        break;
    }
    response.setInfo(typeMessage + " generated successfully.");
  }

  public void duplicateAccountCheck(ActionRequest request, ActionResponse response) {
    try {
      Estate estate = request.getContext().asType(Estate.class);
      response.setAttr(
          "duplicateAccountNumberCheck",
          "hidden",
          !estateService.isThereDuplicateAccountQuery(estate, false));
      response.setAttr(
          "incorrectAccountNumberCheck", "hidden", !estateService.isIncorrectAccountValue(estate));
    } catch (Exception e) {
      TraceBackService.trace(e);
    }
  }

  public void popupDisplayGenerate(ActionRequest request, ActionResponse response) {
    try {
      Estate estate = request.getContext().asType(Estate.class);
      response.setView(
          ActionView.define(I18n.get("Estate"))
              .model(Estate.class.getName())
              .add("form", "estate-form")
              .param("popup", "reload")
              .param("show-toolbar", "false")
              .param("show-confirm", "false")
              .param("popup-save", "false")
              .context("generate", Boolean.TRUE)
              .map());
    } catch (Exception e) {
      TraceBackService.trace(response, e);
    }
  }

  public void showEstate(ActionRequest request, ActionResponse response) throws AxelorException {

    BirtTemplate estatePGQLBirtTemplate =
        Beans.get(BirtTemplateRepository.class).findByName("Estate");

    LOG.info("BirtTemplate Test {}", estatePGQLBirtTemplate);
    LOG.info("BirtTemplate format {}", estatePGQLBirtTemplate.getFormat());
    if (ObjectUtils.isEmpty(estatePGQLBirtTemplate)) {
      throw new AxelorException(
          TraceBackRepository.CATEGORY_CONFIGURATION_ERROR,
          I18n.get(BaseExceptionMessage.BIRT_TEMPLATE_CONFIG_NOT_FOUND));
    }

    String name = I18n.get("Estate");
    String fileLink =
        Beans.get(BirtTemplateService.class)
            .generateBirtTemplateLink(
                estatePGQLBirtTemplate,
                null,
                Map.of("EstateIds", getSelectedOrAllRecordIds(request)),
                name + "-${date}",
                false,
                estatePGQLBirtTemplate.getFormat());

    LOG.debug("Printing " + name);
    LOG.debug("FileLink " + fileLink);

    response.setView(ActionView.define(name).add("html", fileLink).map());
  }

  @SuppressWarnings("unchecked")
  private <T extends Model> String getSelectedOrAllRecordIds(ActionRequest request) {
    String recordIds = "";

    List<Integer> idList = (List<Integer>) request.getContext().get("_ids");

    if (idList == null) {
      idList = new ArrayList<>();
      JpaSecurity security = Beans.get(JpaSecurity.class);
      Criteria criteria = Criteria.parse(request);
      Class<T> contextClass = (Class<T>) request.getContext().getContextClass();
      List<?> objects =
          criteria
              .createQuery(contextClass, security.getFilter(JpaSecurity.CAN_READ, contextClass))
              .select("id")
              .fetch(-1, -1);
      for (Object object : objects) {
        if (object instanceof Map) {
          Long id = (Long) ((Map<String, Object>) object).get("id");
          idList.add(Integer.parseInt(id.toString()));
        }
      }
    }
    if (ObjectUtils.notEmpty(idList)) {
      recordIds = Joiner.on(",").join(idList);
    }
    LOG.debug("Selected RecordIds {}", recordIds);
    return recordIds;
  }

  public void waterBilling(ActionRequest request, ActionResponse response) {
    Estate estate = request.getContext().asType(Estate.class);

    if (estate == null || estate.getEstateDarekStreet() == null || estate.getEstateNum() == null) {
      response.setError("Не хватает данных: улица или номер дома.");
      return;
    }

    try {
      billingService.syncEstateWithBilling(estate);
      response.setReload(true);
      response.setInfo("Данные успешно синхронизированы с Водоканалом.");
    } catch (Exception e) {
      response.setError("Ошибка синхронизации: " + e.getMessage());
      TraceBackService.trace(response, e);
    }
  }

  public void generatePdf(ActionRequest request, ActionResponse response) {
    try {
      Context context = request.getContext();

      @SuppressWarnings("unchecked")
      List<Integer> selectedIds = (List<Integer>) context.get("_ids");

      if (selectedIds == null || selectedIds.isEmpty()) {
        response.setError("Не выбрана ни одна недвижимость");
        return;
      }

      List<Long> estateIds =
          selectedIds.stream().map(Integer::longValue).collect(Collectors.toList());

      LocalDate periodDate = null;
      if (context.get("periodDate") != null) {
        periodDate = (LocalDate) context.get("periodDate");
      }

      UnifiedReceiptPdfService pdfService = Beans.get(UnifiedReceiptPdfService.class);

      if (estateIds.size() == 1) {
        if (periodDate != null) {
          pdfService.generateReceiptPdfForEstatesInternal(estateIds, periodDate);
        } else {
          pdfService.generateReceiptPdfForEstates(estateIds);
        }
        response.setInfo("Единая квитанция успешно создана");
      } else {
        pdfService.generateReceiptPdfForEstatesBatch(estateIds, periodDate, response);
      }

      response.setReload(true);

    } catch (Exception e) {
      response.setError("Произошла ошибка: " + e.getMessage());
    }
  }

  public void generatePdfWithPrompt(ActionRequest request, ActionResponse response) {
    try {
      @SuppressWarnings("unchecked")
      List<Integer> selectedIds = (List<Integer>) request.getContext().get("_ids");

      if (selectedIds == null || selectedIds.isEmpty()) {
        response.setError("Не выбраны недвижимости");
        return;
      }

      LocalDate now = LocalDate.now();

      response.setView(
          ActionView.define("Выберите период")
              .model("com.axelor.apps.estate.db.DataImportWizard")
              .add("form", "wizard-period-form")
              .param("popup", "true")
              .param("show-toolbar", "false")
              .context("_selectedIds", selectedIds)
              .context("month", now.getMonthValue())
              .context("year", now.getYear())
              .map());

    } catch (Exception e) {
      response.setError("Ошибка: " + e.getMessage());
    }
  }

  public void doGeneratePdf(ActionRequest request, ActionResponse response) {
    try {
      Context context = request.getContext();

      Integer month = (Integer) context.get("month");
      Integer year = (Integer) context.get("year");

      if (month == null || year == null) {
        response.setError("Не выбран месяц или год");
        return;
      }

      if (month < 1 || month > 12) {
        response.setError("Некорректный месяц: " + month);
        return;
      }

      if (year < 2020 || year > LocalDate.now().getYear() + 1) {
        response.setError("Некорректный год: " + year);
        return;
      }

      LocalDate periodDate = LocalDate.of(year, month, 1);

      @SuppressWarnings("unchecked")
      List<Integer> selectedIds = (List<Integer>) context.get("_selectedIds");

      if (selectedIds == null || selectedIds.isEmpty()) {
        response.setError("Не выбраны недвижимости");
        return;
      }

      List<Long> estateIds =
          selectedIds.stream().map(Integer::longValue).collect(Collectors.toList());

      String monthName = getMonthName(month);
      String periodStr = monthName + " " + year;

      if (estateIds.size() == 1) {
        unifiedReceiptPdfService.generateReceiptPdfForEstatesInternal(estateIds, periodDate);
        response.setInfo("✅ PDF создан за " + periodStr);
      } else {
        unifiedReceiptPdfService.generateReceiptPdfForEstatesBatch(estateIds, periodDate, response);
      }

      response.setCanClose(true);
      response.setReload(true);

    } catch (Exception e) {
      response.setError("Ошибка: " + e.getMessage());
    }
  }

  private String getMonthName(int month) {
    String[] months = {
      "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
      "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    };
    return months[month - 1];
  }
}
