package ui;

import domain.Friendship;
import domain.User;

import exceptions.RepositoryException;
import exceptions.ServiceException;
import exceptions.ValidationException;

import service.CommunityService;
import service.FriendshipService;
import service.UserService;

import util.paging.Page;
import util.paging.Pageable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Console user interface with database pagination.
 */
public class ConsoleUI {

    private final UserService users;
    private final FriendshipService friendships;
    private final CommunityService communities;

    private final Scanner scanner;

    private final boolean databaseMode;
    private final int pageSize;

    /**
     * Creates the console for manually assigned IDs.
     *
     * @param users user service
     * @param friendships friendship service
     * @param communities community service
     */
    public ConsoleUI(
            UserService users,
            FriendshipService friendships,
            CommunityService communities) {

        this(
                users,
                friendships,
                communities,
                false,
                3
        );
    }

    /**
     * Creates the console with a storage mode.
     *
     * @param users user service
     * @param friendships friendship service
     * @param communities community service
     * @param databaseMode whether database mode is enabled
     */
    public ConsoleUI(
            UserService users,
            FriendshipService friendships,
            CommunityService communities,
            boolean databaseMode) {

        this(
                users,
                friendships,
                communities,
                databaseMode,
                3
        );
    }

    /**
     * Creates the console with configured pagination.
     *
     * @param users user service
     * @param friendships friendship service
     * @param communities community service
     * @param databaseMode whether database mode is enabled
     * @param pageSize positive page size
     */
    public ConsoleUI(
            UserService users,
            FriendshipService friendships,
            CommunityService communities,
            boolean databaseMode,
            int pageSize) {

        if (pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page size must be positive."
            );
        }

        this.users = users;
        this.friendships = friendships;
        this.communities = communities;

        this.databaseMode = databaseMode;
        this.pageSize = pageSize;

        this.scanner = new Scanner(System.in);
    }

    private void printMenu() {

        System.out.println(
                "\nSocial Network"
        );

        System.out.println("1. Add user");
        System.out.println("2. Remove user");
        System.out.println("3. Add friendship");
        System.out.println("4. Remove friendship");
        System.out.println("5. Number of communities");
        System.out.println("6. Most sociable community");

        if (databaseMode) {
            System.out.println(
                    "7. Show users (paginated)"
            );
        } else {
            System.out.println("7. Show users");
        }

        System.out.println("8. Show friendships");

        if (databaseMode) {
            System.out.println(
                    "9. Show friends of a user (paginated)"
            );
        }

        System.out.println("0. Exit");
        System.out.print("Option: ");
    }

    private Long readLong(String prompt) {
        System.out.print(prompt);

        return Long.valueOf(
                scanner.nextLine().trim()
        );
    }

    private void addUser() {

        Long id = databaseMode
                ? null
                : readLong("User ID: ");

        System.out.print("First name: ");
        String firstName = scanner.nextLine();

        System.out.print("Last name: ");
        String lastName = scanner.nextLine();

        System.out.print("City: ");
        String city = scanner.nextLine();

        System.out.print("Email: ");
        String email = scanner.nextLine();

        System.out.print("Birth date (YYYY-MM-DD): ");

        LocalDate birthDate;

        try {
            birthDate = LocalDate.parse(
                    scanner.nextLine().trim()
            );

        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Birth date must use YYYY-MM-DD.", e
            );
        }

        User saved = users.addUser(
                id,
                firstName,
                lastName,
                city,
                email,
                birthDate
        );

        System.out.println(
                "User saved. ID: " + saved.getId()
        );
    }

    private void removeUser() {

        users.removeUser(
                readLong("User ID: ")
        );

        System.out.println(
                "User and friendships deleted."
        );
    }

    private void addFriendship() {

        Long id1 = readLong("First user ID: ");
        Long id2 = readLong("Second user ID: ");

        friendships.addFriendship(id1, id2);

        System.out.println("Friendship saved.");
    }

    private void removeFriendship() {

        Long id1 = readLong("First user ID: ");
        Long id2 = readLong("Second user ID: ");

        friendships.removeFriendship(id1, id2);

        System.out.println("Friendship deleted.");
    }

    /**
     * Navigates through pages retrieved from PostgreSQL.
     *
     * @param loader function that retrieves the page
     * @param printer function displaying a user
     * @param emptyMessage message for an empty result
     */
    private void navigatePages(
            Function<Pageable, Page<User>> loader,
            Consumer<User> printer,
            String emptyMessage) {

        int pageNumber = 0;

        while (true) {

            Page<User> page = loader.apply(
                    new Pageable(pageNumber, pageSize)
            );

            int total = page.getTotalNumberOfElements();

            int totalPages = Math.max(
                    1,
                    (int) (
                            ((long) total + pageSize - 1)
                                    / pageSize
                    )
            );

            if (pageNumber >= totalPages) {

                pageNumber = totalPages - 1;

                page = loader.apply(
                        new Pageable(pageNumber, pageSize)
                );
            }

            System.out.println(
                    "\nPagina " + (pageNumber + 1)
                            + " din " + totalPages
            );

            if (total == 0) {
                System.out.println(emptyMessage);

            } else {
                page.getElementsOnPage()
                        .forEach(printer);
            }

            System.out.print(
                    "\n[n] Inainte  "
                            + "[p] Inapoi  "
                            + "[q] Iesire: "
            );

            if (!scanner.hasNextLine()) {
                return;
            }

            String command =
                    scanner.nextLine()
                            .trim()
                            .toLowerCase();

            switch (command) {

                case "n":

                    if (pageNumber + 1 >= totalPages) {
                        System.out.println(
                                "Nu exista pagina urmatoare."
                        );

                    } else {
                        pageNumber++;
                    }

                    break;

                case "p":

                    if (pageNumber == 0) {
                        System.out.println(
                                "Esti deja la prima pagina."
                        );

                    } else {
                        pageNumber--;
                    }

                    break;

                case "q":
                    return;

                default:
                    System.out.println(
                            "Comanda invalida. "
                                    + "Foloseste n, p sau q."
                    );
                    break;
            }
        }
    }

    /**
     * Displays all users or paginated users depending on storage.
     */
    private void showUsers() {

        if (databaseMode) {

            navigatePages(
                    users::getUsersOnPage,
                    System.out::println,
                    "Nu exista utilizatori."
            );

            return;
        }

        List<User> list = users.getAllUsers();

        if (list.isEmpty()) {
            System.out.println("No users.");
        }

        list.forEach(System.out::println);
    }

    /**
     * Displays the paginated friend list of one user.
     */
    private void showFriendsPaged() {

        if (!databaseMode) {
            System.out.println(
                    "Pagination is available only for DATABASE."
            );
            return;
        }

        Long userId = readLong("User ID: ");

        navigatePages(
                pageable ->
                        users.getFriendsOnPage(
                                userId, pageable
                        ),

                friend -> System.out.println(
                        friend.getId() + " - "
                                + friend.getFirstName() + " "
                                + friend.getLastName()
                ),

                "Acest utilizator nu are prieteni."
        );
    }

    private void showFriendships() {

        List<Friendship> list =
                friendships.getAllFriendships();

        if (list.isEmpty()) {
            System.out.println("No friendships.");
        }

        list.forEach(System.out::println);
    }

    private void showMostSociableCommunity() {

        List<User> list =
                communities.getMostSociableCommunity();

        if (list.isEmpty()) {
            System.out.println("No users.");

        } else {
            System.out.println(
                    "Most sociable community:"
            );

            list.forEach(System.out::println);
        }
    }

    /**
     * Runs the main application menu.
     */
    public void run() {

        boolean running = true;

        while (running) {

            printMenu();

            if (!scanner.hasNextLine()) {
                break;
            }

            String option =
                    scanner.nextLine().trim();

            try {

                switch (option) {

                    case "1":
                        addUser();
                        break;

                    case "2":
                        removeUser();
                        break;

                    case "3":
                        addFriendship();
                        break;

                    case "4":
                        removeFriendship();
                        break;

                    case "5":
                        System.out.println(
                                "Number of communities: "
                                        + communities
                                        .getNumberOfCommunities()
                        );
                        break;

                    case "6":
                        showMostSociableCommunity();
                        break;

                    case "7":
                        showUsers();
                        break;

                    case "8":
                        showFriendships();
                        break;

                    case "9":
                        showFriendsPaged();
                        break;

                    case "0":
                        running = false;
                        System.out.println("Goodbye!");
                        break;

                    default:
                        System.out.println(
                                "Unknown option."
                        );
                        break;
                }

            } catch (NumberFormatException e) {

                System.out.println(
                        "Invalid numeric ID: "
                                + e.getMessage()
                );

            } catch (ValidationException e) {

                System.out.println(
                        "Validation error: "
                                + e.getMessage()
                );

            } catch (RepositoryException e) {

                System.out.println(
                        "Repository error: "
                                + e.getMessage()
                );

            } catch (ServiceException e) {

                System.out.println(
                        "Service error: "
                                + e.getMessage()
                );

            } catch (IllegalArgumentException e) {

                System.out.println(
                        "Invalid argument: "
                                + e.getMessage()
                );

            } catch (IllegalStateException e) {

                System.out.println(
                        "Operation unavailable: "
                                + e.getMessage()
                );
            }
        }
    }
}
