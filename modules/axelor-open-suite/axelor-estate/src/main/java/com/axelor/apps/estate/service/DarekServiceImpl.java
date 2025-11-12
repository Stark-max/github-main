package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.*;
import com.axelor.apps.estate.db.repo.*;
import com.axelor.apps.estate.dto.response.DarekLocalityResponse;
import com.axelor.apps.estate.dto.response.DarekNumOfEstateResponse;
import com.axelor.apps.estate.dto.response.DarekStreetResponse;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import com.google.inject.persist.Transactional;
import jakarta.xml.soap.*;
import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.NodeList;

public class DarekServiceImpl implements DarekService {

  private static final String NAMESPACE = "http://address.darek.kg/ws/";
  private static final String TOKEN = "da03f28d984b63c8c828c2ea01443b72";
  private static final Logger logger =
      LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  private final DarekLocalityRepository darekLocalityRepository;
  private final DarekStreetRepository darekStreetRepository;
  private final EstateRepository estateRepository;

  @Inject
  public DarekServiceImpl(
      DarekLocalityRepository darekLocalityRepository,
      DarekStreetRepository darekStreetRepository,
      EstateRepository estateRepository) {
    this.darekLocalityRepository = darekLocalityRepository;
    this.darekStreetRepository = darekStreetRepository;
    this.estateRepository = estateRepository;
  }

  @Override
  @Transactional(rollbackOn = {Exception.class})
  public void getDarekValue() {
    SOAPConnection soapConnection = null;
    try {
      logger.info("Starting getDarekValue...");

      SOAPConnectionFactory soapConnectionFactory = SOAPConnectionFactory.newInstance();
      soapConnection = soapConnectionFactory.createConnection();

      String url = NAMESPACE + "AddressApi";
      SOAPMessage soapResponse = soapConnection.call(createSOAPRequestForRegion(), url);

      List<DarekRegion> darekList = parseSOAPResponseForRegion(soapResponse);
      DarekRegionManagementRepository repository = Beans.get(DarekRegionManagementRepository.class);
      List<DarekRegion> newRegions =
          darekList.stream()
              .filter(
                  region ->
                      repository
                          .all()
                          .filter("self.darekId = ?", region.getDarekId())
                          .fetch()
                          .isEmpty())
              .collect(Collectors.toList());
      repository.saveAll(newRegions);

      logger.debug("Response SOAP Message:");
      soapResponse.writeTo(System.out);

    } catch (Exception e) {
      logger.error("Exception occurred during getDarekValue", e);
      throw new RuntimeException("Error during getDarekValue", e);
    } finally {
      if (soapConnection != null) {
        try {
          soapConnection.close();
        } catch (SOAPException e) {
          logger.error("Error closing SOAP connection", e);
        }
      }
    }
  }

  @Override
  @Transactional
  public void getDarekLocalityValue(DarekRegion region) {

    SOAPConnection soapConnection = null;
    try {
      logger.info("Fetching Darek localities for region ID: {}", region.getDarekId());

      SOAPConnectionFactory soapConnectionFactory = SOAPConnectionFactory.newInstance();
      soapConnection = soapConnectionFactory.createConnection();

      String url = NAMESPACE + "AddressApi";
      SOAPMessage soapResponse = soapConnection.call(createSOAPRequestForLocality(region), url);

      List<DarekLocality> darekList = parseSOAPResponseForLocality(soapResponse, region);
      DarekLocalityManagementRepository repository =
          Beans.get(DarekLocalityManagementRepository.class);
      List<DarekLocality> newLocalities =
          darekList.stream()
              .filter(
                  locality ->
                      repository
                          .all()
                          .filter("self.darekId = ?", locality.getDarekId())
                          .fetch()
                          .isEmpty())
              .collect(Collectors.toList());
      repository.saveAll(newLocalities);

      logger.info("Darek localities saved successfully.");

    } catch (Exception e) {
      logger.error("Exception occurred during getDarekLocalityValue", e);
      throw new RuntimeException("Error during getDarekLocalityValue", e);
    } finally {
      if (soapConnection != null) {
        try {
          soapConnection.close();
        } catch (SOAPException e) {
          logger.error("Error closing SOAP connection", e);
        }
      }
    }
  }

  @Override
  @Transactional
  public void getDarekDistrictValue(DarekLocality locality) {
    SOAPConnection soapConnection = null;
    try {
      logger.info("Fetching Darek districts for locality ID: {}", locality.getDarekId());

      SOAPConnectionFactory soapConnectionFactory = SOAPConnectionFactory.newInstance();
      soapConnection = soapConnectionFactory.createConnection();

      String url = NAMESPACE + "AddressApi";
      SOAPMessage soapResponse = soapConnection.call(createSOAPRequestForDistrict(locality), url);

      List<DarekDistrict> darekList = parseSOAPResponseForDistrict(soapResponse, locality);
      DarekDistrictManagementRepository repository =
          Beans.get(DarekDistrictManagementRepository.class);
      List<DarekDistrict> newDistricts =
          darekList.stream()
              .filter(
                  district ->
                      repository
                          .all()
                          .filter("self.darekId = ?", district.getDarekId())
                          .fetch()
                          .isEmpty())
              .collect(Collectors.toList());
      repository.saveAll(newDistricts);

      logger.info("Darek districts saved successfully.");

    } catch (Exception e) {
      logger.error("Exception occurred during getDarekDistrictValue", e);
      throw new RuntimeException("Error during getDarekDistrictValue", e);
    } finally {
      if (soapConnection != null) {
        try {
          soapConnection.close();
        } catch (SOAPException e) {
          logger.error("Error closing SOAP connection", e);
        }
      }
    }
  }

  @Override
  @Transactional
  public void getDarekStreetValueByLocality(DarekLocality locality) {

    SOAPConnection soapConnection = null;
    try {
      logger.info("Fetching Darek streets for locality ID: {}", locality.getDarekId());

      SOAPConnectionFactory soapConnectionFactory = SOAPConnectionFactory.newInstance();
      soapConnection = soapConnectionFactory.createConnection();

      String url = NAMESPACE + "AddressApi";
      SOAPMessage soapResponse =
          soapConnection.call(createSOAPRequestForStreetByLocality(locality), url);

      List<DarekStreet> darekList = parseSOAPResponseForStreet(soapResponse, locality, null);
      DarekStreetManagementRepository repository = Beans.get(DarekStreetManagementRepository.class);
      List<DarekStreet> newStreets =
          darekList.stream()
              .filter(
                  street ->
                      repository
                          .all()
                          .filter("self.darekId = ?", street.getDarekId())
                          .fetch()
                          .isEmpty())
              .collect(Collectors.toList());
      repository.saveAll(newStreets);

      logger.info("Darek streets saved successfully.");

    } catch (Exception e) {
      logger.error("Exception occurred during getDarekStreetValueByLocality", e);
      throw new RuntimeException("Error during getDarekStreetValueByLocality", e);
    } finally {
      if (soapConnection != null) {
        try {
          soapConnection.close();
        } catch (SOAPException e) {
          logger.error("Error closing SOAP connection", e);
        }
      }
    }
  }

  @Override
  @Transactional
  public void getDarekStreetValueByDistrict(DarekLocality locality, DarekDistrict district) {
    SOAPConnection soapConnection = null;
    try {
      logger.info("Fetching Darek streets for district ID: {}", district.getDarekId());

      SOAPConnectionFactory soapConnectionFactory = SOAPConnectionFactory.newInstance();
      soapConnection = soapConnectionFactory.createConnection();

      String url = NAMESPACE + "AddressApi";
      SOAPMessage soapResponse =
          soapConnection.call(createSOAPRequestForStreetByDistrict(district), url);

      List<DarekStreet> darekList = parseSOAPResponseForStreet(soapResponse, locality, district);
      DarekStreetManagementRepository repository = Beans.get(DarekStreetManagementRepository.class);
      List<DarekStreet> newStreets =
          darekList.stream()
              .filter(
                  street ->
                      repository
                          .all()
                          .filter("self.darekId = ?", street.getDarekId())
                          .fetch()
                          .isEmpty())
              .collect(Collectors.toList());

      repository.saveAll(newStreets);

      logger.info("Darek streets saved successfully.");

    } catch (Exception e) {
      logger.error("Exception occurred during getDarekStreetValueByDistrict", e);
      throw new RuntimeException("Error during getDarekStreetValueByDistrict", e);
    } finally {
      if (soapConnection != null) {
        try {
          soapConnection.close();
        } catch (SOAPException e) {
          logger.error("Error closing SOAP connection", e);
        }
      }
    }
  }

  private SOAPMessage createSOAPRequestForRegion() throws SOAPException {

    MessageFactory messageFactory = MessageFactory.newInstance();
    SOAPMessage soapMessage = messageFactory.createMessage();

    SOAPPart soapPart = soapMessage.getSOAPPart();
    SOAPEnvelope envelope = soapPart.getEnvelope();
    envelope.addNamespaceDeclaration("ws", NAMESPACE);

    SOAPHeader header = envelope.getHeader();
    SOAPElement tokenElement = header.addChildElement("token", "ws");
    tokenElement.addTextNode(TOKEN);

    SOAPBody soapBody = envelope.getBody();
    SOAPElement getChildrenElement = soapBody.addChildElement("getChildren", "ws");
    SOAPElement parentElement = getChildrenElement.addChildElement("parent", "ws");
    parentElement.addTextNode("4948");

    soapMessage.saveChanges();
    return soapMessage;
  }

  private SOAPMessage createSOAPRequestForLocality(DarekRegion region) throws SOAPException {
    MessageFactory messageFactory = MessageFactory.newInstance();
    SOAPMessage soapMessage = messageFactory.createMessage();

    SOAPPart soapPart = soapMessage.getSOAPPart();
    SOAPEnvelope envelope = soapPart.getEnvelope();
    envelope.addNamespaceDeclaration("ws", NAMESPACE);

    SOAPHeader header = envelope.getHeader();
    SOAPElement tokenElement = header.addChildElement("token", "ws");
    tokenElement.addTextNode(TOKEN);

    SOAPBody soapBody = envelope.getBody();
    SOAPElement getChildrenElement = soapBody.addChildElement("getChildren", "ws");
    SOAPElement parentElement = getChildrenElement.addChildElement("parent", "ws");
    parentElement.addTextNode(String.valueOf(region.getDarekId()));

    soapMessage.saveChanges();
    return soapMessage;
  }

  private SOAPMessage createSOAPRequestForDistrict(DarekLocality locality) throws SOAPException {
    MessageFactory messageFactory = MessageFactory.newInstance();
    SOAPMessage soapMessage = messageFactory.createMessage();

    SOAPPart soapPart = soapMessage.getSOAPPart();
    SOAPEnvelope envelope = soapPart.getEnvelope();
    envelope.addNamespaceDeclaration("ws", NAMESPACE);

    SOAPHeader header = envelope.getHeader();
    SOAPElement tokenElement = header.addChildElement("token", "ws");
    tokenElement.addTextNode(TOKEN);

    SOAPBody soapBody = envelope.getBody();
    SOAPElement getChildrenElement = soapBody.addChildElement("getChildren", "ws");
    SOAPElement parentElement = getChildrenElement.addChildElement("parent", "ws");
    parentElement.addTextNode(String.valueOf(locality.getDarekId()));

    soapMessage.saveChanges();
    return soapMessage;
  }

  private SOAPMessage createSOAPRequestForStreetByLocality(DarekLocality locality)
      throws SOAPException {
    MessageFactory messageFactory = MessageFactory.newInstance();
    SOAPMessage soapMessage = messageFactory.createMessage();

    SOAPPart soapPart = soapMessage.getSOAPPart();
    SOAPEnvelope envelope = soapPart.getEnvelope();
    envelope.addNamespaceDeclaration("ws", NAMESPACE);

    SOAPHeader header = envelope.getHeader();
    SOAPElement tokenElement = header.addChildElement("token", "ws");
    tokenElement.addTextNode(TOKEN);

    SOAPBody soapBody = envelope.getBody();
    SOAPElement getStreetsByAteElement = soapBody.addChildElement("getStreetsByAte", "ws");
    SOAPElement ateElement = getStreetsByAteElement.addChildElement("ate", "ws");
    ateElement.addTextNode(String.valueOf(locality.getDarekId()));

    soapMessage.saveChanges();
    return soapMessage;
  }

  private SOAPMessage createSOAPRequestForStreetByDistrict(DarekDistrict district)
      throws SOAPException {
    MessageFactory messageFactory = MessageFactory.newInstance();
    SOAPMessage soapMessage = messageFactory.createMessage();

    SOAPPart soapPart = soapMessage.getSOAPPart();
    SOAPEnvelope envelope = soapPart.getEnvelope();
    envelope.addNamespaceDeclaration("ws", NAMESPACE);

    SOAPHeader header = envelope.getHeader();
    SOAPElement tokenElement = header.addChildElement("token", "ws");
    tokenElement.addTextNode(TOKEN);

    SOAPBody soapBody = envelope.getBody();
    SOAPElement getStreetsByAteElement = soapBody.addChildElement("getStreetsByAte", "ws");
    SOAPElement ateElement = getStreetsByAteElement.addChildElement("ate", "ws");
    ateElement.addTextNode(String.valueOf(district.getDarekId()));

    soapMessage.saveChanges();
    return soapMessage;
  }

  private List<DarekRegion> parseSOAPResponseForRegion(SOAPMessage soapResponse)
      throws SOAPException {
    List<DarekRegion> darekList = new ArrayList<>();

    SOAPBody soapBody = soapResponse.getSOAPBody();
    NodeList returnNodeList = soapBody.getElementsByTagName("return");

    for (int i = 0; i < returnNodeList.getLength(); i++) {
      SOAPElement returnElement = (SOAPElement) returnNodeList.item(i);
      DarekRegion region = new DarekRegion();
      region.setDarekId(getElementValue(returnElement, "id"));
      region.setNameRu(getElementValue(returnElement, "nameRu"));
      region.setNameEn(getElementValue(returnElement, "nameEn"));
      region.setNameKg(getElementValue(returnElement, "nameKg"));
      region.setIkaoA3(getElementValue(returnElement, "ikaoA3"));
      region.setType(getElementValue(returnElement, "type"));
      region.setTypeKg(getElementValue(returnElement, "typeKg"));
      region.setTypeKgShort(getElementValue(returnElement, "typeKgShort"));

      darekList.add(region);
    }

    return darekList;
  }

  private List<DarekLocality> parseSOAPResponseForLocality(
      SOAPMessage soapResponse, DarekRegion region) throws SOAPException {
    List<DarekLocality> darekList = new ArrayList<>();

    SOAPBody soapBody = soapResponse.getSOAPBody();

    NodeList responseNodeList = soapBody.getElementsByTagName("return");
    logger.info("node length: {}", responseNodeList.getLength());
    if (responseNodeList != null && responseNodeList.getLength() > 0) {
      NodeList returnNodeList =
          ((SOAPElement) responseNodeList.item(0)).getElementsByTagName("item");
      for (int i = 0; i < returnNodeList.getLength(); i++) {
        DarekLocality child = new DarekLocality();
        SOAPElement returnElement = (SOAPElement) returnNodeList.item(i);
        child.setDarekRegionLocalityId(region);
        child.setDarekId(getElementValue(returnElement, "id"));
        child.setNameRu(getElementValue(returnElement, "nameRu"));
        child.setNameEn(getElementValue(returnElement, "nameEn"));
        child.setNameKg(getElementValue(returnElement, "nameKg"));
        child.setIkaoA3(getElementValue(returnElement, "ikaoA3"));
        child.setType(getElementValue(returnElement, "type"));
        child.setTypeKg(getElementValue(returnElement, "typeKg"));
        child.setTypeKgShort(getElementValue(returnElement, "typeKgShort"));

        darekList.add(child);
        logger.info("Darek region {}", child);
      }
    }

    return darekList;
  }

  private List<DarekDistrict> parseSOAPResponseForDistrict(
      SOAPMessage soapResponse, DarekLocality locality) throws SOAPException {
    List<DarekDistrict> darekList = new ArrayList<>();

    SOAPBody soapBody = soapResponse.getSOAPBody();

    NodeList responseNodeList = soapBody.getElementsByTagName("return");
    logger.info("node length: {}", responseNodeList.getLength());
    if (responseNodeList != null && responseNodeList.getLength() > 0) {
      NodeList returnNodeList =
          ((SOAPElement) responseNodeList.item(0)).getElementsByTagName("item");
      for (int i = 0; i < returnNodeList.getLength(); i++) {
        DarekDistrict child = new DarekDistrict();
        SOAPElement returnElement = (SOAPElement) returnNodeList.item(i);
        child.setDarekLocalityDistrictId(locality);
        child.setDarekId(getElementValue(returnElement, "id"));
        child.setNameRu(getElementValue(returnElement, "nameRu"));
        child.setNameEn(getElementValue(returnElement, "nameEn"));
        child.setNameKg(getElementValue(returnElement, "nameKg"));
        child.setIkaoA3(getElementValue(returnElement, "ikaoA3"));
        child.setType(getElementValue(returnElement, "type"));
        child.setTypeKg(getElementValue(returnElement, "typeKg"));
        child.setTypeKgShort(getElementValue(returnElement, "typeKgShort"));

        darekList.add(child);
        logger.info("Darek district {}", child);
      }
    }

    return darekList;
  }

  private List<DarekStreet> parseSOAPResponseForStreet(
      SOAPMessage soapResponse, DarekLocality locality, DarekDistrict district)
      throws SOAPException {
    List<DarekStreet> darekList = new ArrayList<>();

    SOAPBody soapBody = soapResponse.getSOAPBody();

    NodeList responseNodeList = soapBody.getElementsByTagName("return");
    logger.info("node length: {}", responseNodeList.getLength());
    if (responseNodeList != null && responseNodeList.getLength() > 0) {
      NodeList returnNodeList =
          ((SOAPElement) responseNodeList.item(0)).getElementsByTagName("item");
      for (int i = 0; i < returnNodeList.getLength(); i++) {
        DarekStreet child = new DarekStreet();
        SOAPElement returnElement = (SOAPElement) returnNodeList.item(i);
        child.setDarekLocalityStreetId(locality);
        child.setDarekDistrictStreetId(district);
        child.setDarekId(getElementValue(returnElement, "id"));
        child.setNameRu(getElementValue(returnElement, "nameRu"));
        child.setNameKg(getElementValue(returnElement, "nameKg"));
        child.setTypeId(getElementValue(returnElement, "typeId"));
        child.setTypeRu(getElementValue(returnElement, "typeRu"));
        child.setTypeKg(getElementValue(returnElement, "typeKg"));
        child.setTypeShortRu(getElementValue(returnElement, "typeShortRu"));
        child.setTypeShortKg(getElementValue(returnElement, "typeShortKg"));

        darekList.add(child);
        logger.info("Darek district {}", child);
      }
    }

    return darekList;
  }

  private static String getElementValue(SOAPElement element, String tagName) throws SOAPException {
    NodeList nodeList = element.getElementsByTagName(tagName);
    if (nodeList.getLength() > 0) {
      return nodeList.item(0).getTextContent();
    }
    return null;
  }

  /**
   * Возвращает список всех населённых пунктов в виде DTO-объектов {@link DarekLocalityResponse}.
   * <p>
   * Метод получает все сущности {@link DarekLocality} из репозитория {@code darekLocalityRepository},
   * преобразует их в объекты ответа с помощью метода {@code DarekLocalityResponse.fromDarekLocality()},
   * и возвращает результат в виде списка.
   *
   * @return список всех населённых пунктов в виде объектов {@link DarekLocalityResponse}
   */
  @Override
  public List<DarekLocalityResponse> findAllLocalities() {
    List<DarekLocality> localities = darekLocalityRepository.all().order("nameRu").fetch();
    return localities.stream()
            .map(DarekLocalityResponse::fromDarekLocality)
            .toList();
  }

  /**
   * Возвращает список улиц (DarekStreet), относящихся к заданному населенному пункту.
   *
   * <p>Выполняется фильтрация по идентификатору localityId — только улицы, привязанные к этому
   * населенному пункту, попадают в результат. Возвращаемый список отсортирован в том порядке, в
   * каком данные хранятся в базе (если явно не задана сортировка).
   *
   * @param localityId идентификатор населённого пункта
   * @return список {@link DarekStreetResponse}, содержащий ID и название улицы на русском языке
   */
  @Override
  public List<DarekStreetResponse> findAllDarekStreetByLocalityId(Long localityId) {
    List<DarekStreet> streets =
        darekStreetRepository
            .all()
            .filter("self.darekLocalityStreetId = :localityId")
            .bind("localityId", localityId)
            .order("nameRu")
            .fetch();
    return streets.stream().map(DarekStreetResponse::fromDarekStreet).toList();
  }

  /**
   * Возвращает список номеров объектов недвижимости (Estate), расположенных на указанной улице.
   *
   * <p>Выполняется фильтрация по идентификатору улицы — streetId. Метод извлекает только номера
   * домов (поле estateNum) без дубликатов и другой дополнительной информации.
   *
   * @param streetId идентификатор улицы
   * @return список {@link DarekNumOfEstateResponse}, содержащий номера объектов недвижимости на
   *     данной улице
   */
  @Override
  public List<DarekNumOfEstateResponse> findAllNumOfEstatesByStreetId(Long streetId) {
    List<Estate> estates =
        estateRepository
            .all()
            .filter("self.estateDarekStreet.id = :streetId AND " +
                    "self.estateNum is not null")
            .bind("streetId", streetId)
            .order("estateNum")
            .fetch();
    return estates.stream()
            .map(DarekNumOfEstateResponse::fromEstate)
            .distinct()
            .toList();
  }
}
