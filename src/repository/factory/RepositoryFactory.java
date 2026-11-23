package repository.factory;

import domain.Friendship;
import domain.Tuple;
import domain.User;

import exceptions.RepositoryException;
import exceptions.ValidationException;

import repository.InMemoryRepository;
import repository.Repository;
import repository.RepositoryType;

import repository.db.PrietenieDbRepository;
import repository.db.UtilizatorDbRepository;

import repository.file.PrietenieFileRepository;
import repository.file.UtilizatorFileRepository;

import validation.Validator;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;

/**
 * Creates repositories based on configuration properties.
 */
public class RepositoryFactory {

    private final Properties properties = new Properties();
    private final RepositoryType type;

    private Repository<Long, User> userRepository;

    private Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    /**
     * Loads the repository configuration.
     *
     * @throws RepositoryException if configuration is invalid
     */
    public RepositoryFactory() {
        Path path = Path.of(
                "src/main/resources/config.properties"
        );

        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);

        } catch (IOException e) {
            throw new RepositoryException(
                    "Cannot read config.properties: " + path, e
            );
        }

        String rawType = required("repository.type");

        try {
            type = RepositoryType.valueOf(
                    rawType.toUpperCase(Locale.ROOT)
            );

        } catch (IllegalArgumentException e) {
            throw new RepositoryException(
                    "Invalid repository.type: " + rawType, e
            );
        }

        required("users.file");
        required("friendships.file");
        required("db.url");
        required("db.user");
        required("db.password");
    }

    private String required(String key) {
        String value = properties.getProperty(key);

        if (value == null || value.isBlank()) {
            throw new RepositoryException(
                    "Missing configuration key: " + key
            );
        }

        return value.trim();
    }

    /**
     * Returns the configured repository type.
     *
     * @return repository type
     */
    public RepositoryType getType() {
        return type;
    }

    /**
     * Returns the configured page size.
     *
     * @return positive page size
     * @throws IllegalArgumentException if size is invalid
     */
    public int getPageSize() {
        String value = properties.getProperty(
                "paging.page.size", "3"
        );

        try {
            int size = Integer.parseInt(value.trim());

            if (size <= 0) {
                throw new IllegalArgumentException(
                        "paging.page.size must be positive."
                );
            }

            return size;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "paging.page.size must be an integer.", e
            );
        }
    }

    /**
     * Creates the configured user repository.
     *
     * @param validator user validator
     * @return user repository
     */
    public Repository<Long, User> createUtilizatorRepository(
            Validator<User> validator) {

        if (validator == null) {
            throw new IllegalArgumentException(
                    "Validator must not be null."
            );
        }

        if (userRepository != null) {
            return userRepository;
        }

        Map<RepositoryType,
                Function<Validator<User>, Repository<Long, User>>>
                creators = new EnumMap<>(RepositoryType.class);

        creators.put(
                RepositoryType.MEMORY,
                InMemoryRepository::new
        );

        creators.put(
                RepositoryType.FILE,
                v -> new UtilizatorFileRepository(
                        Path.of(required("users.file")),
                        v
                )
        );

        creators.put(
                RepositoryType.DATABASE,
                v -> new UtilizatorDbRepository(
                        v,
                        required("db.url"),
                        required("db.user"),
                        required("db.password")
                )
        );

        userRepository = creators.get(type).apply(validator);

        return userRepository;
    }

    /**
     * Creates the configured friendship repository.
     *
     * @param validator friendship validator
     * @return friendship repository
     */
    public Repository<Tuple<Long, Long>, Friendship>
    createPrietenieRepository(
            Validator<Friendship> validator) {

        if (validator == null) {
            throw new IllegalArgumentException(
                    "Validator must not be null."
            );
        }

        if (userRepository == null) {
            throw new IllegalStateException(
                    "Create the user repository first."
            );
        }

        if (friendshipRepository != null) {
            return friendshipRepository;
        }

        Validator<Friendship> withExistingUsers =
                validator.andThen(friendship -> {

                    if (userRepository
                            .findOne(friendship.getUserId1())
                            .isEmpty()
                            || userRepository
                            .findOne(friendship.getUserId2())
                            .isEmpty()) {

                        throw new ValidationException(
                                "Friendship refers to a missing user."
                        );
                    }
                });

        Map<RepositoryType,
                Function<Validator<Friendship>,
                        Repository<Tuple<Long, Long>, Friendship>>>
                creators = new EnumMap<>(RepositoryType.class);

        creators.put(
                RepositoryType.MEMORY,
                InMemoryRepository::new
        );

        creators.put(
                RepositoryType.FILE,
                v -> new PrietenieFileRepository(
                        Path.of(required("friendships.file")),
                        v
                )
        );

        creators.put(
                RepositoryType.DATABASE,
                v -> new PrietenieDbRepository(
                        v,
                        required("db.url"),
                        required("db.user"),
                        required("db.password")
                )
        );

        friendshipRepository =
                creators.get(type).apply(withExistingUsers);

        if (type == RepositoryType.FILE) {
            rebuildFriendLists();
        }

        return friendshipRepository;
    }

    private void rebuildFriendLists() {

        friendshipRepository.findAll().forEach(friendship -> {

            userRepository.findOne(friendship.getUserId1())
                    .ifPresent(user ->
                            user.addFriend(
                                    friendship.getUserId2()
                            )
                    );

            userRepository.findOne(friendship.getUserId2())
                    .ifPresent(user ->
                            user.addFriend(
                                    friendship.getUserId1()
                            )
                    );
        });
    }
}
