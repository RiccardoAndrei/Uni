package service.rapoarte;

import domain.StatusCerere;

import java.time.LocalDateTime;

/**
 * Represents a friendship or friendship request
 * event displayed in the history report.
 *
 * @param data event date and time
 * @param tip event type
 * @param detalii event description
 * @param status current request status, or null for a friendship
 */

public record IstoricEveniment (
    LocalDateTime data,
    String tip,
    String detalii,
    StatusCerere status) {
}
