package com.kratee.copilot.document;

import jakarta.validation.constraints.NotBlank;

public record AskRequest(@NotBlank String question) {}
