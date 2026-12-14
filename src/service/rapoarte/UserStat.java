package service.rapoarte;

import domain.User;

/**
 * A user and the number of their friends.
 *
 * @param user social network user
 * @param nrPrieteni number of friends
 */
public record UserStat(User user, long nrPrieteni) {
}