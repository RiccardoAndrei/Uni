package service;

import criteria.CriteriiUtilizator;

import domain.Friendship;
import domain.Tuple;
import domain.User;

import exceptions.ServiceException;

import repository.PagingRepository;
import repository.Repository;
import repository.db.PrietenieDbRepository;

import util.paging.Page;
import util.paging.Pageable;

import util.observer.Observable;
import util.observer.Observer;

import validation.Validator;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Provides user operations and notifies observers about changes.
 */
public class UserService implements Observable {

    private final Repository<Long, User> userRepository;

    private final Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    private final Validator<User> validator;

    private final Set<Observer> observers =
            new CopyOnWriteArraySet<>();

    /**
     * Creates the user service.
     *
     * @param userRepository user repository
     * @param friendshipRepository friendship repository
     * @param validator user validator
     */
    public UserService(
            Repository<Long, User> userRepository,
            Repository<Tuple<Long, Long>, Friendship> friendshipRepository,
            Validator<User> validator) {

        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
        this.validator = validator;
    }

    /** {@inheritDoc} */
    @Override
    public void addObserver(Observer observer) {
        if (observer == null) {
            throw new IllegalArgumentException(
                    "Observer must not be null."
            );
        }

        observers.add(observer);
    }

    /** {@inheritDoc} */
    @Override
    public void removeObserver(Observer observer) {
        observers.remove(observer);
    }

    private void notifyObservers() {
        observers.forEach(Observer::update);
    }

    /**
     * Adds a user with the original fields.
     *
     * @param id user ID
     * @param firstName first name
     * @param lastName last name
     * @return saved user
     */
    public User addUser(
            Long id, String firstName, String lastName) {

        return addUser(
                id, firstName, lastName, "", "", null
        );
    }

    /**
     * Adds a user and notifies observers.
     *
     * @param id user ID or null for database-generated IDs
     * @param firstName first name
     * @param lastName last name
     * @param city city
     * @param email email address
     * @param birthDate date of birth
     * @return saved user
     */
    public User addUser(
            Long id,
            String firstName,
            String lastName,
            String city,
            String email,
            LocalDate birthDate) {

        User user = new User(
                id, firstName, lastName,
                city, email, birthDate
        );

        validator.validate(user);
        userRepository.save(user);

        notifyObservers();
        return user;
    }

    /**
     * Updates an existing user's profile.
     *
     * @param id user ID
     * @param firstName first name
     * @param lastName last name
     * @param city city
     * @param email email address
     * @param birthDate date of birth
     */
    public void updateUser(
            Long id,
            String firstName,
            String lastName,
            String city,
            String email,
            LocalDate birthDate) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID must not be null."
            );
        }

        User previous = userRepository.findOne(id)
                .orElseThrow(() ->
                        new ServiceException("User does not exist.")
                );

        User updated = new User(
                id, firstName, lastName,
                city, email, birthDate
        );

        previous.getFriends().forEach(updated::addFriend);

        validator.validate(updated);

        if (userRepository.update(updated) != null) {
            throw new ServiceException(
                    "User no longer exists."
            );
        }

        notifyObservers();
    }

    /**
     * Removes a user and their friendships.
     *
     * @param id user ID
     */
    public void removeUser(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID must not be null."
            );
        }

        userRepository.findOne(id)
                .orElseThrow(() ->
                        new ServiceException("User does not exist.")
                );

        List<Friendship> toDelete =
                friendshipRepository.findAll().stream()
                        .filter(friendship ->
                                friendship.getUserId1().equals(id)
                                        || friendship.getUserId2().equals(id))
                        .collect(Collectors.toList());

        toDelete.forEach(friendship -> {
            Long otherId =
                    friendship.getUserId1().equals(id)
                            ? friendship.getUserId2()
                            : friendship.getUserId1();

            friendshipRepository.delete(friendship.getId());

            userRepository.findOne(otherId)
                    .ifPresent(user -> user.removeFriend(id));
        });

        userRepository.delete(id);
        notifyObservers();
    }

    /**
     * Finds a user by ID.
     *
     * @param id user ID
     * @return user if present
     */
    public Optional<User> findUser(Long id) {
        return userRepository.findOne(id);
    }

    /**
     * Returns all users.
     *
     * @return all users
     */
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Finds users matching a predicate.
     *
     * @param criterion search criterion
     * @return matching users sorted by name
     */
    public List<User> findUsers(Predicate<User> criterion) {
        return userRepository.findAll(criterion).stream()
                .sorted(
                        Comparator.comparing(User::getLastName)
                                .thenComparing(User::getFirstName)
                )
                .collect(Collectors.toList());
    }

    /**
     * Returns users without friends.
     *
     * @return users without friends
     */
    public List<User> getUsersWithoutFriends() {
        return findUsers(CriteriiUtilizator::faraPrieteni);
    }

    /**
     * Returns the friends of a user.
     *
     * @param id user ID
     * @return friends sorted by name
     */
    public List<User> getFriendsOfUser(Long id) {

        User user = userRepository.findOne(id)
                .orElseThrow(() ->
                        new ServiceException("User does not exist.")
                );

        return user.getFriends().stream()
                .map(userRepository::findOne)
                .flatMap(optional ->
                        optional.map(Stream::of)
                                .orElseGet(Stream::empty))
                .sorted(
                        Comparator.comparing(User::getLastName)
                                .thenComparing(User::getFirstName)
                )
                .collect(Collectors.toList());
    }

    /**
     * Returns a page of users from PostgreSQL.
     *
     * @param pageable page request
     * @return paginated users
     */
    public Page<User> getUsersOnPage(Pageable pageable) {

        if (pageable == null) {
            throw new IllegalArgumentException(
                    "Pageable cannot be null."
            );
        }

        if (!(userRepository instanceof PagingRepository)) {
            throw new IllegalStateException(
                    "Pagination requires DATABASE mode."
            );
        }

        @SuppressWarnings("unchecked")
        PagingRepository<Long, User> pagingRepository =
                (PagingRepository<Long, User>) userRepository;

        return pagingRepository.findAllOnPage(pageable);
    }

    /**
     * Returns a page of friends of a user.
     *
     * @param userId user ID
     * @param pageable page request
     * @return paginated friends
     */
    public Page<User> getFriendsOnPage(
            Long userId, Pageable pageable) {

        if (userId == null || pageable == null) {
            throw new IllegalArgumentException(
                    "User ID and Pageable cannot be null."
            );
        }

        if (!(friendshipRepository
                instanceof PrietenieDbRepository)) {
            throw new IllegalStateException(
                    "Friend pagination requires DATABASE mode."
            );
        }

        return ((PrietenieDbRepository) friendshipRepository)
                .findFriendsOnPage(userId, pageable);
    }
}
