package service.rapoarte;

import domain.User;

/**
 * A suggested user and the number of mutual friends.
 *
 * @param user suggested user
 * @param nrPrieteniComuni number of mutual friends
 */
public record SugestiePrietenie(User user, long nrPrieteniComuni) {
}
