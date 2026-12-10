package com.example.recruitment.dto.application;

/** The resume submitted with an application. It may have been deleted since; the submitted file stays available. */
public record ApplicationResumeRef(Long id, String originalFilename) {
}
