package com.noobplayz.automationwatchdog.core;

public enum MonitorStatus {
    OK,
    WARNING,
    ALERT;

    public boolean isProblem() {
        return this != OK;
    }
}