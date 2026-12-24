package com.smartcampus.common.persistence.entity;

import com.smartcampus.common.domain.AcademicPeriod;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/**
 * JPA Embeddable mapping {@link AcademicPeriod} date range columns.
 */
@Embeddable
public class AcademicPeriodEmbeddable {

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    protected AcademicPeriodEmbeddable() {
    }

    public AcademicPeriodEmbeddable(AcademicPeriod period) {
        this.startDate = period.startDate();
        this.endDate = period.endDate();
    }

    public AcademicPeriod toDomain() {
        return new AcademicPeriod(startDate, endDate);
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
