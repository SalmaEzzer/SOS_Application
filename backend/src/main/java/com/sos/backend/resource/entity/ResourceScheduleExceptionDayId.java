package com.sos.backend.resource.entity;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public class ResourceScheduleExceptionDayId implements Serializable {
    private UUID resourceId;
    private LocalDate exceptionDate;

    public ResourceScheduleExceptionDayId() {}

    public ResourceScheduleExceptionDayId(UUID resourceId, LocalDate exceptionDate) {
        this.resourceId = resourceId;
        this.exceptionDate = exceptionDate;
    }

    public UUID getResourceId() { return resourceId; }
    public void setResourceId(UUID resourceId) { this.resourceId = resourceId; }

    public LocalDate getExceptionDate() { return exceptionDate; }
    public void setExceptionDate(LocalDate exceptionDate) { this.exceptionDate = exceptionDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ResourceScheduleExceptionDayId that = (ResourceScheduleExceptionDayId) o;
        return Objects.equals(resourceId, that.resourceId) && Objects.equals(exceptionDate, that.exceptionDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(resourceId, exceptionDate);
    }
}
