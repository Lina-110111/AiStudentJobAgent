package com.campus.jobagent.modules.dashboard.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record DashboardQuery(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate startDate,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate endDate
) {
}
