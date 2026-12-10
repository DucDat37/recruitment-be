package com.example.recruitment.service;

/** An email to send after the notification was stored (decision P9-10). */
public record NotificationEmail(String to, String subject, String body) {
}
