package com.axelor.apps.estate.service;

import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.meta.db.MetaFile;

public interface MegaComQrService {
    MetaFile generateQrForUnifiedReceiptFile(UnifiedReceipt receipt) throws Exception;
}
