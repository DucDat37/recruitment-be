package com.example.recruitment.service;

/** A job was published for the first time (decision P9-5). Listeners run after the commit. */
public record JobPublishedEvent(Long jobId, Long companyId, String title) {
}
