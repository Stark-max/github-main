package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Partner;
import com.axelor.apps.estate.db.*;
import com.axelor.csv.script.ImportEstateByEni;
import com.axelor.db.Model;
import java.math.BigDecimal;
import java.util.Map;

public interface ImportEstateHelper {

  //  DarekRegion findOrCreateRegion(String nameRu);
  //
  //  DarekLocality findOrCreateLocality(String nameRu, DarekRegion region);
  //
  //  DarekDistrict findOrCreateDistrict(String nameRu, DarekLocality locality);
  //
  //  DarekStreet findOrCreateStreet(
  //      String nameRu, String typeRu, DarekLocality locality, DarekDistrict district);

  DarekRegion findOrCreateRegion(String nameRu);

  ImportEstateByEni.AddrParts parseAddress(String rawAddress);

  DarekLocality findOrCreateLocality(String nameRu, DarekRegion region);

  DarekDistrict findOrCreateDistrict(String nameRu, DarekLocality locality);

  DarekStreet findOrCreateStreet(String nameRu, String typeRu, DarekLocality locality);

  EstateZone findOrCreateZone(String zoneCode);

  EstateType findOrCreateEstateType(String typeCode);

  SupplyType findOrCreateSupplyType(String typeCode);

  Partner findPartnerBySimpleFullName(String fullName);

  //  Estate findExistingEstate(EstateCsvRow row);

  Estate findEstateByAddress(ImportEstateByEni.AddrParts parts);

  void fillEstateFromCsvRow(
      Estate estate, Map<String, Object> rawValues, ImportEstateByEni.AddrParts addrParts);

  Estate saveEstate(Estate estate);

  //  Estate findOrCreateEstate(EstateCsvRow row);

  <T extends Model> T managed(T entity);

  Estate findOrCreateEstate(EstateCsvRow row);

  class EstateCsvRow {
    public String importId;
    public String estateStateCode;
    public String estateDarekStreet;
    public Integer estateNum;
    public Integer estateSubNum;
    public String estateAddLiter;
    public BigDecimal estateArea;
    public Integer floor;
    public String estateType;
    public String supplyType;
    public boolean sewerage;
    public boolean water;
    public boolean heating;
    public String estateSubscriber;
    public String estateDarekLocality;
    public String estateDarekRegion;
    public String estateDarekDistrict;
    public String estateZone;
  }

  class EstateCsvRowWithAddress {
    public String address;
    public String estateStateCode;
    public String estateSubscriber;
    public String estateType;
    public String estateArea;
    public String supplyType;
    private String isSewerage;
    private String isWater;
    private String isHeating;
    private String floor;
  }
}
