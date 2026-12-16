package com.kratee.copilot.eval;

import java.util.List;

public record EvalQuestion(
        int id,
        String question,
        String document,
        List<Integer> pages,
        boolean expectMatch) {
}