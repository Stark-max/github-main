package com.axelor.apps.estate.service;

import com.axelor.apps.base.db.Product;
import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.Meter;
import com.axelor.apps.estate.db.repo.MeterManagementRepository;
import com.axelor.apps.estate.db.repo.MeterRepository;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.io.*;
import java.lang.invoke.MethodHandles;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wslite.json.JSONArray;
import wslite.json.JSONException;
import wslite.json.JSONObject;

public class MeterServiceImpl implements MeterService {
  private static final Logger LOG = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  protected MeterRepository meterRepository;

  @Inject
  public MeterServiceImpl(MeterRepository meterRepository) {
    this.meterRepository = meterRepository;
  }

  @Override
  public JSONArray checkMeter(Meter meterName) throws IOException {
    HttpURLConnection connection = null;
    JSONObject jsonResponse = null;
    try {
      connection = getHttpURLConnection(meterName);
      int responseCode = connection.getResponseCode();
      if (responseCode == HttpURLConnection.HTTP_OK) {
        try (InputStream is = connection.getInputStream()) {
          String responseString =
              new BufferedReader(new InputStreamReader(is))
                  .lines()
                  .collect(Collectors.joining("\n"));

          LOG.info("Response: {}", responseString);
          jsonResponse = new JSONObject(responseString);
          JSONObject data = jsonResponse.getJSONObject("data");
          return data.getJSONArray("meters");
        }
      } else {
        LOG.error("HTTP error code: {}", responseCode);
      }
    } catch (SocketTimeoutException | ProtocolException | MalformedURLException | JSONException e) {
      LOG.error("Error during HTTP request", e);
      return null;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
    return null;
  }

  public List<Meter> getMeterForProductAndEstate(Product product, Estate estate) {
    List<Meter> meters =
        Beans.get(MeterManagementRepository.class)
            .all()
            .filter("self.meterEstate =: estate")
            .bind("estate", estate)
            .fetch();
    List<Meter> filteredMeters = new ArrayList<>();

    for (Meter meter : meters) {
      LOG.info(
          "Checking meter for product and estate. Product: {}, Estate: {}",
          product.getName(),
          estate);
      if (isMeterSuitableForProduct(meter, product)) {
        filteredMeters.add(meter);
      }
    }
    LOG.info("Filtered list: {}", filteredMeters);
    return filteredMeters.isEmpty() ? null : filteredMeters;
  }

  private boolean isMeterSuitableForProduct(Meter meter, Product product) {
    return product.getName() != null
        && meter.getMeterType() != null
        && product.getName().equals(meter.getMeterType().getType());
  }

  private static HttpURLConnection getHttpURLConnection(Meter meter) throws IOException {
    String urlParameters = "{\"list\" : [\"" + "2-1-" + meter.getMeterName() + "\"]}";
    LOG.info("API meter {}", meter);
    URL url = new URL(meter.getIntegrationApi().getLink());
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();

    connection.setRequestMethod("POST");
    connection.setRequestProperty(
        "Authorization",
        meter.getIntegrationApi().getUserAccount() + ":" + meter.getIntegrationApi().getToken());
    connection.setRequestProperty("Content-Type", "application/json");
    connection.setDoOutput(true);

    try (DataOutputStream wr = new DataOutputStream(connection.getOutputStream())) {
      wr.writeBytes(urlParameters);
      wr.flush();
    }
    return connection;
  }
}
