package apps.estate.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.axelor.apps.estate.db.Integration;
import com.axelor.apps.estate.db.repo.IntegrationRepository;
import com.axelor.apps.estate.service.ApiServiceImpl;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ApiServiceTest {

  private ApiServiceImpl apiService;

  @BeforeEach
  void setup() {
    apiService = new ApiServiceImpl();
  }

  @Test
  @SuppressWarnings("unchecked")
  void testSetDefaultValue() {

    Integration api1 = new Integration();
    api1.setName("API1");
    api1.setIsChosen(false);

    Integration api2 = new Integration();
    api2.setName("API2");
    api2.setIsChosen(false);

    List<Integration> apis = Arrays.asList(api1, api2);

    try (MockedStatic<Beans> beansMockedStatic = mockStatic(Beans.class)) {
      IntegrationRepository integrationRepo = mock(IntegrationRepository.class);
      Query<Integration> query = mock(Query.class);

      beansMockedStatic
          .when(() -> Beans.get(IntegrationRepository.class))
          .thenReturn(integrationRepo);

      when(integrationRepo.all()).thenReturn(query);
      when(query.fetch()).thenReturn(apis);

      apiService.setDefaultValue("API1");

      assertTrue(api1.getIsChosen());
      assertFalse(api2.getIsChosen());

      verify(integrationRepo, times(2)).save(any(Integration.class));
    }
  }
}
