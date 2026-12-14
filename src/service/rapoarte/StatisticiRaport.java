package service.rapoarte;

import java.util.List;

/**
 * Statistics for the selected social network user.
 *
 * @param cereriPeStatus request counts grouped by status
 * @param prieteniiPeLuna monthly counts of new friendships
 */
public record StatisticiRaport(
        List<CereriPeStatus> cereriPeStatus,
        List<PrieteniiPeLuna> prieteniiPeLuna) {
}
