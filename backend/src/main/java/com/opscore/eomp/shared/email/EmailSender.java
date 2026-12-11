package com.opscore.eomp.shared.email;

public interface EmailSender {
    void send(String recipient, String subject, String body);
}
