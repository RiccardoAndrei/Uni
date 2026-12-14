package service;

import domain.CererePrietenie;
import domain.Friendship;
import domain.StatusCerere;
import domain.Tuple;
import domain.User;
import repository.Repository;

import service.rapoarte.CereriPeStatus;
import service.rapoarte.IstoricEveniment;
import service.rapoarte.PrieteniiPeLuna;
import service.rapoarte.StatisticiRaport;
import service.rapoarte.SugestiePrietenie;
import service.rapoarte.UserStat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Calculates social network reports using Stream API.
 */
public class RaportService {

    private final Repository<Long, User> userRepository;

    private final Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    private final Repository<Long, CererePrietenie>
            requestRepository;

    /**
     * Creates the reports service.
     *
     * @param userRepository user repository
     * @param friendshipRepository friendship repository
     * @param requestRepository friend request repository
     */
    public RaportService(
            Repository<Long, User> userRepository,
            Repository<Tuple<Long, Long>, Friendship> friendshipRepository,
            Repository<Long, CererePrietenie> requestRepository) {

        this.userRepository =
                Objects.requireNonNull(userRepository);

        this.friendshipRepository =
                Objects.requireNonNull(friendshipRepository);

        this.requestRepository =
                Objects.requireNonNull(requestRepository);
    }

    /**
     * R1: Returns one user's friendship and request history
     * in an inclusive period.
     * Request status is its current status.
     *
     * @param userId selected user ID
     * @param deLa inclusive start date
     * @param panaLa inclusive end date
     * @return history events ordered chronologically
     */
    public List<IstoricEveniment> istoricPePerioada(
            Long userId,
            LocalDate deLa,
            LocalDate panaLa) {

        verificaUtilizator(userId);

        if (deLa == null || panaLa == null) {
            throw new IllegalArgumentException(
                    "Ambele date sunt obligatorii.");
        }

        if (deLa.isAfter(panaLa)) {
            throw new IllegalArgumentException(
                    "Data de început nu poate depăși data de sfârșit.");
        }

        Map<Long, String> numeUtilizatori =
                userRepository.findAll()
                        .stream()
                        .collect(Collectors.toMap(
                                User::getId,
                                user -> user.getFirstName()
                                        + " "
                                        + user.getLastName()
                        ));

        Stream<IstoricEveniment> prietenii =
                friendshipRepository.findAll()
                        .stream()
                        .filter(friendship ->
                                userId.equals(friendship.getUserId1())
                                        || userId.equals(
                                        friendship.getUserId2()))
                        .filter(friendship ->
                                inPerioada(
                                        friendship.getFriendshipDate(),
                                        deLa,
                                        panaLa
                                ))
                        .map(friendship -> {

                            Long altId = userId.equals(
                                    friendship.getUserId1())
                                    ? friendship.getUserId2()
                                    : friendship.getUserId1();

                            return new IstoricEveniment(
                                    friendship.getFriendshipDate(),
                                    "PRIETENIE",
                                    "Cu: " + numeUtilizatori.getOrDefault(
                                            altId, "ID " + altId),
                                    null
                            );
                        });

        Stream<IstoricEveniment> cereri =
                requestRepository.findAll()
                        .stream()
                        .filter(request ->
                                userId.equals(request.getFromId())
                                        || userId.equals(
                                        request.getToId()))
                        .filter(request ->
                                inPerioada(
                                        request.getDate(),
                                        deLa,
                                        panaLa
                                ))
                        .map(request -> {

                            boolean trimisa =
                                    userId.equals(request.getFromId());

                            Long altId = trimisa
                                    ? request.getToId()
                                    : request.getFromId();

                            String nume =
                                    numeUtilizatori.getOrDefault(
                                            altId, "ID " + altId);

                            return new IstoricEveniment(
                                    request.getDate(),
                                    trimisa
                                            ? "CERERE TRIMISĂ"
                                            : "CERERE PRIMITĂ",
                                    (trimisa ? "Către: " : "De la: ")
                                            + nume,
                                    request.getStatus()
                            );
                        });

        return Stream.concat(prietenii, cereri)
                .sorted(
                        Comparator.comparing(
                                        IstoricEveniment::data)
                                .thenComparing(
                                        IstoricEveniment::tip)
                )
                .collect(Collectors.toList());
    }

    /**
     * R2: Returns the N users with most friends,
     * sorted alphabetically on ties.
     *
     * @param n number of users to include
     * @return users with their friendship counts
     */
    public List<UserStat> topUtilizatori(int n) {

        if (n <= 0) {
            throw new IllegalArgumentException(
                    "N trebuie să fie pozitiv.");
        }

        Map<Long, Set<Long>> prieteni =
                incarcaPrieteniile();

        return userRepository.findAll()
                .stream()
                .map(user -> new UserStat(
                        user,
                        prieteni.getOrDefault(
                                user.getId(), Set.of()
                        ).size()
                ))
                .sorted(
                        Comparator.comparingLong(
                                        UserStat::nrPrieteni)
                                .reversed()
                                .thenComparing(
                                        stat -> stat.user().getLastName(),
                                        String.CASE_INSENSITIVE_ORDER
                                )
                                .thenComparing(
                                        stat -> stat.user().getFirstName(),
                                        String.CASE_INSENSITIVE_ORDER
                                )
                                .thenComparing(
                                        stat -> stat.user().getId()
                                )
                )
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * R3: Suggests friends of friends who are
     * not already direct friends.
     *
     * Each suggestion includes the number
     * of distinct mutual friends.
     *
     * @param userId selected user ID
     * @return suggestions ordered by mutual friends descending
     */
    public List<SugestiePrietenie> sugestiiPrietenie(
            Long userId) {

        verificaUtilizator(userId);

        Map<Long, Set<Long>> prieteni =
                incarcaPrieteniile();

        Set<Long> prieteniDirecti =
                prieteni.getOrDefault(userId, Set.of());

        Map<Long, User> utilizatori =
                userRepository.findAll()
                        .stream()
                        .collect(Collectors.toMap(
                                User::getId,
                                Function.identity()
                        ));

        Map<Long, Long> comuni =
                prieteniDirecti.stream()
                        .flatMap(prieten ->
                                prieteni.getOrDefault(
                                        prieten, Set.of()
                                ).stream()
                        )
                        .filter(candidat ->
                                !candidat.equals(userId))
                        .filter(candidat ->
                                !prieteniDirecti.contains(candidat))
                        .collect(Collectors.groupingBy(
                                Function.identity(),
                                Collectors.counting()
                        ));

        return comuni.entrySet()
                .stream()
                .filter(entry ->
                        utilizatori.containsKey(entry.getKey()))
                .map(entry -> new SugestiePrietenie(
                        utilizatori.get(entry.getKey()),
                        entry.getValue()
                ))
                .sorted(
                        Comparator.comparingLong(
                                        SugestiePrietenie::nrPrieteniComuni)
                                .reversed()
                                .thenComparing(
                                        s -> s.user().getLastName(),
                                        String.CASE_INSENSITIVE_ORDER
                                )
                                .thenComparing(
                                        s -> s.user().getFirstName(),
                                        String.CASE_INSENSITIVE_ORDER
                                )
                                .thenComparing(
                                        s -> s.user().getId()
                                )
                )
                .collect(Collectors.toList());
    }

    /**
     * R4: Counts the selected user's sent and
     * received requests by status and friendships
     * created per calendar month.
     *
     * @param userId selected user ID
     * @return request and friendship statistics as records
     */
    public StatisticiRaport statistici(Long userId) {

        verificaUtilizator(userId);

        Map<StatusCerere, Long> cereriGrupate =
                requestRepository.findAll()
                        .stream()
                        .filter(request ->
                                userId.equals(request.getFromId())
                                        || userId.equals(
                                        request.getToId()))
                        .collect(Collectors.groupingBy(
                                CererePrietenie::getStatus,
                                Collectors.counting()
                        ));

        List<CereriPeStatus> cereriPeStatus =
                Arrays.stream(StatusCerere.values())
                        .map(status -> new CereriPeStatus(
                                status,
                                cereriGrupate.getOrDefault(
                                        status, 0L)
                        ))
                        .collect(Collectors.toList());

        Map<YearMonth, Long> prieteniiGrupate =
                friendshipRepository.findAll()
                        .stream()
                        .filter(friendship ->
                                userId.equals(friendship.getUserId1())
                                        || userId.equals(
                                        friendship.getUserId2()))
                        .collect(Collectors.groupingBy(
                                friendship -> YearMonth.from(
                                        friendship.getFriendshipDate()),
                                Collectors.counting()
                        ));

        List<PrieteniiPeLuna> prieteniiPeLuna =
                prieteniiGrupate.entrySet()
                        .stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entry -> new PrieteniiPeLuna(
                                entry.getKey(),
                                entry.getValue()
                        ))
                        .collect(Collectors.toList());

        return new StatisticiRaport(
                cereriPeStatus,
                prieteniiPeLuna
        );
    }

    /**
     * Loads all friendships once and creates
     * a bidirectional user-to-friends lookup.
     *
     * @return each user ID mapped to distinct friend IDs
     */
    private Map<Long, Set<Long>> incarcaPrieteniile() {

        return friendshipRepository.findAll()
                .stream()
                .flatMap(friendship -> Stream.of(
                        Map.entry(
                                friendship.getUserId1(),
                                friendship.getUserId2()
                        ),
                        Map.entry(
                                friendship.getUserId2(),
                                friendship.getUserId1()
                        )
                ))
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.mapping(
                                Map.Entry::getValue,
                                Collectors.toSet()
                        )
                ));
    }

    /**
     * Ensures that a selected user exists.
     *
     * @param userId user ID to validate
     */
    private void verificaUtilizator(Long userId) {

        if (userId == null ||
                userRepository.findOne(userId).isEmpty()) {

            throw new IllegalArgumentException(
                    "Selectează un utilizator valid.");
        }
    }

    /**
     * Checks whether a timestamp is between
     * two inclusive dates.
     *
     * @param data event timestamp
     * @param deLa start date
     * @param panaLa end date
     * @return whether the event is in the given period
     */
    private static boolean inPerioada(
            LocalDateTime data,
            LocalDate deLa,
            LocalDate panaLa) {

        LocalDate zi = data.toLocalDate();

        return !zi.isBefore(deLa)
                && !zi.isAfter(panaLa);
    }
}
