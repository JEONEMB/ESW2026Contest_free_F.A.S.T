package com.fast.backend.transport.dto;

import jakarta.validation.constraints.NotBlank;

/** PATCH /api/transport-tasks/{taskId}/assign 요청(설계 기준 9장). */
public record TransportTaskAssignRequest(
        @NotBlank String vehicleId
) {
}
