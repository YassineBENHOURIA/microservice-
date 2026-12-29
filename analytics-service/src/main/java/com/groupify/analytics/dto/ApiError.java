package com.groupify.analytics.dto;

/** Même forme que les erreurs du reste du backend : { status, message } (lu par toast.fromError côté front). */
public record ApiError(int status, String message) {}
