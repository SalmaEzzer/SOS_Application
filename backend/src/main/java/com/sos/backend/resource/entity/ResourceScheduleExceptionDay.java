package com.sos.backend.resource.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "resource_schedule_exception_days", schema = "sos")
@IdClass(ResourceScheduleExceptionDayId.class)
public class ResourceScheduleExceptionDay {
    @Id
    @Column(name = "resource_id", nullable = false)
    private UUID resourceId;

    @Id
    @Column(name = "exception_date", nullable = false)
    private LocalDate exceptionDate;

    @Column(name = "closed_all_day", nullable = false)
    private boolean closedAllDay;

    @Column(name = "note", length = 240)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumns({
        @JoinColumn(name = "resource_id", referencedColumnName = "resource_id"),
        @JoinColumn(name = "exception_date", referencedColumnName = "exception_date")
    })
    private Set<ResourceScheduleExceptionInterval> intervals = new HashSet<>();

    public ResourceScheduleExceptionDay() {}

    public ResourceScheduleExceptionDay(UUID resourceId, LocalDate exceptionDate, boolean closedAllDay, String note) {
        this.resourceId = resourceId;
        this.exceptionDate = exceptionDate;
        this.closedAllDay = closedAllDay;
        this.note = note;
    }

    public UUID getResourceId() { return resourceId; }
    public void setResourceId(UUID resourceId) { this.resourceId = resourceId; }

    public LocalDate getExceptionDate() { return exceptionDate; }
    public void setExceptionDate(LocalDate exceptionDate) { this.exceptionDate = exceptionDate; }

    public boolean isClosedAllDay() { return closedAllDay; }
    public void setClosedAllDay(boolean closedAllDay) { this.closedAllDay = closedAllDay; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Set<ResourceScheduleExceptionInterval> getIntervals() { return intervals; }
    public void setIntervals(Set<ResourceScheduleExceptionInterval> intervals) { this.intervals = intervals; }
}
