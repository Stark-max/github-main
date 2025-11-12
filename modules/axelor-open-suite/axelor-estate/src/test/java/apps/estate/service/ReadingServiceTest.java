package apps.estate.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.Reading;
import com.axelor.apps.estate.db.repo.MeterRepository;
import com.axelor.apps.estate.db.repo.ReadingRepository;
import com.axelor.apps.estate.db.repo.ReadingSourceRepository;
import com.axelor.apps.estate.service.MeterService;
import com.axelor.apps.estate.service.ReadingServiceImpl;
import com.axelor.auth.db.repo.UserRepository;
import com.axelor.db.Query;
import com.axelor.inject.Beans;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import javax.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ReadingServiceTest {

  private ReadingServiceImpl readingService;

  @BeforeEach
  void setup() {
    ReadingRepository readingRepository = mock(ReadingRepository.class);
    EntityManager entityManager = mock(EntityManager.class);
    MeterRepository meterRepository = mock(MeterRepository.class);
    UserRepository userRepository = mock(UserRepository.class);
    MeterService meterService = mock(MeterService.class);
    ReadingSourceRepository sourceRepository = mock(ReadingSourceRepository.class);

    readingService =
        new ReadingServiceImpl(
            readingRepository,
            entityManager,
            meterRepository,
            userRepository,
            sourceRepository,
            meterService);
  }

  @Test
  @SuppressWarnings("unchecked")
  void testGetPreviousReadingValue() {
    Meter meter = new Meter();
    meter.setId(1L);

    Reading reading1 = new Reading();
    reading1.setReading(new BigDecimal("100"));
    reading1.setReadingDate(LocalDateTime.of(2023, 3, 1, 0, 0));

    Reading reading2 = new Reading();
    reading2.setReading(new BigDecimal("150"));
    reading2.setReadingDate(LocalDateTime.of(2023, 4, 1, 0, 0));

    List<Reading> readings = Arrays.asList(reading2, reading1);

    try (MockedStatic<Beans> beansMockedStatic = mockStatic(Beans.class)) {
      ReadingRepository mockReadingRepo = mock(ReadingRepository.class);
      @SuppressWarnings("unchecked")
      Query<Reading> query = mock(Query.class);

      beansMockedStatic.when(() -> Beans.get(ReadingRepository.class)).thenReturn(mockReadingRepo);

      when(mockReadingRepo.all()).thenReturn(query);
      when(query.filter(anyString())).thenReturn(query);
      when(query.bind(anyString(), any())).thenReturn(query);
      when(query.fetch()).thenReturn(readings);

      BigDecimal previousReading = readingService.getPreviousReadingValue(meter);

      assertEquals(new BigDecimal("100"), previousReading);
    }
  }
}
