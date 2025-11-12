package com.axelor.apps.estate.service;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.base.db.Partner;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.dto.*;
import com.axelor.apps.estate.dto.request.AddEstateWithSubNumByClientsRequest;
import com.axelor.apps.estate.dto.request.AddEstateWithoutSubNumByClientsRequest;
import com.axelor.apps.estate.dto.request.GetSavedEstatesByClientRequest;
import com.axelor.apps.estate.dto.request.SortEstateRequest;
import com.axelor.apps.estate.dto.response.EstateForClientsResponse;
import com.axelor.apps.estate.dto.response.EstateResponse;
import com.axelor.apps.estate.dto.response.ReadingResponse;
import com.axelor.apps.estate.rest.TestRestController;
import java.math.BigDecimal;
import java.util.List;

public interface EstateService {

  boolean isApartmentNumberAvailable(Integer t, String viewTitleEstate);

  boolean isHouseAvailable(int t, String viewTitleEstate);

  void createApartment(int num, Estate estate);

  void createEstate(int estateNum, Estate estate);

  void createApartmentAndAccount(int i, Estate estate);

  void createEstateAndAccount(int i, Estate estate);

  String generateUtilityAccountNumber();

  boolean isIncorrectAccountValue(Estate estate);

  void updateEstateBalance(Estate paymentEstate, BigDecimal paidAmount) throws AxelorException;

  boolean isThereDuplicateAccountQuery(Estate estate, boolean isInArchived);

  Estate findByAccount(String account);

  void addMeterReadings(Estate estate, List<TestRestController.MeterReading> data);

  void pullMEData(List<Estate> estateList);

  Estate findByFullAddress(String fullAddress);

  Estate findByRegisteredAddress(RegisterDto registerDto);

  List<MeterDto> checkMeter(String address);

  Partner checkClient(String address);

  List<MeterDataDto> getMetersData(String address, String meterName);

  EstateResponse findEstateByAccount(String account);

  List<EstateResponse> findAllEstatesByName(String name);

  List<EstateResponse> findAllEstatesByAddress(
      com.axelor.apps.estate.dto.request.GetEstatesByAddressRequest request);

  List<EstateResponse> filterEstate(com.axelor.apps.estate.dto.request.FilterEstateRequest request);

  List<EstateResponse> sortEstate(SortEstateRequest request);

  EstateResponse findEstateById(Long id);

  List<ReadingResponse> findReadingsByEstateId(Long id);

  EstateForClientsResponse findEstateForAddWithoutSubNum(
      AddEstateWithoutSubNumByClientsRequest request);

  EstateForClientsResponse findEstateForAddWithSubNum(AddEstateWithSubNumByClientsRequest request);

  List<EstateForClientsResponse> findAllSavedEstatesByClient(
      GetSavedEstatesByClientRequest request);

  EstateForClientsResponse findEstateForClientById(Long id);

  BlueCardDataDto getBlueCardData(RequestDto requestDto);

  List<YellowCardDataDto> getYellowCards(String address);
}
