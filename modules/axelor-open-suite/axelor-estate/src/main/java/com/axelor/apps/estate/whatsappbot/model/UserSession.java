package com.axelor.apps.estate.whatsappbot.model;

import java.time.LocalDateTime;

public class UserSession {
    private String phoneNumber;
    private String state; // e.g., "idle", "awaiting_account"
    private String selectedMp;
    private String account;
    private LocalDateTime lastUpdated;

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getSelectedMp() {
        return selectedMp;
    }

    public void setSelectedMp(String selectedMp) {
        this.selectedMp = selectedMp;
    }

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
