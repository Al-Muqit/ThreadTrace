package com.threadtrace.threadtrace.pattern.observer;

public interface CertificateObserver {
    void onCertificateAlert(CertificateAlertEvent event);
}