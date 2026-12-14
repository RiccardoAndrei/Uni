package service.rapoarte;

import domain.StatusCerere;

/**
 * Number of friendship requests with a particular current status.
 *
 * @param status friendship request status
 * @param numar number of requests
 */
public record CereriPeStatus(StatusCerere status, long numar) {
}
