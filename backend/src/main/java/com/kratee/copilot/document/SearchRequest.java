package com.kratee.copilot.document;

import jakarta.validation.constraints.NotBlank;

public record SearchRequest(@NotBlank String question) {}