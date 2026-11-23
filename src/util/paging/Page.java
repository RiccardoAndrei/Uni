package util.paging;

/**
 * Contains the elements of one page and the total element count.
 *
 * @param <E> element type
 */
public class Page<E> {

    private final Iterable<E> elementsOnPage;
    private final int totalNumberOfElements;

    /**
     * Creates a page result.
     *
     * @param elementsOnPage items on the requested page
     * @param totalNumberOfElements total matching items
     */
    public Page(
            Iterable<E> elementsOnPage,
            int totalNumberOfElements) {

        if (elementsOnPage == null || totalNumberOfElements < 0) {
            throw new IllegalArgumentException(
                    "Invalid page contents or total count."
            );
        }

        this.elementsOnPage = elementsOnPage;
        this.totalNumberOfElements = totalNumberOfElements;
    }

    public Iterable<E> getElementsOnPage() {
        return elementsOnPage;
    }

    public int getTotalNumberOfElements() {
        return totalNumberOfElements;
    }
}