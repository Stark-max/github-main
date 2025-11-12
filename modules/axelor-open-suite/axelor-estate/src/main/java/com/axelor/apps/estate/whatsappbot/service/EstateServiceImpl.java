package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.apps.estate.db.Estate;
import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.db.repo.EstateRepository;
import com.google.inject.Inject;

import java.io.File;
import java.util.Comparator;
import java.util.List;

public class EstateServiceImpl extends EstateRepository implements EstateService {

    protected EstateRepository estateRepository;

    @Inject
    public EstateServiceImpl(EstateRepository estateRepository) {
        this.estateRepository = estateRepository;
    }

    @Override
    public Estate findByAccountGarbage(String account) {
        return estateRepository.all()
                .filter("self.sewerageAccount = :account")
                .bind("account", account)
                .fetchOne();
    }

    @Override
    public Estate findByAccountWater(String account) {
        return estateRepository.all()
                .filter("self.waterAccount = :account")
                .bind("account", account)
                .fetchOne();
    }

    @Override
    public Estate findByAccountHeat(String account) {
        return estateRepository.all()
                .filter("self.heatingAccount = :account")
                .bind("account", account)
                .fetchOne();
    }

    @Override
    public UnifiedReceipt findByEstateAccount(String account) {
        Estate estate = estateRepository.all()
                .filter("self.estateAccount = :account")
                .bind("account", account)
                .fetchOne();
        if (estate == null) {
            return null;
        }
        return estate.getUnifiedReceiptList().stream()
                .max(Comparator.comparing(UnifiedReceipt::getCreatedOn))
                .orElse(null);

    }
}
