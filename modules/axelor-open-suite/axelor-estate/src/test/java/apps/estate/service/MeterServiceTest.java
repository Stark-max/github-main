package apps.estate.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.axelor.apps.base.db.Product;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.MeterType;
import com.axelor.apps.estate.db.repo.MeterManagementRepository;
import com.axelor.apps.estate.db.repo.MeterRepository;
import com.axelor.apps.estate.service.MeterServiceImpl;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class MeterServiceTest {
  private MeterServiceImpl meterService;

  @BeforeEach
  void setup() {
    MeterRepository meterRepository = mock(MeterRepository.class);
    meterService = new MeterServiceImpl(meterRepository);
  }

  @Test
  @SuppressWarnings("unchecked")
  void testGetMeterForProductAndEstate_WithMockedStatic() {
    Product product = new Product();
    product.setName("Water");

    Estate estate = new Estate();

    Meter meter1 = new Meter();
    MeterType meterType1 = new MeterType();
    meterType1.setType("Water");
    meter1.setMeterType(meterType1);

    Meter meter2 = new Meter();
    MeterType meterType2 = new MeterType();
    meterType2.setType("Electricity");
    meter2.setMeterType(meterType2);

    try (MockedStatic<Beans> beansMockedStatic = mockStatic(Beans.class)) {
      MeterManagementRepository meterManagementRepository = mock(MeterManagementRepository.class);

      Query<Meter> query = mock(Query.class);

      beansMockedStatic
          .when(() -> Beans.get(MeterManagementRepository.class))
          .thenReturn(meterManagementRepository);

      when(meterManagementRepository.all()).thenReturn(query);
      when(query.filter(anyString())).thenReturn(query);
      when(query.bind(anyString(), any())).thenReturn(query);
      when(query.fetch()).thenReturn(Arrays.asList(meter1, meter2));

      List<Meter> meters = meterService.getMeterForProductAndEstate(product, estate);

      assertNotNull(meters);
      assertEquals(1, meters.size());
      assertEquals(meter1, meters.get(0));
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void testGetMeterForProductAndEstate() {
    Product product = new Product();
    product.setName("Water");

    Estate estate = new Estate();

    Meter meter1 = new Meter();
    MeterType meterType1 = new MeterType();
    meterType1.setType("Water");
    meter1.setMeterType(meterType1);

    Meter meter2 = new Meter();
    MeterType meterType2 = new MeterType();
    meterType2.setType("Electricity");
    meter2.setMeterType(meterType2);

    try (MockedStatic<Beans> beansMockedStatic = mockStatic(Beans.class)) {
      MeterManagementRepository meterManagementRepository = mock(MeterManagementRepository.class);

      @SuppressWarnings("unchecked")
      Query<Meter> query = mock(Query.class);

      beansMockedStatic
          .when(() -> Beans.get(MeterManagementRepository.class))
          .thenReturn(meterManagementRepository);

      when(meterManagementRepository.all()).thenReturn(query);
      when(query.filter(anyString())).thenReturn(query);
      when(query.bind(anyString(), any())).thenReturn(query);
      when(query.fetch()).thenReturn(Arrays.asList(meter1, meter2));

      List<Meter> meters = meterService.getMeterForProductAndEstate(product, estate);

      assertNotNull(meters);
      assertEquals(1, meters.size());
      assertEquals(meter1, meters.get(0));
    }
  }
}
