/*
 * Axelor Business Solutions
 *
 * Copyright (C) 2005-2024 Axelor (<http://axelor.com>).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.axelor.apps.base.service;

import com.axelor.apps.account.db.AccountManagement;
import com.axelor.apps.account.db.PaymentMode;
import com.axelor.apps.account.db.repo.AccountManagementRepository;
import com.axelor.apps.account.db.repo.PaymentModeRepository;
import com.axelor.apps.base.db.Company;
import com.axelor.apps.base.db.repo.CompanyRepository;
import com.axelor.inject.Beans;
import com.google.inject.Inject;
import java.util.ArrayList;
import java.util.List;

public class PaymentModeServiceImpl implements PaymentModeService {

  private final PaymentModeRepository paymentModeRepository;

  @Inject
  public PaymentModeServiceImpl(PaymentModeRepository paymentModeRepository) {
    this.paymentModeRepository = paymentModeRepository;
  }

  @Override
  public List<AccountManagement> getAccountManagementDefaults() {
    List<AccountManagement> accountManagementList = new ArrayList<>();
    List<Company> companyList = Beans.get(CompanyRepository.class).all().fetch();
    for (Company company : companyList) {
      AccountManagement accountManagement = new AccountManagement();
      accountManagement.setCompany(company);
      accountManagement.setTypeSelect(AccountManagementRepository.TYPE_PAYMENT);
      accountManagementList.add(accountManagement);
    }
    return accountManagementList;
  }

  @Override
  public List<String> getPaymentModes() {
    List<PaymentMode> paymentModes = paymentModeRepository.all().fetch();
    List<String> paymentModeList = new ArrayList<>();
    for (PaymentMode paymentMode : paymentModes) {
      paymentModeList.add(paymentMode.getName());
    }
    return paymentModeList;
  }

  @Override
  public String getDeeplink(String system, String accountNumber, String amount) {
    String link = "";
    if (system.equals("MegaPay")) {
      link =
          "https://megapay.kg/#deeplink?serviceId="
              + 1
              + "&amount="
              + amount
              + "&destination="
              + accountNumber
              + "&special=false";
    } else if (system.equals("Pay24")) {
      link =
          "https://pay24.asia/app/dashboard/payment?serviceId="
              + 1
              + "&requisite="
              + accountNumber
              + "&amount="
              + amount;
    } else if (system.equals("Optima Bank")) {
      link =
          "https://mobile.optima24.kg/payments/payment-create?amount="
              + amount
              + "&requisites="
              + accountNumber
              + "&serviceId="
              + 1;
    }
    return link;
  }
}
