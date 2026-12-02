package com.kratee.copilot.document;

import java.util.UUID;

public record SearchResult(UUID documentId, int page, String text, double distance) {}