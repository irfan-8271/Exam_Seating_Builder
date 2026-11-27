package com.examseating.dto;

import java.time.Instant;
import java.util.List;

public record RosterBatchView(
        Long id,
        String name,
        String originalFileName,
        int studentCount,
        List<String> identityAttributes,
        List<String> classmateAttributes,
        Instant createdAt
) {}
