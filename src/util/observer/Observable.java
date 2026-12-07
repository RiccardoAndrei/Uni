package util.observer;

/**
 * Allows observers to subscribe to data changes.
 */
public interface Observable {

    /**
     * Registers an observer.
     *
     * @param observer observer to register
     */
    void addObserver(Observer observer);

    /**
     * Unregisters an observer.
     *
     * @param observer observer to remove
     */
    void removeObserver(Observer observer);
}