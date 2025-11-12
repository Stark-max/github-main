package com.axelor.apps.estate.whatsappbot.service;

import com.axelor.apps.estate.whatsappbot.model.UserSession;
import com.google.inject.Singleton;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class UserSessionServiceImpl implements UserSessionService{

    private final ConcurrentHashMap<String, UserSession> sessions = new ConcurrentHashMap<>();

    @Override
    public UserSession getSession(String phone) {
        return sessions.computeIfAbsent(phone, k -> {
            UserSession s = new UserSession();
            s.setPhoneNumber(k);
            s.setState("start");
            s.setLastUpdated(LocalDateTime.now());
            return s;
        });
    }

    @Override
    public void updateSession(UserSession session) {
        session.setLastUpdated(LocalDateTime.now());
        sessions.put(session.getPhoneNumber(), session);
    }

    @Override
    public void clearSession(String phone) {
        sessions.remove(phone);
    }

    @Override
    public void cleanExpiredSessions() {
        LocalDateTime now = LocalDateTime.now();
        sessions.entrySet().removeIf(session ->
                session.getValue().getLastUpdated().isBefore(now.minusDays(1))
        );
    }
}
