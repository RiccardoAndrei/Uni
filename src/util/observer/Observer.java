package util.observer;

/**
 * Receives notifications about observable data changes.
 */
@FunctionalInterface
public interface Observer {

    /**
     * Called when observed data changes.
     */
    void update();
}
