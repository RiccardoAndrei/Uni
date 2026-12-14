package service.rapoarte;

import java.time.YearMonth;

/**
 * Number of friendships created in a calendar month.
 *
 * @param luna year and month
 * @param numar number of new friendships
 */
public record PrieteniiPeLuna(YearMonth luna, long numar) {
}