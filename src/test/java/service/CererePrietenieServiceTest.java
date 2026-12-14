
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

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import repository.Repository;
import repository.db.CererePrietenieDbRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Isolated unit tests for the friendship request service.
 * They use Mockito instead of a real PostgreSQL database.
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

    /** Initializes repositories and service before each test. */
    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);

        service = new CererePrietenieService(
                requestRepository,
                userRepository,
                friendshipRepository
        );
    }

    /** Releases mock resources after each test. */
    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    /** A user cannot send a request to themselves. */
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

    /** A second pending request between the same users is forbidden. */
    @Test
    void cerereDuplicataPendingAruncaExceptie() {

        User ana = new User(
                1L, "Ana", "Pop", "Cluj",
                "ana@example.com", LocalDate.of(2002, 1, 1)
        );

        User ion = new User(
                2L, "Ion", "Pop", "Cluj",
                "ion@example.com", LocalDate.of(2002, 1, 2)
        );

        when(userRepository.findOne(1L))
                .thenReturn(Optional.of(ana));

        when(userRepository.findOne(2L))
                .thenReturn(Optional.of(ion));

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
     * Approval saves a friendship and changes
     * the request status to APPROVED.
     */
    @Test
    void acceptareCerere() {

        CererePrietenie request = new CererePrietenie(
                10L,
                1L,
                2L,
                StatusCerere.PENDING,
                LocalDateTime.now()
        );

        when(requestRepository.findOne(10L))
                .thenReturn(Optional.of(request));

        when(friendshipRepository.findOne(
                new Tuple<>(1L, 2L)
        )).thenReturn(Optional.empty());

        // Simulates the repository transaction:
        // execute the friendship save action and return success.
        when(requestRepository.resolvePending(
                eq(10L),
                eq(2L),
                eq(StatusCerere.APPROVED),
                any(Runnable.class)
        )).thenAnswer(invocation -> {

            Runnable save = invocation.getArgument(3);
            save.run();

            return true;
        });

        assertDoesNotThrow(
                () -> service.respond(10L, 2L, true)
        );

        // Verify that the service actually saves a friendship.
        ArgumentCaptor<Friendship> friendshipCaptor =
                ArgumentCaptor.forClass(Friendship.class);

        verify(friendshipRepository)
                .save(friendshipCaptor.capture());

        Friendship saved = friendshipCaptor.getValue();

        assertEquals(
                Long.valueOf(1L),
                saved.getUserId1()
        );

        assertEquals(
                Long.valueOf(2L),
                saved.getUserId2()
        );

        assertNotNull(saved.getFriendshipDate());

        // Verify the new request status.
        assertEquals(
                StatusCerere.APPROVED,
                request.getStatus()
        );

        verify(requestRepository).resolvePending(
                eq(10L),
                eq(2L),
                eq(StatusCerere.APPROVED),
                any(Runnable.class)
        );
    }

    /**
     * Rejection changes status to REJECTED
     * without saving a friendship.
     */
    @Test
    void respingereCerere() {

        CererePrietenie request = new CererePrietenie(
                20L,
                1L,
                2L,
                StatusCerere.PENDING,
                LocalDateTime.now()
        );

        when(requestRepository.findOne(20L))
                .thenReturn(Optional.of(request));

        when(requestRepository.resolvePending(
                20L,
                2L,
                StatusCerere.REJECTED,
                null
        )).thenReturn(true);

        assertDoesNotThrow(
                () -> service.respond(20L, 2L, false)
        );

        assertEquals(
                StatusCerere.REJECTED,
                request.getStatus()
        );

        verify(requestRepository).resolvePending(
                20L,
                2L,
                StatusCerere.REJECTED,
                null
        );

        verify(friendshipRepository, never())
                .save(any(Friendship.class));

        verifyNoInteractions(friendshipRepository);
    }
}

