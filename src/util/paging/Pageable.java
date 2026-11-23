package util.paging;

/**
 * Describes the requested page and its size.
 */
public class Pageable {

    private final int pageNumber;
    private final int pageSize;

    /**
     * Creates a page request.
     *
     * @param pageNumber zero-based page number
     * @param pageSize positive number of elements per page
     */
    public Pageable(int pageNumber, int pageSize) {
        if (pageNumber < 0 || pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Page number must be >= 0 and page size must be > 0."
            );
        }

        this.pageNumber = pageNumber;
        this.pageSize = pageSize;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public int getPageSize() {
        return pageSize;
    }
}