package service;

import domain.CererePrietenie;
import domain.Friendship;
import domain.StatusCerere;
import domain.Tuple;
import domain.User;

import exceptions.ServiceException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import repository.Repository;
import repository.db.CererePrietenieDbRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for CererePrietenieService.
 * Mockito replaces the database repositories.
 */
class CererePrietenieServiceTest {

    @Mock
    private CererePrietenieDbRepository requestRepository;

    @Mock
    private Repository<Long, User> userRepository;

    @Mock
    private Repository<Tuple<Long, Long>, Friendship>
            friendshipRepository;

    private CererePrietenieService service;

    private AutoCloseable mocks;

    /**
     * Initializes mocks and creates the service.
     */
    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);

        service = new CererePrietenieService(
                requestRepository,
                userRepository,
                friendshipRepository
        );
    }

    /**
     * Closes Mockito resources.
     */
    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    /**
     * Test 1:
     * A user cannot send a friend request to themselves.
     */
    @Test
    void cerereCatreSineAruncaExceptie() {

        assertThrows(
                ServiceException.class,
                () -> service.sendRequest(1L, 1L)
        );

        verifyNoInteractions(
                requestRepository,
                userRepository,
                friendshipRepository
        );
    }

    /**
     * Test 2:
     * A duplicate pending request must be rejected.
     */
    @Test
    void cerereDuplicataPendingAruncaExceptie() {

        User user1 = new User(1L, "Ana", "Pop");
        User user2 = new User(2L, "Ion", "Pop");

        when(userRepository.findOne(1L))
                .thenReturn(Optional.of(user1));

        when(userRepository.findOne(2L))
                .thenReturn(Optional.of(user2));

        when(friendshipRepository.findOne(
                new Tuple<>(1L, 2L)
        )).thenReturn(Optional.empty());

        when(requestRepository.existsPendingBetween(1L, 2L))
                .thenReturn(true);

        assertThrows(
                ServiceException.class,
                () -> service.sendRequest(1L, 2L)
        );

        verify(requestRepository)
                .existsPendingBetween(1L, 2L);

        verify(requestRepository, never())
                .save(any(CererePrietenie.class));
    }

    /**
     * Test 3:
     * Approving a pending request must use APPROVED status.
     */
    @Test
    void acceptareCerere() {

        CererePrietenie cerere = new CererePrietenie(
                10L,
                1L,
                2L,
                StatusCerere.PENDING,
                LocalDateTime.now()
        );

        when(requestRepository.findOne(10L))
                .thenReturn(Optional.of(cerere));

        when(friendshipRepository.findOne(
                new Tuple<>(1L, 2L)
        )).thenReturn(Optional.empty());

        when(requestRepository.resolvePending(
                10L,
                2L,
                StatusCerere.APPROVED
        )).thenReturn(true);

        assertDoesNotThrow(
                () -> service.respond(10L, 2L, true)
        );

        verify(requestRepository).findOne(10L);

        verify(friendshipRepository).findOne(
                new Tuple<>(1L, 2L)
        );

        verify(requestRepository).resolvePending(
                10L,
                2L,
                StatusCerere.APPROVED
        );
    }

    /**
     * Test 4:
     * Rejecting a request must use REJECTED status
     * and must not save a friendship.
     */
    @Test
    void respingereCerere() {

        CererePrietenie cerere = new CererePrietenie(
                20L,
                1L,
                2L,
                StatusCerere.PENDING,
                LocalDateTime.now()
        );

        when(requestRepository.findOne(20L))
                .thenReturn(Optional.of(cerere));

        when(requestRepository.resolvePending(
                20L,
                2L,
                StatusCerere.REJECTED
        )).thenReturn(true);

        assertDoesNotThrow(
                () -> service.respond(20L, 2L, false)
        );

        verify(requestRepository).findOne(20L);

        verify(requestRepository).resolvePending(
                20L,
                2L,
                StatusCerere.REJECTED
        );

        verify(friendshipRepository, never())
                .save(any(Friendship.class));

        verifyNoInteractions(friendshipRepository);
    }
}
