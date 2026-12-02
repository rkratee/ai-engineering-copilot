package com.kratee.copilot.document;

import java.util.List;

public record AskResponse(String answer, List<Integer> pages) {}
