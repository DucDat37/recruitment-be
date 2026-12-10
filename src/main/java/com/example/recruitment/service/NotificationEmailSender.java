package com.example.recruitment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Sends notification emails on the async executor, so a slow SMTP server does not delay the request that caused the
 * notification (decision P9-10). A failure is logged and never reaches the caller.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEmailSender {

	private final EmailSender emailSender;

	@Async
	public void sendAsync(NotificationEmail email) {
		try {
			emailSender.send(email.to(), email.subject(), email.body());
		} catch (RuntimeException ex) {
			log.warn("Could not send notification email \"{}\": {}", email.subject(), ex.getMessage());
		}
	}
}
