package repository;

import domain.Entity;
import util.paging.Page;
import util.paging.Pageable;

/**
 * Repository supporting database pagination.
 *
 * @param <ID> identifier type
 * @param <E> entity type
 */
public interface PagingRepository<ID, E extends Entity<ID>>
        extends Repository<ID, E> {

    /**
     * Retrieves one page of entities.
     *
     * @param pageable page request
     * @return requested page and total count
     */
    Page<E> findAllOnPage(Pageable pageable);
}