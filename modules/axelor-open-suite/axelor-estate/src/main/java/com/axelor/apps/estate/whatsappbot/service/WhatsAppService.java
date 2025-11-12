package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.apps.estate.db.UnifiedReceipt;
import com.axelor.apps.estate.whatsappbot.model.UserSession;

import java.io.IOException;

public interface WhatsAppService {

    void handleMessage(String phone, String messageText) throws IOException, InterruptedException;
    void sendTemplateMessage(String toPhoneNumber, String templateId, String[] params) throws IOException, InterruptedException;
    void sendSessionMessage(String toPhoneNumber, String text) throws IOException, InterruptedException;
    void sendSessionMessageFile(String toPhoneNumber, String text, UnifiedReceipt unifiedReceipt) throws IOException, InterruptedException;
}
