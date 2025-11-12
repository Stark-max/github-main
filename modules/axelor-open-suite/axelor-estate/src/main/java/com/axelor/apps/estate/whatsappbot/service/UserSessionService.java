package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.apps.estate.whatsappbot.model.UserSession;

public interface UserSessionService {

    UserSession getSession(String phone);
    void updateSession(UserSession session);
    void clearSession(String phone);
    void cleanExpiredSessions();
}
