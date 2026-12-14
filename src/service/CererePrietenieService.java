package service;

import domain.CererePrietenie;
import domain.Friendship;
import domain.StatusCerere;
import domain.Tuple;
import domain.User;

import exceptions.ServiceException;

import repository.Repository;
import repository.db.CererePrietenieDbRepository;

import util.observer.Observable;
import util.observer.Observer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Implements friendship request business rules.
 */
public class CererePrietenieService implements Observable {

    private final CererePrietenieDbRepository requestRepository;
    private final Repository<Long, User> userRepository;

    private final Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    private final Set<Observer> observers =
            new CopyOnWriteArraySet<>();

    /**
     * Creates the friendship request service.
     *
     * @param requestRepository request repository
     * @param userRepository user repository
     * @param friendshipRepository friendship repository
     */
    public CererePrietenieService(
            CererePrietenieDbRepository requestRepository,
            Repository<Long, User> userRepository,
            Repository<Tuple<Long, Long>, Friendship>
                    friendshipRepository) {

        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
    }

    /** {@inheritDoc} */
    @Override
    public void addObserver(Observer observer) {
        if (observer == null) {
            throw new IllegalArgumentException(
                    "Observer cannot be null."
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

    private void checkUser(Long id) {
        if (id == null || userRepository.findOne(id).isEmpty()) {
            throw new ServiceException(
                    "User does not exist."
            );
        }
    }

    /**
     * Sends a new pending friendship request.
     *
     * @param fromId sender ID
     * @param toId recipient ID
     */
    public void sendRequest(Long fromId, Long toId) {

        if (fromId == null || toId == null) {
            throw new IllegalArgumentException(
                    "Both user IDs are required."
            );
        }

        if (fromId.equals(toId)) {
            throw new ServiceException(
                    "Cannot send a request to yourself."
            );
        }

        checkUser(fromId);
        checkUser(toId);

        Tuple<Long, Long> friendshipId = new Tuple<>(
                Math.min(fromId, toId),
                Math.max(fromId, toId)
        );

        if (friendshipRepository
                .findOne(friendshipId).isPresent()) {

            throw new ServiceException(
                    "These users are already friends."
            );
        }

        if (requestRepository.existsPendingBetween(
                fromId, toId)) {

            throw new ServiceException(
                    "A pending request already exists "
                            + "between these users."
            );
        }

        CererePrietenie request = new CererePrietenie(
                null,
                fromId,
                toId,
                StatusCerere.PENDING,
                LocalDateTime.now()
        );

        requestRepository.save(request);
        notifyObservers();
    }

    /**
     * Returns the requests received by a user.
     *
     * @param userId recipient ID
     * @return received requests
     */
    public List<CererePrietenie> getReceived(Long userId) {
        checkUser(userId);
        return requestRepository.findReceived(userId);
    }

    /**
     * Approves or rejects a pending request.
     * Only the recipient can respond.
     *
     * @param requestId request ID
     * @param respondingUserId current user ID
     * @param approved whether the request is approved
     */
    public void respond(
            Long requestId,
            Long respondingUserId,
            boolean approved) {

        if (requestId == null || respondingUserId == null) {
            throw new IllegalArgumentException(
                    "Request ID and user ID are required."
            );
        }

        CererePrietenie request =
                requestRepository.findOne(requestId)
                        .orElseThrow(() ->
                                new ServiceException(
                                        "Request does not exist."
                                )
                        );

        if (!request.getToId().equals(respondingUserId)) {
            throw new ServiceException(
                    "Only the recipient can respond."
            );
        }

        if (request.getStatus() != StatusCerere.PENDING) {
            throw new ServiceException(
                    "This request has already been answered."
            );
        }

        if (approved) {
            Tuple<Long, Long> id = new Tuple<>(
                    Math.min(
                            request.getFromId(), request.getToId()
                    ),
                    Math.max(
                            request.getFromId(), request.getToId()
                    )
            );

            if (friendshipRepository.findOne(id).isPresent()) {
                throw new ServiceException(
                        "These users are already friends."
                );
            }
        }

        StatusCerere newStatus = approved
                ? StatusCerere.APPROVED
                : StatusCerere.REJECTED;

        // The repository executes this action inside the same JDBC
        // transaction as the PENDING -> APPROVED status change.
        Runnable createFriendship = approved
                ? () -> friendshipRepository.save(new Friendship(
                request.getFromId(),
                request.getToId(),
                LocalDateTime.now()
        ))
                : null;

        boolean changed = requestRepository.resolvePending(
                requestId,
                respondingUserId,
                newStatus,
                createFriendship
        );

        if (!changed) {
            throw new ServiceException(
                    "The request was already answered."
            );
        }

        // Update the loaded entity only after a successful commit.
        request.setStatus(newStatus);
        notifyObservers();
    }
}
