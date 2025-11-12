package com.axelor.apps.estate.web;

import com.axelor.apps.base.service.exception.TraceBackService;
import com.axelor.apps.estate.db.DarekDistrict;
import com.axelor.apps.estate.db.DarekLocality;
import com.axelor.apps.estate.db.DarekRegion;
import com.axelor.apps.estate.db.DarekStreet;
import com.axelor.apps.estate.db.repo.*;
import com.axelor.apps.estate.service.DarekService;
import com.axelor.i18n.I18n;
import com.axelor.inject.Beans;
import com.axelor.meta.schema.actions.ActionView;
import com.axelor.rpc.ActionRequest;
import com.axelor.rpc.ActionResponse;
import com.google.inject.Inject;
import java.lang.invoke.MethodHandles;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DarekController {

  private static final Logger logger =
      LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static final ExecutorService executor = Executors.newFixedThreadPool(4);

  protected DarekService darekService;

  @Inject
  public DarekController(DarekService darekService) {
    this.darekService = darekService;
  }

  public void showPopupForRegion(ActionRequest request, ActionResponse response) {
    try {
      DarekRegion region = request.getContext().asType(DarekRegion.class);
      logger.info("Showing popup for DarekRegion: {}", region);
      response.setView(
          ActionView.define(I18n.get("DarekRegion"))
              .model(DarekRegion.class.getName())
              .add("form", "darek-custom-region-form")
              .param("popup", "reload")
              .param("show-toolbar", "false")
              .param("show-confirm", "false")
              .param("popup-save", "false")
              .context("generate", Boolean.TRUE)
              .map());
    } catch (Exception e) {
      logger.error("Error displaying popup for DarekRegion", e);
      TraceBackService.trace(response, e);
    }
  }

  public void showPopupForLocality(ActionRequest request, ActionResponse response) {
    try {
      DarekLocality locality = request.getContext().asType(DarekLocality.class);
      response.setView(
          ActionView.define(I18n.get("DarekLocality"))
              .model(DarekLocality.class.getName())
              .add("form", "darek-custom-locality-from")
              .param("popup", "reload")
              .param("show-toolbar", "false")
              .param("show-confirm", "false")
              .param("popup-save", "false")
              .context("generate", Boolean.TRUE)
              .map());
    } catch (Exception e) {
      logger.error("Error displaying popup for DarekLocality", e);
      TraceBackService.trace(response, e);
    }
  }

  public void popupForDistrict(ActionRequest request, ActionResponse response) {
    try {
      DarekDistrict darekDistrict = request.getContext().asType(DarekDistrict.class);
      response.setView(
          ActionView.define(I18n.get("DarekDistrict"))
              .model(DarekDistrict.class.getName())
              .add("form", "darek-custom-district-from")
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

  public void popupForStreet(ActionRequest request, ActionResponse response) {
    try {
      DarekStreet darekStreet = request.getContext().asType(DarekStreet.class);
      response.setView(
          ActionView.define(I18n.get("DarekStreet"))
              .model(DarekStreet.class.getName())
              .add("form", "darek-custom-street-from")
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

  public void generateDarek(ActionRequest request, ActionResponse response) {
    logger.info("Entering generateDarek method.");

    try {
      logger.info("Starting asynchronous fetching of Darek values.");

      try {
        darekService.getDarekValue();
        logger.info("Darek values successfully fetched.");

        List<DarekRegion> regions = Beans.get(DarekRegionManagementRepository.class).all().fetch();
        for (DarekRegion region : regions) {
          darekService.getDarekLocalityValue(region);
        }
        logger.info("Locality values successfully fetched.");

        List<DarekLocality> localities =
            Beans.get(DarekLocalityManagementRepository.class).all().fetch();
        for (DarekLocality locality : localities) {
          darekService.getDarekDistrictValue(locality);
        }
        logger.info("District values successfully fetched.");

        for (DarekLocality locality : localities) {
          darekService.getDarekStreetValueByLocality(locality);
        }
        logger.info("Street values by locality successfully fetched.");

        List<DarekDistrict> districts =
            Beans.get(DarekDistrictManagementRepository.class).all().fetch();
        for (DarekDistrict district : districts) {
          darekService.getDarekStreetValueByDistrict(
              district.getDarekLocalityDistrictId(), district);
        }
        logger.info("Street values by district successfully fetched.");
      } catch (Exception e) {
        logger.error("Error occurred while fetching Darek values asynchronously.", e);
      }

      response.setNotify("Darek values are being fetched in the background.");
    } catch (Exception e) {
      logger.error("Error occurred while starting asynchronous fetching of Darek values.", e);
      TraceBackService.trace(response, e);
    } finally {
      response.setReload(true);
      logger.info("Exiting generateDarek method.");
    }
  }

  public void generateDarekLocality(ActionRequest request, ActionResponse response) {
    logger.info("Entering generateDarekLocality method.");
    DarekLocality darekLocality = request.getContext().asType(DarekLocality.class);
    Boolean generate = (Boolean) request.getContext().get("generate");

    try {
      logger.info("Starting fetching of Darek localities.");

      if (generate != null && generate && darekLocality != null) {
        DarekRegion region = darekLocality.getDarekRegionLocalityId();
        if (region != null) {
          darekService.getDarekLocalityValue(region);
          logger.info(
              "Darek localities for region ID {} successfully fetched.", region.getDarekId());
        } else {
          logger.warn("Region is null for the provided DarekLocality.");
        }
      } else {
        List<DarekRegion> regions = Beans.get(DarekRegionRepository.class).all().fetch();

        for (DarekRegion region : regions) {
          darekService.getDarekLocalityValue(region);
          logger.info(
              "Darek localities for region ID {} successfully fetched.", region.getDarekId());
        }
        logger.info("All Darek localities have been fetched.");
      }

      response.setNotify("Darek localities have been fetched.");
    } catch (Exception e) {
      logger.error("Error occurred while fetching Darek localities.", e);
      TraceBackService.trace(response, e);
    } finally {
      response.setReload(true);
      logger.info("Exiting generateDarekLocality method.");
    }
  }

  public void generateDarekDistrict(ActionRequest request, ActionResponse response) {
    logger.info("Entering generateDarekDistrict method.");
    DarekDistrict darekDistrict = request.getContext().asType(DarekDistrict.class);
    Boolean generate = (Boolean) request.getContext().get("generate");

    try {
      logger.info("Starting asynchronous fetching of Darek districts.");

      try {
        if (generate != null && generate && darekDistrict != null) {
          DarekLocality locality = darekDistrict.getDarekLocalityDistrictId();
          if (locality != null) {
            darekService.getDarekDistrictValue(locality);
            logger.info(
                "Darek districts for locality ID {} successfully fetched.", locality.getDarekId());
          } else {
            logger.warn("Locality is null for the provided DarekDistrict.");
          }
        } else {
          List<DarekLocality> localities = Beans.get(DarekLocalityRepository.class).all().fetch();
          for (DarekLocality locality : localities) {
            darekService.getDarekDistrictValue(locality);
          }
          logger.info("All Darek districts successfully fetched.");
        }
      } catch (Exception e) {
        logger.error("Error occurred while fetching Darek districts asynchronously.", e);
      }

      response.setNotify("Darek districts are being fetched in the background.");
    } catch (Exception e) {
      logger.error("Error occurred while starting asynchronous fetching of Darek districts.", e);
      TraceBackService.trace(response, e);
    } finally {
      response.setReload(true);
      logger.info("Exiting generateDarekDistrict method.");
    }
  }

  public void generateDarekStreet(ActionRequest request, ActionResponse response) {
    logger.info("Entering generateDarekStreet method.");
    DarekStreet darekStreet = request.getContext().asType(DarekStreet.class);
    Boolean generate = (Boolean) request.getContext().get("generate");

    try {
      logger.info("Starting asynchronous fetching of Darek streets.");

      try {
        if (generate != null && generate && darekStreet != null) {
          DarekLocality locality = darekStreet.getDarekLocalityStreetId();
          DarekDistrict district = darekStreet.getDarekDistrictStreetId();

          if (locality != null && district != null) {
            darekService.getDarekStreetValueByDistrict(
                district.getDarekLocalityDistrictId(), district);
            logger.info(
                "Darek streets for district ID {} successfully fetched.", district.getDarekId());
          } else if (locality != null && district == null) {
            darekService.getDarekStreetValueByLocality(locality);
            logger.info(
                "Darek streets for locality ID {} successfully fetched.", locality.getDarekId());
          } else {
            logger.warn("Neither district nor locality is provided for the DarekStreet.");
          }
        } else {
          List<DarekLocality> localities = Beans.get(DarekLocalityRepository.class).all().fetch();
          for (DarekLocality locality : localities) {
            darekService.getDarekStreetValueByLocality(locality);
          }
          logger.info("Darek streets by locality successfully fetched.");

          List<DarekDistrict> districts = Beans.get(DarekDistrictRepository.class).all().fetch();
          for (DarekDistrict district : districts) {
            darekService.getDarekStreetValueByDistrict(
                district.getDarekLocalityDistrictId(), district);
          }
          logger.info("Darek streets by district successfully fetched.");
        }
      } catch (Exception e) {
        logger.error("Error occurred while fetching Darek streets asynchronously.", e);
      }

      response.setNotify("Darek streets are being fetched in the background.");
    } catch (Exception e) {
      logger.error("Error occurred while starting asynchronous fetching of Darek streets.", e);
      TraceBackService.trace(response, e);
    } finally {
      response.setReload(true);
      logger.info("Exiting generateDarekStreet method.");
    }
  }
}
