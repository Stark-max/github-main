package apps.estate.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.axelor.apps.base.AxelorException;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.axelor.apps.estate.service.EstateServiceImpl;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import com.google.inject.persist.Transactional;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Random;
import javax.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class EstateServiceTest {

  private EstateServiceImpl estateService;
  private EstateRepository repository;
  private Query<Estate> query;
  private EntityManager em;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {

    repository = mock(EstateRepository.class);
    query = mock(Query.class);
    em = mock(EntityManager.class);

    when(repository.all()).thenReturn(query);
    when(query.filter(anyString())).thenReturn(query);
    when(query.bind(anyString(), any())).thenReturn(query);

    estateService = new EstateServiceImpl(repository, em, new Random());
  }

  @Test
  void testGenerateUtilityAccountNumber() {

    when(query.count()).thenReturn(0L);

    boolean available = estateService.isApartmentNumberAvailable(83, "Estate View");

    assertTrue(available);
  }

  @Test
  void testIsApartmentNumberAvailable_WhenNotAvailable() {

    when(query.count()).thenReturn(1L);

    boolean available = estateService.isApartmentNumberAvailable(123, "Estate View");

    assertFalse(available);
  }

  @Test
  void testCreateEstate_WhenHouseAvailable() {

    //    when(query.count()).thenReturn(0L);
    //
    //    Estate estate = new Estate();
    //    DarekLocality locality = new DarekLocality();
    //    locality.setNameEn("Estate View");
    //    estate.setEstateDarekLocality(locality);
    //    estate.setEstateNum(1);
    //
    //    estateService.createEstate(1, estate);
    //
    //    ArgumentCaptor<Estate> estateCaptor = ArgumentCaptor.forClass(Estate.class);
    //    verify(repository, times(1)).save(estateCaptor.capture());
    //
    //    Estate savedEstate = estateCaptor.getValue();
    //
    //    assertEquals(1, savedEstate.getEstateNum());
    //    assertEquals("Estate View, д 1", savedEstate.getViewTitleEstate());
  }

  @Test
  void testCreateEstate_WhenHouseNotAvailable() {

    when(query.count()).thenReturn(1L);

    Estate estate = new Estate();
    estate.setViewTitleEstate("Estate View");

    estateService.createEstate(1, estate);

    verify(repository, never()).save(any(Estate.class));
  }

  @Test
  @Transactional
  void testUpdateEstateBalance_Success() throws AxelorException {

    Estate estate = new Estate();
    estate.setEstateBalance(new BigDecimal("100.00"));

    BigDecimal paidAmount = new BigDecimal("50.005");

    try (MockedStatic<Beans> beansMockedStatic = mockStatic(Beans.class)) {
      EstateRepository estateRepositoryMock = mock(EstateRepository.class);
      beansMockedStatic
          .when(() -> Beans.get(EstateRepository.class))
          .thenReturn(estateRepositoryMock);

      estateService = new EstateServiceImpl(estateRepositoryMock, null, new Random());

      estateService.updateEstateBalance(estate, paidAmount);

      assertEquals(0, new BigDecimal("150.01").compareTo(estate.getEstateBalance()));

      verify(estateRepositoryMock, times(1)).save(estate);
    }
  }

  @Test
  void testUpdateEstateBalance_NullEstate() {
    BigDecimal paidAmount = new BigDecimal("50.00");

    AxelorException exception =
        assertThrows(
            AxelorException.class,
            () -> {
              estateService.updateEstateBalance(null, paidAmount);
            });

    assertEquals("No estate associated with this payment voucher.", exception.getMessage());
  }

  @Test
  void testIsIncorrectAccountValue_NullOrEmpty() {
    Estate estate = new Estate();
    estate.setEstateAccount(null);

    assertTrue(estateService.isIncorrectAccountValue(estate));

    estate.setEstateAccount("");
    assertTrue(estateService.isIncorrectAccountValue(estate));
  }

  @Test
  void testIsIncorrectAccountValue_Invalid() {
    Estate estate = new Estate();
    estate.setEstateAccount("ABC123");

    assertTrue(estateService.isIncorrectAccountValue(estate));
  }

  @Test
  void testIsIncorrectAccountValue_Valid() {
    Estate estate = new Estate();
    estate.setEstateAccount("123456");

    assertFalse(estateService.isIncorrectAccountValue(estate));
  }

  @Test
  void testIsThereDuplicateAccountQuery_NoDuplicates() {
    Estate estate = new Estate();
    estate.setEstateAccount("123456");

    javax.persistence.Query queryMock = mock(javax.persistence.Query.class);
    when(em.createQuery(anyString())).thenReturn(queryMock);
    when(queryMock.setParameter(anyString(), any())).thenReturn(queryMock);
    when(queryMock.getResultList()).thenReturn(Collections.emptyList());

    estateService = new EstateServiceImpl(repository, em, new Random());

    boolean result = estateService.isThereDuplicateAccountQuery(estate, false);
    assertFalse(result);
  }

  @Test
  void testIsThereDuplicateAccountQuery_WithDuplicates() {
    Estate estate = new Estate();
    estate.setEstateAccount("123456");

    javax.persistence.Query queryMock = mock(javax.persistence.Query.class);
    when(em.createQuery(anyString())).thenReturn(queryMock);
    when(queryMock.setParameter(anyString(), any())).thenReturn(queryMock);
    when(queryMock.getResultList()).thenReturn(Collections.singletonList(new Estate()));

    estateService = new EstateServiceImpl(repository, em, new Random());

    boolean result = estateService.isThereDuplicateAccountQuery(estate, false);
    assertTrue(result);
  }
}
